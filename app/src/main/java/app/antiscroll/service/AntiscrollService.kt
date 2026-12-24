package app.antiscroll.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import app.antiscroll.core.Action
import app.antiscroll.core.BlockReason
import app.antiscroll.core.DayStats
import app.antiscroll.core.Detection
import app.antiscroll.core.DetectionRules
import app.antiscroll.core.EjectSequencer
import app.antiscroll.core.FeedDetector
import app.antiscroll.core.FeedScrollMeter
import app.antiscroll.core.GlobalStep
import app.antiscroll.core.Limits
import app.antiscroll.core.MiniGameReward
import app.antiscroll.core.MonitoredApp
import app.antiscroll.core.PauseGate
import app.antiscroll.core.SavedPause
import app.antiscroll.core.ScreenSnapshot
import app.antiscroll.core.SessionTracker
import app.antiscroll.core.SharedFeedGate
import app.antiscroll.core.TimedStep
import app.antiscroll.core.MINI_GAME_OFFER
import app.antiscroll.core.MINI_GAME_WON
import app.antiscroll.core.puzzle.PuzzleLock
import app.antiscroll.data.Settings
import app.antiscroll.data.SettingsRepository
import app.antiscroll.data.StatsRepository
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Le service d'accessibilité : le seul composant qui voit les autres applis.
 *
 * Il lit uniquement le nom de l'appli au premier plan et les identifiants techniques des vues
 * (jamais le texte affiché). Il ne prend aucune décision lui-même : il traduit les événements
 * Android en appels aux classes de `core/` (détection, temps, fermeture), puis exécute l'[Action]
 * qu'elles renvoient (notification, écran de blocage, gestes « retour » / « accueil »).
 *
 * Voir ARCHITECTURE.md pour le déroulé complet.
 */
open class AntiscrollService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // Logique (core/), sans dépendance à Android.
    private val rules = DetectionRules.DEFAULT
    private val detector = FeedDetector(rules)
    private val screenReader = ScreenReader(detector)
    private val sharedGate = SharedFeedGate(rules)
    private val pauseGate = PauseGate(rules, links = INBOX_LINKS.size)
    private val feedMeter = FeedScrollMeter()
    private val tracker = SessionTracker()
    private val ejector = EjectSequencer()
    private val puzzleLock = PuzzleLock()

    // Sorties vers Android, créées à la connexion du service.
    private lateinit var overlay: BlockOverlay
    private lateinit var puzzles: PuzzleOverlay
    private lateinit var notifier: Notifier
    private lateinit var stats: StatsRepository
    private lateinit var phone: PhoneState
    private lateinit var icon: AppIcon

    /** Réglages appliqués ; en retard sur [wantedSettings] pendant une pause (voir [refreshSettings]). */
    private var settings = Settings()
    /** Réglages choisis dans l'appli, null tant qu'ils ne sont pas lus. */
    internal var wantedSettings: Settings? = null
        private set
    /** Compteurs et pause enregistrés ont été relus (pour les tests). */
    internal var isRestored = false
        private set
    /** Dernière détection : flux de vidéos courtes, autre écran d'une appli surveillée, ou rien. */
    private var current: Detection = Detection.Ignored
    /** [current] reste ouvert malgré la pause (messages et profil Instagram). */
    private var exempt = false
    /** Ids de l'écran affiché, pour savoir si un défilement est du scroll de fil. */
    private var screenIds: Set<String> = emptySet()
    private var lastScanAt = 0L
    private var lastFeedCloseAt = 0L
    /** Depuis quand l'écran « plafond du jour » est affiché. */
    private var capScreenSince: Long? = null
    /** Reçoit-on tous les événements, ou seulement les changements de fenêtre ? Voir [updateListening]. */
    private var listeningAll = true
    private var quietJob: Job? = null
    /** Dernière appli au premier plan (hors volet des notifications), pour repérer une réouverture. */
    private var foregroundPkg: String? = null
    private var lastSaved: DayStats? = null
    private var lastSavedPause: SavedPause? = null

    override fun onServiceConnected() {
        overlay = BlockOverlay(this, onMiniGameWon = ::onMiniGameWon)
        puzzles = PuzzleOverlay(this, onUnlocked = puzzleLock::unlock)
        notifier = Notifier(this)
        stats = StatsRepository(applicationContext)
        phone = PhoneState(this)
        icon = AppIcon(applicationContext)
        LiveStatus.set { it.copy(serviceRunning = true) }
        updateListening(null)
        // Reprend les compteurs du jour (le service peut être tué et relancé par Android).
        scope.launch {
            stats.day(today())?.let { tracker.restore(it, now()) }
            stats.pause()?.let {
                lastSavedPause = it
                tracker.restorePause(it, now())
            }
            isRestored = true
            LiveStatus.set { it.copy(tracker = tracker.state) }
        }
        // Sauvegarde régulière des stats du jour (seulement si elles ont changé).
        scope.launch {
            while (true) {
                delay(PERSIST_EVERY_MS)
                persist()
            }
        }
        scope.launch {
            SettingsRepository(applicationContext).settings.collect {
                val first = wantedSettings == null
                wantedSettings = it
                refreshSettings(first)
            }
        }
        // Le temps passe aussi quand on regarde une vidéo sans scroller : on compte chaque seconde.
        scope.launch {
            while (true) {
                delay(Limits.SECOND)
                refreshSettings()
                if (current is Detection.ShortFeed || overlay.isShowing) {
                    // Écran éteint sur une vidéo : elle n'est plus regardée, le temps s'arrête.
                    apply(tracker.update(now(), if (phone.isScreenOn) current else Detection.Ignored, exempt))
                }
                if ((overlay.isShowing || puzzles.isShowing) && phone.isRinging) makeRoomForCall()
                // Instagram pendant une pause : un changement d'onglet peut n'envoyer qu'un événement ignoré.
                if (pauseGate.isWatching && phone.isScreenOn) scan(force = true)
                closeOldCapScreen()
                updateIcon()
            }
        }
    }

    /**
     * Applique les réglages choisis. Pendant une pause, ceux qui la lèveraient sont retenus
     * jusqu'à sa fin ([Settings.heldDuringPause]) ; [first] : premiers réglages lus, rien à retenir.
     */
    private fun refreshSettings(first: Boolean = false) {
        val wanted = wantedSettings ?: return
        val applied = if (!first && tracker.isPaused(now())) wanted.heldDuringPause(settings) else wanted
        if (!first && applied == settings) return
        settings = applied
        val limits = applied.toLimits()
        tracker.limits = limits
        feedMeter.budgetMs = limits.feedScrollBudgetMs
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.packageName?.toString() == packageName) return
        val monitored = MonitoredApp.fromPackage(event.packageName) != null
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (isOtherAppOpening(event)) overlay.hide()
                updateListening(event.packageName)
                scan(force = true)
            }
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> if (monitored) scan(force = false)
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> if (monitored) onScrolled(event)
        }
    }

    /**
     * Batterie : les changements de contenu et les défilements ne servent que dans les applis
     * surveillées. Ailleurs, on ne demande à Android que les changements de fenêtre (il ne produit
     * alors plus les autres pour nous), qui suffisent à voir une appli surveillée s'ouvrir.
     *
     * On réécoute tout dès qu'une appli surveillée ([opened]) s'annonce. On n'arrête qu'après
     * [QUIET_AFTER_MS] sans aucune à l'écran, en revérifiant : l'écran actif est parfois mal annoncé.
     */
    private fun updateListening(opened: CharSequence?) {
        quietJob?.cancel()
        if (MonitoredApp.fromPackage(opened) != null) {
            if (listeningAll) return
            listeningAll = true
            listenTo(ALL_EVENTS)
            // Ce qui a changé pendant la bascule n'a pas été reçu : on relit l'écran.
            scope.launch {
                delay(RESCAN_AFTER_LISTEN_MS)
                scan(force = true)
            }
            return
        }
        if (!listeningAll) return
        quietJob = scope.launch {
            delay(QUIET_AFTER_MS)
            val pkg = activeRoot()?.packageName ?: return@launch
            if (pkg == DetectionRules.SYSTEM_UI_PACKAGE || MonitoredApp.fromPackage(pkg) != null || isMonitoredVisible()) return@launch
            listeningAll = false
            listenTo(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
        }
    }

    /** Une appli surveillée est-elle visible, même sans être active (écran partagé, incrustation) ? */
    protected open fun isMonitoredVisible(): Boolean =
        windows.any { MonitoredApp.fromPackage(it.root?.packageName) != null }

    protected open fun listenTo(eventTypes: Int) {
        serviceInfo = (serviceInfo ?: return).apply { this.eventTypes = eventTypes }
    }

    /**
     * L'écran de blocage est affiché et une autre appli s'ouvre dessous (appel plein écran, réveil…) :
     * il ne doit pas la cacher. L'appli bloquée reste bloquée, l'écran revient si on la rouvre.
     */
    private fun isOtherAppOpening(event: AccessibilityEvent): Boolean {
        val pkg = event.packageName?.toString() ?: return false
        return overlay.isShowing && event.isFullScreen &&
            now() - overlay.shownAtMs > OVERLAY_SETTLE_MS &&
            pkg != DetectionRules.SYSTEM_UI_PACKAGE && pkg !in phone.homePackages &&
            MonitoredApp.fromPackage(pkg) == null
    }

    /** Un appel sonne : la notification d'appel s'affiche sous nos écrans, on les enlève. */
    private fun makeRoomForCall() {
        if (overlay.isShowing) overlay.hide()
        // Le jeu couvre une appli verrouillée : retour à l'accueil, elle reste verrouillée.
        if (puzzles.isShowing) puzzles.goHome()
    }

    /** Relit l'écran et met à jour la détection. Hors [force], au plus une fois par [SCAN_THROTTLE_MS]. */
    private fun scan(force: Boolean) {
        val t = now()
        if (!force && t - lastScanAt < SCAN_THROTTLE_MS) return
        lastScanAt = t
        refreshSettings()
        val root = activeRoot() ?: return
        val pkg = root.packageName?.toString()
        val monitored = MonitoredApp.fromPackage(pkg) != null
        if (pkg != null && pkg != DetectionRules.SYSTEM_UI_PACKAGE && pkg != foregroundPkg) {
            foregroundPkg = pkg
            if (monitored) feedMeter.onAppOpened(t)
        }
        if (checkPuzzleLock(t, pkg)) return
        // Les autres applis ne sont pas parcourues : seul leur nom de paquet compte.
        val snapshot = if (monitored) screenReader.read(root, pkg, screenHeight()) else ScreenSnapshot(pkg)
        screenIds = snapshot.viewIds
        current = sharedGate.apply(snapshot, detector.detect(snapshot, settings.enabledApps), t)
        LiveStatus.set { it.copy(detection = current) }
        val gate = pauseGate.apply(snapshot, current, t, paused = tracker.isPaused(t))
        exempt = gate.exempt
        if (exempt && overlay.isShowing) overlay.hide()
        gate.openInbox?.let(::openInstagramInbox)
        apply(tracker.update(t, current, exempt))
    }

    /** Envoie Instagram sur ses messages. Si le lien n'est pas compris, [PauseGate] essaie le suivant. */
    private fun openInstagramInbox(link: Int) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(INBOX_LINKS[link]))
            .setPackage(foregroundPkg)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(intent) }
    }

    /**
     * Mode jeu : tant que la série de casse-têtes n'est pas réussie, toute appli surveillée
     * ouverte est cachée derrière le jeu. Renvoie vrai si le jeu est affiché.
     */
    private fun checkPuzzleLock(t: Long, pkg: String?): Boolean {
        val app = MonitoredApp.fromPackage(pkg)?.takeIf { it in settings.enabledApps }
        if (puzzleLock.shouldShowGame(t, app, settings.puzzleGame, settings.hardcore)) {
            if (overlay.isShowing) overlay.hide()
            if (!phone.isRinging) puzzles.show(settings.puzzleDifficulty, settings.puzzleKinds)
            current = Detection.Ignored
            LiveStatus.set { it.copy(detection = current) }
            return true
        }
        // L'appli verrouillée a été quittée (accueil, autre appli) : le jeu disparaît avec elle.
        if (puzzles.isShowing && app == null && pkg != DetectionRules.SYSTEM_UI_PACKAGE && pkg != packageName) puzzles.hide()
        return false
    }

    private fun onScrolled(event: AccessibilityEvent) {
        scan(force = true)
        checkFeedScroll(event)
        // Vidéo envoyée en message : défiler vers une autre vidéo la termine.
        if (current is Detection.ShortFeed &&
            sharedGate.onScroll(event.scrollDeltaYCompat(), event.fromIndex, screenHeight(), now(), event.firstChildTop())
        ) {
            current = sharedGate.end(current)
            exempt = false
            apply(tracker.update(now(), current))
        }
    }

    /** Mode hardcore : trop de scroll dans le fil d'accueil (Instagram, YouTube) le ferme aussi. */
    private fun checkFeedScroll(event: AccessibilityEvent) {
        val screen = current as? Detection.OtherScreen ?: return
        if (!settings.hardcore || !rules.isScrollableFeedScreen(screenIds)) return
        val dy = event.scrollDeltaYCompat()
        val sourceBounds = Rect()
        event.source?.getBoundsInScreen(sourceBounds)
        if (!FeedScrollMeter.isFeedScroll(event.scrollDeltaXCompat(), dy, sourceBounds.height(), screenHeight())) return
        val t = now()
        // Haut du premier post visible : bouge quand le fil défile, pas quand une vidéo se lance.
        val offset = event.firstChildTop()
        if (!feedMeter.onScroll(t, event.fromIndex, dy, event.toIndex, offset)) return
        // Le fil reste fermé tant qu'on insiste ; un seul message et un seul blocage compté par salve.
        val first = t - lastFeedCloseAt > FEED_CLOSE_TOAST_GAP_MS
        if (first) {
            lastFeedCloseAt = t
            tracker.onFeedClosed(t)
            puzzleLock.onHardcoreClose(t, settings.puzzleGame)
            Toast.makeText(this, "Mode hardcore : trop de scroll sur ${screen.app.label}.", Toast.LENGTH_SHORT).show()
            scope.launch { persist() }
        }
        runSteps(ejector.onEject(t, entered = first))
        LiveStatus.set { it.copy(tracker = tracker.state) }
    }

    /** Exécute la décision du [SessionTracker]. */
    private fun apply(action: Action) {
        when (action) {
            Action.None -> if (overlay.isShowing && tracker.state.blockedUntilMs == null) overlay.hide()
            is Action.Warn -> notifier.warn(action.remainingMs, action.app)
            is Action.Eject -> {
                if (overlay.isShowing) overlay.hide()
                // « Retour » puis « accueil » : un accueil direct met la vidéo YouTube en popup.
                runSteps(ejector.onEject(now(), action.entered))
                if (action.entered) {
                    puzzleLock.onHardcoreClose(now(), settings.puzzleGame)
                    Toast.makeText(this, "Mode hardcore : ${action.app.feedLabel} fermé.", Toast.LENGTH_SHORT).show()
                    scope.launch { persist() }
                }
            }
            is Action.Block -> {
                val show = { if (!phone.isRinging) overlay.show(blockContent(action.untilMs, action.reason, action.app), now()) }
                if (overlay.isShowing) {
                    show()
                } else {
                    // Mode classique aussi : « retour » (quitte les Shorts, arrête la vidéo) puis
                    // « accueil », et seulement ensuite l'écran de blocage. Sinon YouTube met la vidéo en popup.
                    ejector.onBlock(now(), overlayShowing = false)?.let { plan ->
                        runSteps(plan.steps)
                        scope.launch {
                            delay(plan.overlayDelayMs)
                            if (tracker.state.blockedUntilMs == action.untilMs) show()
                        }
                    }
                }
                scope.launch { persist() }
            }
        }
        LiveStatus.set { it.copy(tracker = tracker.state) }
    }

    /**
     * Plafond du jour : le blocage dure jusqu'à minuit, mais son écran s'enlève tout seul après la
     * durée d'une pause, comme les autres, pour ne pas couvrir le téléphone toute la journée.
     */
    private fun closeOldCapScreen() {
        val shown = overlay.isShowing && overlay.current?.reason == BlockReason.DAILY_CAP
        if (!shown) capScreenSince = null
        else if (capScreenSince == null) capScreenSince = now()
        else if (now() - capScreenSince!! >= tracker.limits.cooldownMs && !overlay.isPlaying) overlay.hide()
    }

    /**
     * Icône cadenas tant qu'un blocage dure : pause ou plafond du jour (classique), jeu à réussir (mode jeu).
     * Pas de changement quand Antiscroll est à l'écran : certains téléphones fermeraient l'appli.
     */
    private fun updateIcon() {
        if (!isRestored || wantedSettings == null || LiveStatus.live.value.appVisible) return
        val puzzleToSolve = settings.hardcore && settings.puzzleGame && puzzleLock.isLocked
        icon.show(blocked = tracker.isPaused(now()) || puzzleToSolve)
    }

    /** Écran de blocage de la pause en cours, avec l'offre de mini-jeu du mode classique. */
    private fun blockContent(untilMs: Long, reason: BlockReason, app: MonitoredApp, notice: String? = null) =
        BlockOverlay.BlockContent(
            untilMs = untilMs,
            reason = reason,
            app = app,
            todayMs = tracker.state.todayByApp[app] ?: 0L,
            totalMs = tracker.limits.cooldownMs,
            miniGame = tracker.miniGameCause(now())?.let { MINI_GAME_OFFER },
            difficulty = settings.puzzleDifficulty,
            kinds = settings.puzzleKinds,
            notice = notice,
        )

    /**
     * Mode classique : série de mini-jeux réussie sur l'écran de blocage.
     * Pause raccourcie : on revient à l'écran de blocage avec le nouveau compte à rebours.
     * Plafond rallongé : le blocage est levé, l'écran disparaît (on est déjà sur l'accueil du téléphone).
     */
    private fun onMiniGameWon() {
        val content = overlay.current
        when (val reward = tracker.onMiniGameWon(now())) {
            is MiniGameReward.PauseShortened -> {
                if (content == null) overlay.hide()
                else overlay.show(
                    blockContent(reward.untilMs, content.reason, content.app, notice = MINI_GAME_WON),
                    now(), force = true,
                )
            }
            is MiniGameReward.DayExtended -> {
                overlay.hide()
                Toast.makeText(this, MINI_GAME_WON, Toast.LENGTH_LONG).show()
            }
            null -> overlay.hide()
        }
        scope.launch { persist() }
        LiveStatus.set { it.copy(tracker = tracker.state) }
    }

    private fun runSteps(steps: List<TimedStep>) {
        steps.forEach { (delayMs, step) ->
            scope.launch {
                if (delayMs > 0) delay(delayMs)
                performGlobalAction(if (step == GlobalStep.BACK) GLOBAL_ACTION_BACK else GLOBAL_ACTION_HOME)
            }
        }
    }

    private suspend fun persist() {
        val pause = tracker.state.toSavedPause()
        if (pause != lastSavedPause) {
            stats.savePause(pause)
            lastSavedPause = pause
        }
        val d = tracker.state.toDayStats() ?: return
        if (d == lastSaved) return
        stats.save(d)
        lastSaved = d
    }

    private fun today() = Instant.ofEpochMilli(now()).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    private fun screenHeight() = resources.displayMetrics.heightPixels

    /** Pour les tests du service. */
    internal val isBlockShowing get() = overlay.isShowing
    internal val isPuzzleShowing get() = puzzles.isShowing
    internal fun leaveBlockScreen() = overlay.goHome()

    /** Horloge et écran actif : remplacés dans les tests du service (Robolectric). */
    protected open fun now() = System.currentTimeMillis()
    protected open fun activeRoot(): AccessibilityNodeInfo? = rootInActiveWindow

    /** Distance de défilement ; Android ne la donne qu'à partir de la version 9 (API 28), 0 sinon. */
    private fun AccessibilityEvent.scrollDeltaYCompat() = if (Build.VERSION.SDK_INT >= 28) scrollDeltaY else 0
    private fun AccessibilityEvent.scrollDeltaXCompat() = if (Build.VERSION.SDK_INT >= 28) scrollDeltaX else 0

    /** Haut à l'écran du premier élément de la liste qui défile, null si inconnu. */
    private fun AccessibilityEvent.firstChildTop(): Int? =
        source?.getChild(0)?.let { c -> Rect().also(c::getBoundsInScreen).top }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (::overlay.isInitialized) overlay.hide()
        if (::puzzles.isInitialized) puzzles.hide()
        LiveStatus.set { it.copy(serviceRunning = false) }
        // Service désactivé : plus rien n'est bloqué. S'il est relancé, il relit la pause en cours.
        if (::icon.isInitialized && !LiveStatus.live.value.appVisible) icon.show(blocked = false)
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        /** Les changements de contenu arrivent en rafale : on ne relit l'écran qu'à ce rythme. */
        const val SCAN_THROTTLE_MS = 800L
        /** Les fenêtres qui bougent juste après « accueil » ne sont pas une autre appli qui s'ouvre. */
        const val OVERLAY_SETTLE_MS = 1_500L
        /** Comme dans `accessibility_service.xml`. */
        const val ALL_EVENTS = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or AccessibilityEvent.TYPE_VIEW_SCROLLED
        const val QUIET_AFTER_MS = 5 * Limits.SECOND
        const val RESCAN_AFTER_LISTEN_MS = 700L
        const val PERSIST_EVERY_MS = 30 * Limits.SECOND
        /** Liens vers les messages d'Instagram, essayés dans l'ordre (non documentés par Instagram). */
        val INBOX_LINKS = listOf(
            "https://www.instagram.com/direct/inbox/",
            "instagram://direct-inbox",
            "instagram://direct_inbox",
        )
        /** Fil d'accueil fermé de nouveau dans ce délai = même salve de scroll. */
        const val FEED_CLOSE_TOAST_GAP_MS = 3 * Limits.SECOND
    }
}

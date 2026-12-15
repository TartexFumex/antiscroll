package app.antiscroll.service

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import app.antiscroll.core.Action
import app.antiscroll.core.Detection
import app.antiscroll.core.DetectionRules
import app.antiscroll.core.FeedScrollMeter
import app.antiscroll.core.EjectSequencer
import app.antiscroll.core.GlobalStep
import app.antiscroll.core.FeedDetector
import app.antiscroll.core.Limits
import app.antiscroll.core.MonitoredApp
import app.antiscroll.core.ScreenSnapshot
import app.antiscroll.core.SessionTracker
import app.antiscroll.core.SharedFeedGate
import app.antiscroll.data.Settings
import app.antiscroll.data.SettingsRepository
import app.antiscroll.data.StatsRepository
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lit uniquement le nom de l'appli au premier plan et les identifiants techniques des vues
 * (jamais le texte affiché) pour savoir si l'on est dans un flux de vidéos courtes.
 */
class AntiscrollService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val detector = FeedDetector()
    private val sharedGate = SharedFeedGate()
    private val rules = DetectionRules.DEFAULT
    private val feedMeter = FeedScrollMeter()
    /** Ids de l'écran affiché, pour savoir si un défilement est du scroll de fil. */
    private var screenIds: Set<String> = emptySet()
    private val tracker = SessionTracker()
    private lateinit var overlay: BlockOverlay
    private lateinit var notifier: Notifier

    private var settings = Settings()
    private var current: Detection = Detection.Ignored
    private var lastScanAt = 0L
    private val ejector = EjectSequencer()
    private var lastFeedCloseAt = 0L
    /** Dernière appli au premier plan (hors volet des notifications), pour repérer une réouverture. */
    private var foregroundPkg: String? = null
    private lateinit var stats: StatsRepository
    private var lastSaved: app.antiscroll.core.DayStats? = null

    override fun onServiceConnected() {
        overlay = BlockOverlay(this)
        notifier = Notifier(this)
        stats = StatsRepository(applicationContext)
        LiveStatus.set { it.copy(serviceRunning = true) }
        scope.launch {
            stats.day(LocalDate.now().toEpochDay())?.let { tracker.restore(it, now()) }
            LiveStatus.set { it.copy(tracker = tracker.state) }
        }
        // Sauvegarde régulière des stats du jour (seulement si elles ont changé).
        scope.launch {
            while (true) {
                delay(30 * Limits.SECOND)
                persist()
            }
        }
        scope.launch {
            SettingsRepository(applicationContext).settings.collect {
                settings = it
                tracker.limits = it.toLimits()
                feedMeter.budgetMs = it.toLimits().feedScrollBudgetMs
            }
        }
        // Le temps passe aussi quand on regarde une vidéo sans scroller : on compte chaque seconde.
        scope.launch {
            while (true) {
                delay(Limits.SECOND)
                if (current is Detection.ShortFeed || overlay.isShowing) apply(tracker.update(now(), current))
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.packageName?.toString() == packageName) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> scan(force = true)
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                if (MonitoredApp.fromPackage(event.packageName) != null) scan(force = false)
            }
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                if (MonitoredApp.fromPackage(event.packageName) == null) return
                scan(force = true)
                val dy = if (Build.VERSION.SDK_INT >= 28) event.scrollDeltaY else 0
                if (current is Detection.ShortFeed && detector.isVideoSwipe(dy, screenHeight())) tracker.onSwipe()
                // Vidéo envoyée : défiler vers une autre vidéo la termine.
                checkFeedScroll(event)
                if (current is Detection.ShortFeed && sharedGate.onScroll(dy, event.fromIndex, screenHeight(), now())) {
                    current = sharedGate.end(current)
                    apply(tracker.update(now(), current))
                }
            }
        }
    }

    private fun scan(force: Boolean) {
        val t = now()
        if (!force && t - lastScanAt < 800) return
        lastScanAt = t
        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString()
        if (pkg != null && pkg != "com.android.systemui" && pkg != foregroundPkg) {
            foregroundPkg = pkg
            if (MonitoredApp.fromPackage(pkg) != null) feedMeter.onAppOpened(t)
        }
        val ids = HashSet<String>()
        var pager = false
        if (MonitoredApp.fromPackage(pkg) != null) {
            pager = collect(root, ids, screenHeight())
        }
        screenIds = ids
        val snapshot = ScreenSnapshot(pkg, ids, pager)
        current = sharedGate.apply(snapshot, detector.detect(snapshot, settings.enabledApps), t)
        LiveStatus.set { it.copy(detection = current, lastViewIds = ids.sorted().take(40)) }
        apply(tracker.update(t, current))
    }

    /** Mode hardcore : trop de scroll dans le fil d'accueil (Instagram, YouTube) le ferme aussi. */
    private fun checkFeedScroll(event: AccessibilityEvent) {
        val screen = current as? Detection.OtherScreen ?: return
        if (!settings.hardcore || !rules.isScrollableFeedScreen(screenIds)) return
        val dx = if (Build.VERSION.SDK_INT >= 28) event.scrollDeltaX else 0
        val dy = if (Build.VERSION.SDK_INT >= 28) event.scrollDeltaY else 0
        val r = Rect()
        event.source?.getBoundsInScreen(r)
        if (!FeedScrollMeter.isFeedScroll(dx, dy, r.height(), screenHeight())) return
        val t = now()
        // Haut du premier post visible : bouge quand le fil défile, pas quand une vidéo se lance.
        val offset = event.source?.getChild(0)?.let { c -> Rect().also(c::getBoundsInScreen).top }
        val close = feedMeter.onScroll(t, event.fromIndex, dy, event.toIndex, offset)
        if (!close) return
        val first = t - lastFeedCloseAt > 3 * Limits.SECOND
        if (first) {
            lastFeedCloseAt = t
            tracker.onFeedClosed(t)
            Toast.makeText(this, "Mode hardcore : trop de scroll sur ${screen.app.label}.", Toast.LENGTH_SHORT).show()
            scope.launch { persist() }
        }
        runSteps(ejector.onEject(t, entered = first))
        LiveStatus.set { it.copy(tracker = tracker.state) }
    }

    /** Parcours borné de l'arbre : ids des vues + présence d'un pager vertical plein écran. */
    private fun collect(root: AccessibilityNodeInfo, ids: MutableSet<String>, screenH: Int): Boolean {
        var pager = false
        val queue = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        val r = Rect()
        var visited = 0
        while (queue.isNotEmpty() && visited < 400) {
            val n = queue.removeFirst()
            visited++
            // Un écran gardé en arrière-plan (ex. Shorts après « retour ») reste dans l'arbre, invisible :
            // on l'ignore, sinon l'accueil de YouTube passerait pour un flux.
            if (!n.isVisibleToUser) continue
            n.viewIdResourceName?.let(ids::add)
            if (!pager && n.isScrollable && screenH > 0) {
                n.getBoundsInScreen(r)
                pager = detector.isShortsPager(
                    n.className?.toString(), r.height(), screenH,
                    n.actionList.any { it.id == android.R.id.accessibilityActionScrollDown },
                )
            }
            for (i in 0 until n.childCount) n.getChild(i)?.let(queue::add)
        }
        return pager
    }

    private fun apply(action: Action) {
        when (action) {
            Action.None -> if (overlay.isShowing && tracker.state.blockedUntilMs == null) overlay.hide()
            is Action.Warn -> notifier.warn(action.remainingMs, action.app)
            is Action.Eject -> {
                if (overlay.isShowing) overlay.hide()
                // « Retour » puis « accueil » : un accueil direct met la vidéo YouTube en popup.
                runSteps(ejector.onEject(now(), action.entered))
                if (action.entered) {
                    Toast.makeText(this, "Mode hardcore : ${action.app.feedLabel} fermé.", Toast.LENGTH_SHORT).show()
                    scope.launch { persist() }
                }
            }
            is Action.Block -> {
                val show = {
                    overlay.show(
                        untilMs = action.untilMs,
                        reason = action.reason,
                        app = action.app,
                        todayMs = tracker.state.todayByApp[action.app] ?: 0L,
                    )
                }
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

    private fun runSteps(steps: List<app.antiscroll.core.TimedStep>) {
        steps.forEach { (delayMs, step) ->
            scope.launch {
                if (delayMs > 0) delay(delayMs)
                performGlobalAction(if (step == GlobalStep.BACK) GLOBAL_ACTION_BACK else GLOBAL_ACTION_HOME)
            }
        }
    }

    private suspend fun persist() {
        val d = tracker.state.toDayStats() ?: return
        if (d == lastSaved) return
        stats.save(d)
        lastSaved = d
    }

    private fun screenHeight() = resources.displayMetrics.heightPixels
    private fun now() = System.currentTimeMillis()

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (::overlay.isInitialized) overlay.hide()
        LiveStatus.set { it.copy(serviceRunning = false) }
        scope.cancel()
        super.onDestroy()
    }
}

package app.antiscroll.service

import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
import android.app.Application
import android.graphics.Rect
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ApplicationProvider
import app.antiscroll.data.Settings
import app.antiscroll.data.SettingsRepository
import app.antiscroll.data.StatsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import java.time.Duration

/** Une vue de l'écran simulé : identifiant court (sans le paquet) et état. */
data class FakeView(
    val id: String?,
    val selected: Boolean = false,
    val visible: Boolean = true,
)

/** Le vrai service, avec un écran et une horloge simulés. */
class TestService : AntiscrollService() {
    var root: AccessibilityNodeInfo? = null
    override fun activeRoot() = root
    override fun now() = clock()

    /** Types d'événements demandés à Android : les autres n'arrivent pas (voir [ServiceHarness.event]). */
    var eventTypes = -1
    var monitoredVisible = false
    override fun listenTo(eventTypes: Int) { this.eventTypes = eventTypes }
    override fun isMonitoredVisible() = monitoredVisible
    fun connect() = onServiceConnected()

    companion object {
        var clock: () -> Long = { 0L }
    }
}

/**
 * Fait tourner le service sous Robolectric : on ouvre des écrans, on laisse passer le temps,
 * et on regarde les gestes envoyés et les écrans affichés.
 */
class ServiceHarness(settings: Settings, private val start: Long = nextStart()) {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val repo = SettingsRepository(app)
    private lateinit var controller: ServiceController<TestService>
    lateinit var service: TestService
        private set
    private val uptime0 = SystemClock.uptimeMillis()

    init {
        TestService.clock = { start + SystemClock.uptimeMillis() - uptime0 }
        change { settings }
        launchService()
    }

    val now get() = TestService.clock()
    val gestures: List<Int> get() = shadowOf(service).globalActionsPerformed
    val blocked get() = gestures.takeLast(2) == listOf(GLOBAL_ACTION_BACK, GLOBAL_ACTION_HOME)

    private fun launchService() {
        controller = Robolectric.buildService(TestService::class.java).create()
        service = controller.get()
        service.connect()
        until("service prêt") { service.isRestored && service.wantedSettings != null }
    }

    /** Android tue le service puis le relance. */
    fun restart() {
        until("compteurs et pause enregistrés") { isSaved() }
        controller.destroy()
        launchService()
    }

    private fun isSaved(): Boolean {
        val stats = StatsRepository(app)
        val state = LiveStatus.live.value.tracker
        return runBlocking { stats.day(state.day!!) == state.toDayStats() && stats.pause() == state.toSavedPause() }
    }

    /**
     * Laisse passer la sauvegarde régulière (toutes les 30 s). Le temps simulé va plus vite que
     * l'écriture sur disque : la sauvegarde peut tomber un peu plus tard que 30 s simulées.
     */
    fun waitForPeriodicSave() = until("sauvegarde régulière") { isSaved().also { if (!it) pass(1_000) } }

    fun stop() { controller.destroy() }

    /**
     * Les réglages et les stats se lisent et s'écrivent hors du fil principal, en temps réel :
     * on attend que ce soit fait, sans durée fixe (les machines de CI sont lentes).
     */
    private fun until(what: String, done: () -> Boolean) {
        repeat(1_000) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            Thread.sleep(10)
        }
        error("Toujours pas : $what")
    }

    fun change(transform: (Settings) -> Settings) {
        val wanted = runBlocking { repo.update(transform); repo.settings.first() }
        if (::controller.isInitialized) until("réglages reçus") { service.wantedSettings == wanted }
    }

    fun pass(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    fun waitSeconds(s: Int) = repeat(s) { pass(1_000) }

    private fun node(pkg: String, v: FakeView): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
        packageName = pkg
        className = "android.view.View"
        isVisibleToUser = v.visible
        isSelected = v.selected
        v.id?.let { viewIdResourceName = "$pkg:id/$it" }
        setBoundsInScreen(Rect(0, 0, 100, 100))
    }

    /** Change l'écran affiché, sans événement. */
    fun screen(pkg: String, vararg views: FakeView) {
        service.root = node(pkg, FakeView(null)).also { r -> views.forEach { shadowOf(r).addChild(node(pkg, it)) } }
    }

    fun event(type: Int, pkg: String, edit: AccessibilityEvent.() -> Unit = {}) {
        if (service.eventTypes and type == 0) return
        @Suppress("DEPRECATION")
        service.onAccessibilityEvent(AccessibilityEvent.obtain(type).apply { packageName = pkg; edit() })
    }

    /** Ouvre un écran : il s'affiche et Android envoie « changement de fenêtre ». */
    fun open(pkg: String, vararg views: FakeView) {
        screen(pkg, *views)
        event(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, pkg)
    }

    fun open(pkg: String, vararg ids: String) = open(pkg, *ids.map { FakeView(it) }.toTypedArray())
    fun home() = open(LAUNCHER, "workspace")
    fun shorts() = open(YOUTUBE, "reel_recycler")
    fun youtube() = open(YOUTUBE, "results")
    fun reels() = open(INSTAGRAM, "clips_viewer_view_pager")

    companion object {
        const val YOUTUBE = "com.google.android.youtube"
        const val INSTAGRAM = "com.instagram.android"
        const val LAUNCHER = "com.sec.android.app.launcher"
        const val DAY = 24 * 3_600_000L
        private var startDay = 20_000L

        /** Chaque test vit un autre jour, à 10 h UTC : les stats enregistrées ne se mélangent pas. */
        fun nextStart(): Long { startDay += 50; return startDay * DAY + 10 * 3_600_000L }
    }
}

package app.antiscroll.service

import app.antiscroll.core.Detection
import app.antiscroll.core.TrackerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** État en direct publié par le service et affiché par l'appli (même processus). */
data class Live(
    val serviceRunning: Boolean = false,
    /** Antiscroll est ouvert à l'écran. */
    val appVisible: Boolean = false,
    val detection: Detection = Detection.Ignored,
    val tracker: TrackerState = TrackerState(),
)

object LiveStatus {
    private val _live = MutableStateFlow(Live())
    val live: StateFlow<Live> = _live
    fun set(transform: (Live) -> Live) { _live.value = transform(_live.value) }
}

package app.antiscroll.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.antiscroll.core.DayStats
import app.antiscroll.core.SavedPause
import app.antiscroll.core.pruneHistory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.statsStore by preferencesDataStore(name = "stats")

/** Historique quotidien (30 jours max), stocké uniquement sur le téléphone. */
class StatsRepository(private val context: Context) {
    private val key = stringSetPreferencesKey("days")
    private val pauseKey = stringPreferencesKey("pause")

    val history: Flow<List<DayStats>> = context.statsStore.data.map { prefs ->
        prefs[key].orEmpty().mapNotNull(DayStats::decode).sortedBy { it.epochDay }
    }

    suspend fun day(epochDay: Long): DayStats? = history.first().firstOrNull { it.epochDay == epochDay }

    /** Dernière pause enregistrée ; peut être déjà finie. */
    suspend fun pause(): SavedPause? = context.statsStore.data.first()[pauseKey]?.let(SavedPause::decode)

    suspend fun savePause(pause: SavedPause?) = edit { prefs ->
        if (pause == null) prefs.remove(pauseKey) else prefs[pauseKey] = SavedPause.encode(pause)
    }

    suspend fun save(day: DayStats) = edit { prefs ->
        val all = prefs[key].orEmpty().mapNotNull(DayStats::decode).filter { it.epochDay != day.epochDay } + day
        prefs[key] = pruneHistory(all, today = maxOf(day.epochDay, all.maxOf { it.epochDay })).map(DayStats::encode).toSet()
    }

    /**
     * Écrit hors du fil principal : DataStore prépare l'écriture sur le fil de l'appelant, et un
     * service arrêté à ce moment-là bloquerait les écritures suivantes.
     */
    private suspend fun edit(change: (MutablePreferences) -> Unit) {
        withContext(Dispatchers.IO) { context.statsStore.edit { change(it) } }
    }
}

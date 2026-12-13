package app.antiscroll.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.antiscroll.core.DayStats
import app.antiscroll.core.pruneHistory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.statsStore by preferencesDataStore(name = "stats")

/** Historique quotidien (30 jours max), stocké uniquement sur le téléphone. */
class StatsRepository(private val context: Context) {
    private val key = stringSetPreferencesKey("days")

    val history: Flow<List<DayStats>> = context.statsStore.data.map { prefs ->
        prefs[key].orEmpty().mapNotNull(DayStats::decode).sortedBy { it.epochDay }
    }

    suspend fun day(epochDay: Long): DayStats? = history.first().firstOrNull { it.epochDay == epochDay }

    suspend fun save(day: DayStats) {
        context.statsStore.edit { prefs ->
            val all = prefs[key].orEmpty().mapNotNull(DayStats::decode).filter { it.epochDay != day.epochDay } + day
            prefs[key] = pruneHistory(all, today = maxOf(day.epochDay, all.maxOf { it.epochDay })).map(DayStats::encode).toSet()
        }
    }
}

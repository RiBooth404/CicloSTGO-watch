package com.example.watch.data

import android.content.ComponentName
import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.example.watch.complication.CicloComplicationService
import com.example.watch.tile.CicloTileService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.watchStatsDataStore by preferencesDataStore(name = "ciclostgo_watch_stats")

data class WatchStatsSnapshot(
    val totalDistanceKm: Double = 0.0,
    val totalRides: Long = 0L,
    val weeklyGoalKm: Double = 50.0,
    val activeRecording: Boolean = false
)

class WatchStatsStore(private val context: Context) {

    private val keyTotalKm = doublePreferencesKey("total_distance_km")
    private val keyTotalRides = longPreferencesKey("total_rides")
    private val keyWeeklyGoalKm = doublePreferencesKey("weekly_goal_km")
    private val keyActiveRecording = longPreferencesKey("active_recording_flag")

    val statsFlow: Flow<WatchStatsSnapshot> = context.watchStatsDataStore.data.map { prefs ->
        WatchStatsSnapshot(
            totalDistanceKm = prefs[keyTotalKm] ?: 0.0,
            totalRides = prefs[keyTotalRides] ?: 0L,
            weeklyGoalKm = prefs[keyWeeklyGoalKm] ?: 50.0,
            activeRecording = (prefs[keyActiveRecording] ?: 0L) == 1L
        )
    }

    suspend fun getSnapshot(): WatchStatsSnapshot = statsFlow.first()

    suspend fun updateFromPhone(totalKm: Double, totalRides: Long, recording: Boolean) {
        context.watchStatsDataStore.edit { prefs ->
            if (totalKm >= 0.0) prefs[keyTotalKm] = totalKm
            if (totalRides >= 0L) prefs[keyTotalRides] = totalRides
            prefs[keyActiveRecording] = if (recording) 1L else 0L
        }
        requestSurfacesUpdate()
    }

    suspend fun recordStandaloneRide(distanceKm: Double) {
        context.watchStatsDataStore.edit { prefs ->
            val currentKm = prefs[keyTotalKm] ?: 0.0
            val currentRides = prefs[keyTotalRides] ?: 0L
            prefs[keyTotalKm] = currentKm + distanceKm.coerceAtLeast(0.0)
            prefs[keyTotalRides] = currentRides + 1L
            prefs[keyActiveRecording] = 0L
        }
        requestSurfacesUpdate()
    }

    suspend fun setRecordingFlag(recording: Boolean) {
        context.watchStatsDataStore.edit { prefs ->
            prefs[keyActiveRecording] = if (recording) 1L else 0L
        }
        requestSurfacesUpdate()
    }

    fun requestSurfacesUpdate() {
        try {
            TileService.getUpdater(context).requestUpdate(CicloTileService::class.java)
        } catch (_: Exception) {
        }
        try {
            ComplicationDataSourceUpdateRequester.create(
                context,
                ComponentName(context, CicloComplicationService::class.java)
            ).requestUpdateAll()
        } catch (_: Exception) {
        }
    }
}

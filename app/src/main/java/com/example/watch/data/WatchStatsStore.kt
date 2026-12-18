package com.example.watch.data

import android.content.ComponentName
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.example.watch.complication.CicloComplicationService
import com.example.watch.model.WatchSavedRide
import com.example.watch.tile.CicloTileService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.watchStatsDataStore by preferencesDataStore(name = "ciclostgo_watch_stats")

data class WatchStatsSnapshot(
    val totalDistanceKm: Double = 0.0,
    val totalRides: Long = 0L,
    val weeklyGoalKm: Double = 50.0,
    val activeRecording: Boolean = false,
    val isSignedIn: Boolean = false,
    val userName: String = "",
    val userEmail: String = "",
    val bikeType: String = "",
    val friendCode: String = "",
    val recentRides: List<WatchSavedRide> = emptyList()
)

class WatchStatsStore(private val context: Context) {

    private val keyTotalKm = doublePreferencesKey("total_distance_km")
    private val keyTotalRides = longPreferencesKey("total_rides")
    private val keyWeeklyGoalKm = doublePreferencesKey("weekly_goal_km")
    private val keyActiveRecording = longPreferencesKey("active_recording_flag")
    private val keySignedIn = booleanPreferencesKey("account_signed_in")
    private val keyUserName = stringPreferencesKey("account_user_name")
    private val keyUserEmail = stringPreferencesKey("account_user_email")
    private val keyBikeType = stringPreferencesKey("account_bike_type")
    private val keyFriendCode = stringPreferencesKey("account_friend_code")
    private val keyRecentRidesJson = stringPreferencesKey("recent_rides_json")

    val statsFlow: Flow<WatchStatsSnapshot> = context.watchStatsDataStore.data.map { prefs ->
        WatchStatsSnapshot(
            totalDistanceKm = prefs[keyTotalKm] ?: 0.0,
            totalRides = prefs[keyTotalRides] ?: 0L,
            weeklyGoalKm = prefs[keyWeeklyGoalKm] ?: 50.0,
            activeRecording = (prefs[keyActiveRecording] ?: 0L) == 1L,
            isSignedIn = prefs[keySignedIn] ?: false,
            userName = prefs[keyUserName] ?: "",
            userEmail = prefs[keyUserEmail] ?: "",
            bikeType = prefs[keyBikeType] ?: "",
            friendCode = prefs[keyFriendCode] ?: "",
            recentRides = parseRides(prefs[keyRecentRidesJson])
        )
    }

    suspend fun getSnapshot(): WatchStatsSnapshot = statsFlow.first()

    suspend fun updateFromPhone(
        totalKm: Double,
        totalRides: Long,
        recording: Boolean,
        isSignedIn: Boolean,
        userName: String,
        userEmail: String,
        bikeType: String,
        friendCode: String
    ) {
        context.watchStatsDataStore.edit { prefs ->
            if (totalKm >= 0.0) prefs[keyTotalKm] = totalKm
            if (totalRides >= 0L) prefs[keyTotalRides] = totalRides
            prefs[keyActiveRecording] = if (recording) 1L else 0L
            prefs[keySignedIn] = isSignedIn
            if (userName.isNotBlank()) prefs[keyUserName] = userName
            if (userEmail.isNotBlank()) prefs[keyUserEmail] = userEmail
            if (bikeType.isNotBlank()) prefs[keyBikeType] = bikeType
            if (friendCode.isNotBlank()) prefs[keyFriendCode] = friendCode
        }
        requestSurfacesUpdate()
    }

    suspend fun recordStandaloneRide(ride: WatchSavedRide) {
        context.watchStatsDataStore.edit { prefs ->
            val currentKm = prefs[keyTotalKm] ?: 0.0
            val currentRides = prefs[keyTotalRides] ?: 0L
            prefs[keyTotalKm] = currentKm + ride.distanceKm.coerceAtLeast(0.0)
            prefs[keyTotalRides] = currentRides + 1L
            prefs[keyActiveRecording] = 0L

            val existing = parseRides(prefs[keyRecentRidesJson])
            val updated = (listOf(ride) + existing).take(10)
            prefs[keyRecentRidesJson] = serializeRides(updated)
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

    private fun parseRides(raw: String?): List<WatchSavedRide> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        WatchSavedRide(
                            timestampMs = obj.optLong("ts", 0L),
                            distanceKm = obj.optDouble("km", 0.0),
                            durationSeconds = obj.optLong("sec", 0L),
                            avgSpeedKmh = obj.optDouble("avg", 0.0),
                            maxSpeedKmh = obj.optDouble("max", 0.0),
                            caloriesKcal = obj.optDouble("kcal", 0.0)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeRides(rides: List<WatchSavedRide>): String {
        val arr = JSONArray()
        for (r in rides) {
            arr.put(
                JSONObject().apply {
                    put("ts", r.timestampMs)
                    put("km", r.distanceKm)
                    put("sec", r.durationSeconds)
                    put("avg", r.avgSpeedKmh)
                    put("max", r.maxSpeedKmh)
                    put("kcal", r.caloriesKcal)
                }
            )
        }
        return arr.toString()
    }
}

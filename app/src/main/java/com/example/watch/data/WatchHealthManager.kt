package com.example.watch.data

import android.content.Context
import android.util.Log
import androidx.health.services.client.ExerciseUpdateCallback
import androidx.health.services.client.HealthServices
import androidx.health.services.client.data.Availability
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.ExerciseConfig
import androidx.health.services.client.data.ExerciseLapSummary
import androidx.health.services.client.data.ExerciseType
import androidx.health.services.client.data.ExerciseUpdate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await

/**
 * Streams real-time Heart Rate (BPM) and Calories (kcal) from Wear OS Health Services
 * during an active biking session, with graceful fallback when sensors are unavailable.
 */
class WatchHealthManager(context: Context) {

    private val exerciseClient = HealthServices.getClient(context).exerciseClient

    private val _heartRateBpm = MutableStateFlow(0)
    val heartRateBpm: StateFlow<Int> = _heartRateBpm.asStateFlow()

    private val _caloriesKcal = MutableStateFlow(0.0)
    val caloriesKcal: StateFlow<Double> = _caloriesKcal.asStateFlow()

    private val _isTracking = MutableStateFlow(false)
    val isTracking: StateFlow<Boolean> = _isTracking.asStateFlow()

    private var callbackRegistered = false

    private val updateCallback = object : ExerciseUpdateCallback {
        override fun onExerciseUpdateReceived(update: ExerciseUpdate) {
            val metrics = update.latestMetrics
            val hr = metrics.getData(DataType.HEART_RATE_BPM).lastOrNull()?.value
            if (hr != null && hr > 0.0) {
                _heartRateBpm.value = hr.toInt()
            }
            val kcal = metrics.getData(DataType.CALORIES_TOTAL)?.total
            if (kcal != null && kcal >= 0.0) {
                _caloriesKcal.value = kcal
            }
        }

        override fun onLapSummaryReceived(lapSummary: ExerciseLapSummary) = Unit

        override fun onRegistered() {
            callbackRegistered = true
        }

        override fun onRegistrationFailed(throwable: Throwable) {
            Log.w(TAG, "Exercise callback registration failed: ${throwable.message}")
            callbackRegistered = false
        }

        override fun onAvailabilityChanged(dataType: DataType<*, *>, availability: Availability) = Unit
    }

    suspend fun startBikingSession() {
        if (_isTracking.value) return
        try {
            val capabilities = exerciseClient.getCapabilitiesAsync().await()
            val bikingCaps = capabilities.getExerciseTypeCapabilities(ExerciseType.BIKING)
            val supportedTypes = mutableSetOf<DataType<*, *>>()
            if (DataType.HEART_RATE_BPM in bikingCaps.supportedDataTypes) {
                supportedTypes.add(DataType.HEART_RATE_BPM)
            }
            if (DataType.CALORIES_TOTAL in bikingCaps.supportedDataTypes) {
                supportedTypes.add(DataType.CALORIES_TOTAL)
            }
            if (supportedTypes.isEmpty()) {
                Log.i(TAG, "No supported Health Services biking metrics on this device.")
                return
            }

            if (!callbackRegistered) {
                exerciseClient.setUpdateCallback(updateCallback)
            }

            val config = ExerciseConfig.builder(ExerciseType.BIKING)
                .setDataTypes(supportedTypes)
                .setIsAutoPauseAndResumeEnabled(false)
                .setIsGpsEnabled(false) // GPS handled by FusedLocationProvider
                .build()

            exerciseClient.startExerciseAsync(config).await()
            _isTracking.value = true
        } catch (e: Exception) {
            Log.w(TAG, "Health Services start skipped: ${e.message}")
        }
    }

    suspend fun pauseBikingSession() {
        if (!_isTracking.value) return
        try {
            exerciseClient.pauseExerciseAsync().await()
        } catch (e: Exception) {
            Log.w(TAG, "Health Services pause warning: ${e.message}")
        }
    }

    suspend fun resumeBikingSession() {
        if (!_isTracking.value) return
        try {
            exerciseClient.resumeExerciseAsync().await()
        } catch (e: Exception) {
            Log.w(TAG, "Health Services resume warning: ${e.message}")
        }
    }

    suspend fun endBikingSession() {
        if (!_isTracking.value) return
        try {
            exerciseClient.endExerciseAsync().await()
        } catch (e: Exception) {
            Log.w(TAG, "Health Services end warning: ${e.message}")
        } finally {
            _isTracking.value = false
            _heartRateBpm.value = 0
            _caloriesKcal.value = 0.0
        }
    }

    companion object {
        private const val TAG = "WatchHealthManager"
    }
}

package com.example.watch.data

import android.content.Context
import com.example.watch.model.WatchAlertType
import com.example.watch.model.WatchCheckpointCategory
import com.example.watch.model.WatchRideSource
import com.example.watch.model.WatchRideState
import com.example.watch.service.WatchRideService
import com.example.watch.service.WatchRideSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject

class WatchRideRepository private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val wearClient = WatchWearClient(appContext)
    val healthManager = WatchHealthManager(appContext)
    val statsStore = WatchStatsStore(appContext)

    private val _phoneState = MutableStateFlow(PhoneRideSnapshot())
    private val _phoneConnected = MutableStateFlow(false)
    private val _statusBanner = MutableStateFlow<String?>(null)

    val uiState: StateFlow<WatchRideState> = combine(
        _phoneState,
        _phoneConnected,
        WatchRideSession.state,
        healthManager.heartRateBpm,
        healthManager.caloriesKcal,
        statsStore.statsFlow,
        _statusBanner
    ) { values ->
        val phone = values[0] as PhoneRideSnapshot
        val connected = values[1] as Boolean
        val standalone = values[2] as com.example.watch.service.StandaloneRideState
        val bpm = values[3] as Int
        val kcal = values[4] as Double
        val stats = values[5] as WatchStatsSnapshot
        val banner = values[6] as String?

        when {
            standalone.recording -> WatchRideState(
                source = WatchRideSource.WATCH_STANDALONE,
                phoneConnected = connected,
                recording = true,
                paused = standalone.paused,
                elapsedSeconds = standalone.elapsedSeconds,
                distanceMeters = standalone.distanceMeters,
                currentSpeedKmh = standalone.currentSpeedKmh,
                avgSpeedKmh = standalone.avgSpeedKmh,
                maxSpeedKmh = standalone.maxSpeedKmh,
                currentAltitudeM = standalone.currentAltitudeM,
                elevationGainM = standalone.elevationGainM,
                checkpointsMarked = standalone.checkpointsMarked,
                heartRateBpm = bpm,
                caloriesKcal = kcal,
                totalDistanceKm = stats.totalDistanceKm,
                totalRides = stats.totalRides,
                statusBanner = banner
            )

            phone.recording -> WatchRideState(
                source = WatchRideSource.PHONE_SYNC,
                phoneConnected = connected,
                recording = true,
                paused = phone.paused,
                elapsedSeconds = phone.elapsedSeconds,
                distanceMeters = phone.distanceMeters,
                currentSpeedKmh = phone.currentSpeedKmh,
                avgSpeedKmh = phone.avgSpeedKmh,
                maxSpeedKmh = phone.maxSpeedKmh,
                currentAltitudeM = phone.currentAltitudeM,
                elevationGainM = phone.elevationGainM,
                checkpointsMarked = phone.checkpointsMarked,
                heartRateBpm = bpm,
                caloriesKcal = kcal,
                destinationName = phone.destinationName,
                nextInstruction = phone.nextInstruction,
                remainingDistanceMeters = phone.remainingDistanceMeters,
                totalDistanceKm = stats.totalDistanceKm,
                totalRides = stats.totalRides,
                statusBanner = banner
            )

            else -> WatchRideState(
                source = WatchRideSource.IDLE,
                phoneConnected = connected,
                recording = false,
                heartRateBpm = bpm,
                caloriesKcal = kcal,
                totalDistanceKm = stats.totalDistanceKm,
                totalRides = stats.totalRides,
                statusBanner = banner
            )
        }
    }.stateIn(scope, SharingStarted.Eagerly, WatchRideState())

    fun refreshConnectionAndState() {
        scope.launch {
            val nodeId = wearClient.findConnectedPhoneNodeId()
            _phoneConnected.value = nodeId != null
            if (nodeId != null) {
                wearClient.requestRideState()
            }
        }
    }

    fun startRide() {
        scope.launch {
            val sentToPhone = wearClient.sendStartRide()
            if (sentToPhone) {
                _phoneConnected.value = true
                healthManager.startBikingSession()
                WatchRideService.startHealthCompanion(appContext)
                statsStore.setRecordingFlag(true)
                postBanner("Rodada iniciada en teléfono")
            } else {
                _phoneConnected.value = false
                WatchRideSession.start()
                healthManager.startBikingSession()
                WatchRideService.startStandalone(appContext)
                statsStore.setRecordingFlag(true)
                postBanner("Modo reloj GPS activo")
            }
        }
    }

    fun togglePause() {
        scope.launch {
            if (WatchRideSession.state.value.recording) {
                WatchRideSession.togglePause()
                if (WatchRideSession.state.value.paused) {
                    healthManager.pauseBikingSession()
                } else {
                    healthManager.resumeBikingSession()
                }
            } else {
                wearClient.sendPauseResume()
                if (!_phoneState.value.paused) {
                    healthManager.pauseBikingSession()
                } else {
                    healthManager.resumeBikingSession()
                }
            }
        }
    }

    fun stopRide() {
        scope.launch {
            if (WatchRideSession.state.value.recording) {
                val snap = WatchRideSession.stopAndSnapshot()
                healthManager.endBikingSession()
                WatchRideService.stop(appContext)
                statsStore.recordStandaloneRide(snap.distanceMeters / 1000.0)
                postBanner("Rodada guardada en reloj")
            } else {
                wearClient.sendStopRide()
                healthManager.endBikingSession()
                WatchRideService.stop(appContext)
                statsStore.setRecordingFlag(false)
                postBanner("Rodada finalizada")
            }
        }
    }

    fun markCheckpoint(category: WatchCheckpointCategory) {
        scope.launch {
            val sent = wearClient.sendMarkCheckpoint(category)
            if (WatchRideSession.state.value.recording) {
                WatchRideSession.incrementCheckpoints()
            }
            if (sent) {
                postBanner("Checkpoint ${category.labelEs} enviado")
            } else {
                postBanner("Checkpoint marcado localmente")
            }
        }
    }

    fun reportAlert(type: WatchAlertType) {
        scope.launch {
            val sent = wearClient.sendReportAlert(type)
            if (sent) {
                postBanner("Alerta '${type.shortEs}' enviada")
            } else {
                postBanner("Sin conexión al teléfono")
            }
        }
    }

    suspend fun pushHealthToPhoneIfConnected() {
        val bpm = healthManager.heartRateBpm.value
        val kcal = healthManager.caloriesKcal.value
        if (bpm > 0 || kcal > 0.0) {
            wearClient.sendHealthSync(bpm, kcal)
        }
    }

    fun onPhoneRideStateJson(jsonStr: String) {
        scope.launch {
            try {
                val json = JSONObject(jsonStr)
                val wasRecording = _phoneState.value.recording
                val nowRecording = json.optBoolean("recording", false)
                val snap = PhoneRideSnapshot(
                    recording = nowRecording,
                    paused = json.optBoolean("paused", false),
                    elapsedSeconds = json.optLong("elapsedSeconds", 0L),
                    distanceMeters = json.optDouble("distanceMeters", 0.0),
                    currentSpeedKmh = json.optDouble("currentSpeedKmh", 0.0),
                    avgSpeedKmh = json.optDouble("avgSpeedKmh", 0.0),
                    maxSpeedKmh = json.optDouble("maxSpeedKmh", 0.0),
                    currentAltitudeM = json.optDouble("currentAltitudeM", 570.0),
                    elevationGainM = json.optDouble("elevationGainM", 0.0),
                    checkpointsMarked = json.optInt("checkpointsMarked", 0),
                    destinationName = json.optString("destinationName", ""),
                    nextInstruction = json.optString("nextInstruction", ""),
                    remainingDistanceMeters = json.optDouble("remainingDistanceMeters", 0.0)
                )
                _phoneConnected.value = true
                _phoneState.value = snap

                val totalKm = json.optDouble("totalDistanceKm", -1.0)
                val totalRides = json.optLong("totalRides", -1L)
                statsStore.updateFromPhone(totalKm, totalRides, nowRecording)

                if (!wasRecording && nowRecording && !WatchRideSession.state.value.recording) {
                    healthManager.startBikingSession()
                    WatchRideService.startHealthCompanion(appContext)
                } else if (wasRecording && !nowRecording && !WatchRideSession.state.value.recording) {
                    healthManager.endBikingSession()
                    WatchRideService.stop(appContext)
                }
            } catch (_: Exception) {
            }
        }
    }

    fun onPhoneAckJson(jsonStr: String) {
        try {
            val json = JSONObject(jsonStr)
            val msg = json.optString("message", "")
            if (msg.isNotBlank()) {
                postBanner(msg)
            }
        } catch (_: Exception) {
        }
    }

    fun onPhoneCapabilityChanged(connected: Boolean) {
        _phoneConnected.value = connected
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    private fun postBanner(msg: String) {
        _statusBanner.value = msg
    }

    data class PhoneRideSnapshot(
        val recording: Boolean = false,
        val paused: Boolean = false,
        val elapsedSeconds: Long = 0L,
        val distanceMeters: Double = 0.0,
        val currentSpeedKmh: Double = 0.0,
        val avgSpeedKmh: Double = 0.0,
        val maxSpeedKmh: Double = 0.0,
        val currentAltitudeM: Double = 570.0,
        val elevationGainM: Double = 0.0,
        val checkpointsMarked: Int = 0,
        val destinationName: String = "",
        val nextInstruction: String = "",
        val remainingDistanceMeters: Double = 0.0
    )

    companion object {
        @Volatile
        private var INSTANCE: WatchRideRepository? = null

        fun getInstance(context: Context): WatchRideRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: WatchRideRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}

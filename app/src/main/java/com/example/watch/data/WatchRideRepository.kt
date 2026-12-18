package com.example.watch.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.example.watch.model.WatchAlertType
import com.example.watch.model.WatchBikeway
import com.example.watch.model.WatchCheckpointCategory
import com.example.watch.model.WatchRideMode
import com.example.watch.model.WatchRideSource
import com.example.watch.model.WatchRideState
import com.example.watch.model.WatchSavedRide
import com.example.watch.service.WatchRideService
import com.example.watch.service.WatchRideSession
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

class WatchRideRepository private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val wearClient = WatchWearClient(appContext)
    val healthManager = WatchHealthManager(appContext)
    val statsStore = WatchStatsStore(appContext)
    private val bikewaysRepo = WatchBikewaysRepository(appContext)

    private val _phoneState = MutableStateFlow(PhoneRideSnapshot())
    private val _phoneConnected = MutableStateFlow(false)
    private val _preferredMode = MutableStateFlow(WatchRideMode.AUTO)
    private val _passiveLocation = MutableStateFlow<Location?>(null)
    private val _statusBanner = MutableStateFlow<String?>(null)

    private val _bikeways = MutableStateFlow<List<WatchBikeway>>(emptyList())
    val bikeways: StateFlow<List<WatchBikeway>> = _bikeways.asStateFlow()

    private val _nearestBikeway = MutableStateFlow<String?>(null)
    val nearestBikeway: StateFlow<String?> = _nearestBikeway.asStateFlow()

    init {
        scope.launch {
            val loaded = bikewaysRepo.loadSantiagoBikeways()
            _bikeways.value = loaded
            val loc = _passiveLocation.value
            val lat = loc?.latitude ?: -33.4372
            val lng = loc?.longitude ?: -70.6344
            _nearestBikeway.value = bikewaysRepo.findNearestBikewayName(loaded, lat, lng)
        }
    }

    val uiState: StateFlow<WatchRideState> = combine(
        _phoneState,
        _phoneConnected,
        _preferredMode,
        WatchRideSession.state,
        healthManager.heartRateBpm,
        healthManager.caloriesKcal,
        statsStore.statsFlow,
        _passiveLocation,
        _statusBanner
    ) { values ->
        val phone = values[0] as PhoneRideSnapshot
        val connected = values[1] as Boolean
        val mode = values[2] as WatchRideMode
        val standalone = values[3] as com.example.watch.service.StandaloneRideState
        val bpm = values[4] as Int
        val kcal = values[5] as Double
        val stats = values[6] as WatchStatsSnapshot
        val passiveLoc = values[7] as Location?
        val banner = values[8] as String?

        when {
            standalone.recording -> WatchRideState(
                source = WatchRideSource.WATCH_STANDALONE,
                preferredMode = mode,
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
                currentLat = standalone.currentLat,
                currentLng = standalone.currentLng,
                hasGpsFix = standalone.hasGpsFix,
                trackPoints = standalone.trackPoints,
                totalDistanceKm = stats.totalDistanceKm,
                totalRides = stats.totalRides,
                isSignedIn = stats.isSignedIn,
                userName = stats.userName,
                userEmail = stats.userEmail,
                bikeType = stats.bikeType,
                friendCode = stats.friendCode,
                recentRides = stats.recentRides,
                statusBanner = banner
            )

            phone.recording -> WatchRideState(
                source = WatchRideSource.PHONE_SYNC,
                preferredMode = mode,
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
                currentLat = passiveLoc?.latitude ?: -33.4372,
                currentLng = passiveLoc?.longitude ?: -70.6344,
                hasGpsFix = passiveLoc != null,
                destinationName = phone.destinationName,
                nextInstruction = phone.nextInstruction,
                remainingDistanceMeters = phone.remainingDistanceMeters,
                totalDistanceKm = stats.totalDistanceKm,
                totalRides = stats.totalRides,
                isSignedIn = stats.isSignedIn,
                userName = stats.userName,
                userEmail = stats.userEmail,
                bikeType = stats.bikeType,
                friendCode = stats.friendCode,
                recentRides = stats.recentRides,
                statusBanner = banner
            )

            else -> WatchRideState(
                source = WatchRideSource.IDLE,
                preferredMode = mode,
                phoneConnected = connected,
                recording = false,
                currentSpeedKmh = passiveLoc?.takeIf { it.hasSpeed() }?.let { (it.speed * 3.6).coerceAtLeast(0.0) } ?: 0.0,
                currentAltitudeM = passiveLoc?.takeIf { it.hasAltitude() }?.altitude ?: 570.0,
                currentLat = passiveLoc?.latitude ?: -33.4372,
                currentLng = passiveLoc?.longitude ?: -70.6344,
                hasGpsFix = passiveLoc != null,
                heartRateBpm = bpm,
                caloriesKcal = kcal,
                totalDistanceKm = stats.totalDistanceKm,
                totalRides = stats.totalRides,
                isSignedIn = stats.isSignedIn,
                userName = stats.userName,
                userEmail = stats.userEmail,
                bikeType = stats.bikeType,
                friendCode = stats.friendCode,
                recentRides = stats.recentRides,
                statusBanner = banner
            )
        }
    }.stateIn(scope, SharingStarted.Eagerly, WatchRideState())

    fun cycleRideMode() {
        val next = when (_preferredMode.value) {
            WatchRideMode.AUTO -> WatchRideMode.WATCH_ONLY
            WatchRideMode.WATCH_ONLY -> WatchRideMode.PHONE_SYNC
            WatchRideMode.PHONE_SYNC -> WatchRideMode.AUTO
        }
        _preferredMode.value = next
        postBanner("Modo: ${next.labelEs}")
    }

    fun refreshConnectionAndState() {
        scope.launch {
            val nodeId = wearClient.findConnectedPhoneNodeId()
            _phoneConnected.value = nodeId != null
            if (nodeId != null) {
                wearClient.requestRideState()
            }
            refreshPassiveLocation()
        }
    }

    fun refreshPassiveLocation() {
        val hasFine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return

        scope.launch {
            try {
                val client = LocationServices.getFusedLocationProviderClient(appContext)
                val loc = client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null).await()
                    ?: client.lastLocation.await()
                if (loc != null) {
                    _passiveLocation.value = loc
                    _nearestBikeway.value = bikewaysRepo.findNearestBikewayName(
                        _bikeways.value,
                        loc.latitude,
                        loc.longitude
                    )
                }
            } catch (_: Exception) {
            }
        }
    }

    fun startRide() {
        if (WatchRideSession.state.value.recording || _phoneState.value.recording) return

        scope.launch {
            val mode = _preferredMode.value
            val tryPhone = mode != WatchRideMode.WATCH_ONLY && wearClient.findConnectedPhoneNodeId() != null

            if (tryPhone) {
                postBanner("Conectando con teléfono...")
                val sent = wearClient.sendStartRide()
                if (sent) {
                    val phoneStarted = withTimeoutOrNull(1800L) {
                        _phoneState.first { it.recording }
                    } != null
                    if (phoneStarted) {
                        _phoneConnected.value = true
                        healthManager.startBikingSession()
                        WatchRideService.startHealthCompanion(appContext)
                        statsStore.setRecordingFlag(true)
                        postBanner("Rodada iniciada en teléfono")
                        return@launch
                    }
                }
                if (mode == WatchRideMode.PHONE_SYNC) {
                    postBanner("Abre CicloSTGO en tu teléfono")
                    return@launch
                }
            }

            // Standalone GPS ride (immediate, works without phone!)
            startStandaloneNow()
        }
    }

    private suspend fun startStandaloneNow() {
        val loc = _passiveLocation.value
        WatchRideSession.start(
            seedLat = loc?.latitude,
            seedLng = loc?.longitude,
            seedAlt = loc?.takeIf { it.hasAltitude() }?.altitude ?: 570.0
        )
        healthManager.startBikingSession()
        WatchRideService.startStandalone(appContext)
        statsStore.setRecordingFlag(true)
        postBanner("Rodada GPS iniciada en reloj")
    }

    fun togglePause() {
        scope.launch {
            if (WatchRideSession.state.value.recording) {
                WatchRideSession.togglePause()
                if (WatchRideSession.state.value.paused) {
                    healthManager.pauseBikingSession()
                    postBanner("Rodada en pausa")
                } else {
                    healthManager.resumeBikingSession()
                    postBanner("Rodada reanudada")
                }
            } else if (_phoneState.value.recording) {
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
                val kcal = healthManager.caloriesKcal.value
                healthManager.endBikingSession()
                WatchRideService.stop(appContext)
                val saved = WatchSavedRide(
                    timestampMs = System.currentTimeMillis(),
                    distanceKm = snap.distanceMeters / 1000.0,
                    durationSeconds = snap.elapsedSeconds,
                    avgSpeedKmh = snap.avgSpeedKmh,
                    maxSpeedKmh = snap.maxSpeedKmh,
                    caloriesKcal = kcal
                )
                statsStore.recordStandaloneRide(saved)
                postBanner("Rodada guardada (${String.format("%.2f", saved.distanceKm)} km)")
            } else if (_phoneState.value.recording) {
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
                postBanner("Checkpoint ${category.labelEs} guardado")
            }
        }
    }

    fun reportAlert(type: WatchAlertType) {
        scope.launch {
            val sent = wearClient.sendReportAlert(type)
            if (sent) {
                postBanner("Alerta '${type.shortEs}' enviada")
            } else {
                postBanner("Sin teléfono: alerta local")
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
                val isSignedIn = json.optBoolean("isSignedIn", false)
                val userName = json.optString("userName", "")
                val userEmail = json.optString("userEmail", "")
                val bikeType = json.optString("bikeType", "")
                val friendCode = json.optString("friendCode", "")
                statsStore.updateFromPhone(
                    totalKm = totalKm,
                    totalRides = totalRides,
                    recording = nowRecording,
                    isSignedIn = isSignedIn,
                    userName = userName,
                    userEmail = userEmail,
                    bikeType = bikeType,
                    friendCode = friendCode
                )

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

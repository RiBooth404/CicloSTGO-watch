package com.example.watch.service

import android.location.Location
import android.os.SystemClock
import com.example.watch.model.LatLngPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class StandaloneRideState(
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
    val currentLat: Double = -33.4372,
    val currentLng: Double = -70.6344,
    val hasGpsFix: Boolean = false,
    val trackPoints: List<LatLngPoint> = emptyList()
)

/**
 * Standalone GPS + monotonic clock ride recorder for when the cyclist rides with only the watch.
 */
object WatchRideSession {

    private const val MAX_ACCURACY_M = 45f
    private const val MAX_BIKE_KMH = 72.0
    private const val MIN_POINT_SPACING_M = 4.0

    private val _state = MutableStateFlow(StandaloneRideState())
    val state: StateFlow<StandaloneRideState> = _state.asStateFlow()

    @Volatile private var startElapsedMs: Long = 0L
    @Volatile private var accumulatedPausedMs: Long = 0L
    @Volatile private var pauseStartedElapsedMs: Long = 0L
    @Volatile private var lastLat: Double? = null
    @Volatile private var lastLng: Double? = null
    @Volatile private var lastAlt: Double? = null
    @Volatile private var lastSampleMs: Long = 0L

    fun start(seedLat: Double? = null, seedLng: Double? = null, seedAlt: Double = 570.0) {
        val now = SystemClock.elapsedRealtime()
        startElapsedMs = now
        accumulatedPausedMs = 0L
        pauseStartedElapsedMs = 0L
        lastLat = seedLat
        lastLng = seedLng
        lastAlt = seedAlt
        lastSampleMs = if (seedLat != null) now else 0L
        val seedPoints = if (seedLat != null && seedLng != null) listOf(LatLngPoint(seedLat, seedLng)) else emptyList()
        _state.value = StandaloneRideState(
            recording = true,
            paused = false,
            currentAltitudeM = seedAlt,
            currentLat = seedLat ?: -33.4372,
            currentLng = seedLng ?: -70.6344,
            hasGpsFix = seedLat != null,
            trackPoints = seedPoints
        )
    }

    fun togglePause() {
        val now = SystemClock.elapsedRealtime()
        _state.update { cur ->
            if (!cur.recording) return@update cur
            if (!cur.paused) {
                pauseStartedElapsedMs = now
                val sec = computeElapsedSecondsLocked(now, paused = true)
                cur.copy(
                    paused = true,
                    elapsedSeconds = sec,
                    currentSpeedKmh = 0.0,
                    avgSpeedKmh = computeAvgSpeed(cur.distanceMeters, sec)
                )
            } else {
                if (pauseStartedElapsedMs > 0L) {
                    accumulatedPausedMs += (now - pauseStartedElapsedMs).coerceAtLeast(0L)
                    pauseStartedElapsedMs = 0L
                }
                lastSampleMs = now
                val sec = computeElapsedSecondsLocked(now, paused = false)
                cur.copy(
                    paused = false,
                    elapsedSeconds = sec,
                    avgSpeedKmh = computeAvgSpeed(cur.distanceMeters, sec)
                )
            }
        }
    }

    fun incrementCheckpoints() {
        _state.update { cur ->
            if (!cur.recording) cur else cur.copy(checkpointsMarked = cur.checkpointsMarked + 1)
        }
    }

    fun refreshClock() {
        val cur = _state.value
        if (!cur.recording) return
        val sec = computeElapsedSecondsLocked(SystemClock.elapsedRealtime(), cur.paused)
        if (sec != cur.elapsedSeconds) {
            _state.update { st ->
                if (!st.recording) st
                else st.copy(elapsedSeconds = sec, avgSpeedKmh = computeAvgSpeed(st.distanceMeters, sec))
            }
        }
    }

    fun onLocation(location: Location) {
        val cur = _state.value
        if (!cur.recording || cur.paused) return
        if (location.hasAccuracy() && location.accuracy > MAX_ACCURACY_M) return

        val now = SystemClock.elapsedRealtime()
        val elapsedSec = computeElapsedSecondsLocked(now, paused = false)
        val alt = if (location.hasAltitude() && location.altitude in -200.0..7000.0) {
            location.altitude
        } else {
            cur.currentAltitudeM
        }

        val prevLat = lastLat
        val prevLng = lastLng
        if (prevLat == null || prevLng == null) {
            lastLat = location.latitude
            lastLng = location.longitude
            lastAlt = alt
            lastSampleMs = now
            _state.update {
                it.copy(
                    elapsedSeconds = elapsedSec,
                    currentAltitudeM = alt,
                    currentLat = location.latitude,
                    currentLng = location.longitude,
                    hasGpsFix = true,
                    trackPoints = listOf(LatLngPoint(location.latitude, location.longitude))
                )
            }
            return
        }

        val segDist = haversineMeters(prevLat, prevLng, location.latitude, location.longitude)
        val dtSec = ((now - lastSampleMs).coerceAtLeast(1L)) / 1000.0
        val speedKmh = when {
            location.hasSpeed() && location.speed >= 0f -> (location.speed * 3.6).coerceIn(0.0, MAX_BIKE_KMH)
            dtSec >= 1.0 && segDist >= MIN_POINT_SPACING_M -> ((segDist / dtSec) * 3.6).coerceIn(0.0, MAX_BIKE_KMH)
            else -> 0.0
        }

        if (segDist < MIN_POINT_SPACING_M) {
            _state.update { st ->
                st.copy(
                    elapsedSeconds = elapsedSec,
                    currentSpeedKmh = speedKmh,
                    avgSpeedKmh = computeAvgSpeed(st.distanceMeters, elapsedSec),
                    currentLat = location.latitude,
                    currentLng = location.longitude,
                    hasGpsFix = true
                )
            }
            return
        }

        if (dtSec < 15.0 && (segDist / dtSec) * 3.6 > 85.0 && segDist > 40.0) return

        val prevAlt = lastAlt ?: alt
        val deltaAlt = alt - prevAlt
        val gain = if (deltaAlt in 1.8..45.0) deltaAlt else 0.0

        lastLat = location.latitude
        lastLng = location.longitude
        lastAlt = alt
        lastSampleMs = now

        _state.update { st ->
            val newDist = st.distanceMeters + segDist
            val newTrack = (st.trackPoints + LatLngPoint(location.latitude, location.longitude)).let { pts ->
                if (pts.size > 400) pts.filterIndexed { idx, _ -> idx == 0 || idx == pts.lastIndex || idx % 2 == 0 } else pts
            }
            st.copy(
                elapsedSeconds = elapsedSec,
                distanceMeters = newDist,
                currentSpeedKmh = speedKmh,
                avgSpeedKmh = computeAvgSpeed(newDist, elapsedSec),
                maxSpeedKmh = maxOf(st.maxSpeedKmh, speedKmh),
                currentAltitudeM = alt,
                elevationGainM = st.elevationGainM + gain,
                currentLat = location.latitude,
                currentLng = location.longitude,
                hasGpsFix = true,
                trackPoints = newTrack
            )
        }
    }

    fun stopAndSnapshot(): StandaloneRideState {
        val now = SystemClock.elapsedRealtime()
        val cur = _state.value
        val finalSec = if (cur.recording) computeElapsedSecondsLocked(now, cur.paused).coerceAtLeast(1L) else cur.elapsedSeconds
        val snap = cur.copy(
            elapsedSeconds = finalSec,
            avgSpeedKmh = computeAvgSpeed(cur.distanceMeters, finalSec)
        )
        startElapsedMs = 0L
        accumulatedPausedMs = 0L
        pauseStartedElapsedMs = 0L
        lastLat = null
        lastLng = null
        lastAlt = null
        lastSampleMs = 0L
        _state.value = StandaloneRideState()
        return snap
    }

    private fun computeElapsedSecondsLocked(nowMs: Long, paused: Boolean): Long {
        if (startElapsedMs <= 0L) return 0L
        val currentPause = if (paused && pauseStartedElapsedMs > 0L) (nowMs - pauseStartedElapsedMs).coerceAtLeast(0L) else 0L
        return ((nowMs - startElapsedMs - accumulatedPausedMs - currentPause).coerceAtLeast(0L)) / 1000L
    }

    private fun computeAvgSpeed(distanceMeters: Double, elapsedSeconds: Long): Double {
        if (elapsedSeconds < 3L || distanceMeters < 5.0) return 0.0
        return ((distanceMeters / 1000.0) / (elapsedSeconds / 3600.0)).coerceIn(0.0, MAX_BIKE_KMH)
    }

    fun haversineMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        return 2 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }
}

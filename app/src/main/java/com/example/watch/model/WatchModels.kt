package com.example.watch.model

enum class WatchRideSource {
    IDLE,
    PHONE_SYNC,
    WATCH_STANDALONE
}

enum class WatchRideMode(val labelEs: String) {
    AUTO("Auto"),
    WATCH_ONLY("Solo Reloj"),
    PHONE_SYNC("Teléfono")
}

data class LatLngPoint(
    val lat: Double,
    val lng: Double
)

enum class BikewayKind {
    DEDICATED,
    SHARED,
    PARK
}

data class WatchBikeway(
    val name: String,
    val kind: BikewayKind,
    val points: List<LatLngPoint>,
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double
)

data class WatchSavedRide(
    val timestampMs: Long,
    val distanceKm: Double,
    val durationSeconds: Long,
    val avgSpeedKmh: Double,
    val maxSpeedKmh: Double,
    val caloriesKcal: Double
)

enum class WatchAlertType(val labelEs: String, val shortEs: String) {
    OBSTRUCTION("Ciclovía bloqueada", "Bloqueo"),
    POTHOLE("Bache o grieta", "Bache"),
    TRAFFIC_HAZARD("Cruce peligroso", "Peligro"),
    GLASS_DEBRIS("Vidrios / escombros", "Vidrios"),
    BIKE_REPAIR("Bombín / taller", "Taller"),
    LIGHTING("Falta de luz", "Oscuro")
}

enum class WatchCheckpointCategory(val labelEs: String) {
    SCENIC("Mirador"),
    WATER("Agua"),
    REPAIR("Taller"),
    PARKING("Bicicletero"),
    CUSTOM("Rápido")
}

data class WatchRideState(
    val source: WatchRideSource = WatchRideSource.IDLE,
    val preferredMode: WatchRideMode = WatchRideMode.AUTO,
    val phoneConnected: Boolean = false,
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
    val heartRateBpm: Int = 0,
    val caloriesKcal: Double = 0.0,
    val currentLat: Double = -33.4372,
    val currentLng: Double = -70.6344,
    val hasGpsFix: Boolean = false,
    val trackPoints: List<LatLngPoint> = emptyList(),
    val destinationName: String = "",
    val nextInstruction: String = "",
    val remainingDistanceMeters: Double = 0.0,
    val totalDistanceKm: Double = 0.0,
    val totalRides: Long = 0L,
    val isSignedIn: Boolean = false,
    val userName: String = "",
    val userEmail: String = "",
    val bikeType: String = "",
    val friendCode: String = "",
    val recentRides: List<WatchSavedRide> = emptyList(),
    val statusBanner: String? = null
)

object WearProtocol {
    const val PHONE_CAPABILITY = "ciclostgo_phone_app"
    const val WATCH_CAPABILITY = "ciclostgo_watch_app"

    const val PATH_RIDE_STATE = "/ciclostgo/ride_state"
    const val PATH_CMD_START_RIDE = "/ciclostgo/cmd/start_ride"
    const val PATH_CMD_PAUSE_RESUME = "/ciclostgo/cmd/pause_resume"
    const val PATH_CMD_STOP_RIDE = "/ciclostgo/cmd/stop_ride"
    const val PATH_CMD_MARK_CHECKPOINT = "/ciclostgo/cmd/mark_checkpoint"
    const val PATH_CMD_REPORT_ALERT = "/ciclostgo/cmd/report_alert"
    const val PATH_CMD_SYNC_HEALTH = "/ciclostgo/cmd/sync_health"
    const val PATH_CMD_REQUEST_STATE = "/ciclostgo/cmd/request_state"
    const val PATH_ACK_ACTION = "/ciclostgo/ack/action"

    const val KEY_PAYLOAD = "payload_json"
}

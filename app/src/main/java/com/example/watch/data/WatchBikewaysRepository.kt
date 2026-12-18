package com.example.watch.data

import android.content.Context
import android.util.Log
import com.example.watch.model.BikewayKind
import com.example.watch.model.LatLngPoint
import com.example.watch.model.WatchBikeway
import com.example.watch.service.WatchRideSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class WatchBikewaysRepository(private val context: Context) {

    @Volatile
    private var cachedBikeways: List<WatchBikeway>? = null

    suspend fun loadSantiagoBikeways(): List<WatchBikeway> {
        cachedBikeways?.let { return it }
        return withContext(Dispatchers.IO) {
            cachedBikeways?.let { return@withContext it }
            val result = mutableListOf<WatchBikeway>()
            try {
                val raw = context.assets.open("santiago_ciclovias.json")
                    .bufferedReader()
                    .use { it.readText() }
                val root = JSONObject(raw)
                val ways = root.optJSONArray("ways") ?: return@withContext emptyList()
                for (i in 0 until ways.length()) {
                    val way = ways.optJSONObject(i) ?: continue
                    val ptsJson = way.optJSONArray("p") ?: continue
                    if (ptsJson.length() < 2) continue

                    val points = ArrayList<LatLngPoint>(ptsJson.length())
                    var minLat = Double.MAX_VALUE
                    var maxLat = -Double.MAX_VALUE
                    var minLng = Double.MAX_VALUE
                    var maxLng = -Double.MAX_VALUE

                    for (j in 0 until ptsJson.length()) {
                        val pair = ptsJson.optJSONArray(j) ?: continue
                        val lat = pair.optDouble(0, Double.NaN)
                        val lng = pair.optDouble(1, Double.NaN)
                        if (lat.isNaN() || lng.isNaN()) continue
                        points.add(LatLngPoint(lat, lng))
                        if (lat < minLat) minLat = lat
                        if (lat > maxLat) maxLat = lat
                        if (lng < minLng) minLng = lng
                        if (lng > maxLng) maxLng = lng
                    }
                    if (points.size < 2) continue

                    val kind = when (way.optString("k")) {
                        "D" -> BikewayKind.DEDICATED
                        "P" -> BikewayKind.PARK
                        else -> BikewayKind.SHARED
                    }
                    val name = way.optString("n").ifBlank { "Ciclovía Santiago" }
                    result.add(
                        WatchBikeway(
                            name = name,
                            kind = kind,
                            points = points,
                            minLat = minLat,
                            maxLat = maxLat,
                            minLng = minLng,
                            maxLng = maxLng
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed loading offline bikeways: ${e.message}")
            }
            cachedBikeways = result
            result
        }
    }

    fun findNearestBikewayName(bikeways: List<WatchBikeway>, lat: Double, lng: Double): String? {
        if (bikeways.isEmpty()) return null
        var bestName: String? = null
        var bestDist = 450.0 // within 450m
        for (bw in bikeways) {
            if (lat < bw.minLat - 0.005 || lat > bw.maxLat + 0.005 ||
                lng < bw.minLng - 0.005 || lng > bw.maxLng + 0.005
            ) continue
            val sample = bw.points[bw.points.size / 2]
            val d = WatchRideSession.haversineMeters(lat, lng, sample.lat, sample.lng)
            if (d < bestDist) {
                bestDist = d
                bestName = bw.name
            }
        }
        return bestName
    }

    companion object {
        private const val TAG = "WatchBikewaysRepo"
    }
}

package com.example.watch.data

import android.content.Context
import android.util.Log
import com.example.watch.model.WatchAlertType
import com.example.watch.model.WatchCheckpointCategory
import com.example.watch.model.WearProtocol
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

class WatchWearClient(private val context: Context) {

    private val capabilityClient = Wearable.getCapabilityClient(context)
    private val messageClient = Wearable.getMessageClient(context)
    private val nodeClient = Wearable.getNodeClient(context)

    suspend fun findConnectedPhoneNodeId(): String? {
        return try {
            val capInfo = capabilityClient
                .getCapability(WearProtocol.PHONE_CAPABILITY, CapabilityClient.FILTER_REACHABLE)
                .await()
            val bestCapNode = capInfo.nodes.firstOrNull { it.isNearby } ?: capInfo.nodes.firstOrNull()
            if (bestCapNode != null) return bestCapNode.id

            val connected = nodeClient.connectedNodes.await()
            connected.firstOrNull { it.isNearby }?.id ?: connected.firstOrNull()?.id
        } catch (e: Exception) {
            Log.w(TAG, "Unable to query phone nodes: ${e.message}")
            null
        }
    }

    suspend fun sendCommand(path: String, payload: JSONObject? = null): Boolean {
        val nodeId = findConnectedPhoneNodeId() ?: return false
        return try {
            val bytes = payload?.toString()?.toByteArray(Charsets.UTF_8) ?: ByteArray(0)
            messageClient.sendMessage(nodeId, path, bytes).await()
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed sending $path: ${e.message}")
            false
        }
    }

    suspend fun requestRideState(): Boolean = sendCommand(WearProtocol.PATH_CMD_REQUEST_STATE)
    suspend fun sendStartRide(): Boolean = sendCommand(WearProtocol.PATH_CMD_START_RIDE)
    suspend fun sendPauseResume(): Boolean = sendCommand(WearProtocol.PATH_CMD_PAUSE_RESUME)
    suspend fun sendStopRide(): Boolean = sendCommand(WearProtocol.PATH_CMD_STOP_RIDE)

    suspend fun sendMarkCheckpoint(category: WatchCheckpointCategory): Boolean {
        val json = JSONObject().apply {
            put("category", category.name)
            put("name", "Checkpoint ${category.labelEs}")
        }
        return sendCommand(WearProtocol.PATH_CMD_MARK_CHECKPOINT, json)
    }

    suspend fun sendReportAlert(type: WatchAlertType, severity: String = "MEDIUM"): Boolean {
        val json = JSONObject().apply {
            put("type", type.name)
            put("severity", severity)
            put("title", type.labelEs)
        }
        return sendCommand(WearProtocol.PATH_CMD_REPORT_ALERT, json)
    }

    suspend fun sendHealthSync(bpm: Int, caloriesKcal: Double): Boolean {
        val json = JSONObject().apply {
            put("heartRateBpm", bpm)
            put("caloriesKcal", caloriesKcal)
        }
        return sendCommand(WearProtocol.PATH_CMD_SYNC_HEALTH, json)
    }

    companion object {
        private const val TAG = "WatchWearClient"
    }
}

package com.example.watch.data

import com.example.watch.model.WearProtocol
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

class WearDataListenerService : WearableListenerService() {

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        val repo = WatchRideRepository.getInstance(applicationContext)
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED && event.dataItem.uri.path == WearProtocol.PATH_RIDE_STATE) {
                val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                val payload = dataMap.getString(WearProtocol.KEY_PAYLOAD) ?: continue
                repo.onPhoneRideStateJson(payload)
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        val repo = WatchRideRepository.getInstance(applicationContext)
        when (messageEvent.path) {
            WearProtocol.PATH_ACK_ACTION -> {
                val json = String(messageEvent.data, Charsets.UTF_8)
                repo.onPhoneAckJson(json)
            }
        }
    }

    override fun onCapabilityChanged(capabilityInfo: CapabilityInfo) {
        if (capabilityInfo.name == WearProtocol.PHONE_CAPABILITY) {
            WatchRideRepository.getInstance(applicationContext)
                .onPhoneCapabilityChanged(capabilityInfo.nodes.isNotEmpty())
        }
    }
}

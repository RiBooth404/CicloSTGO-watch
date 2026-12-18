package com.example.watch

import android.location.Location
import com.example.watch.service.WatchRideSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WatchRideSessionTest {

    @Test
    fun haversine_calculatesApproximateSantiagoDistance() {
        // Plaza Baquedano to Parque Forestal (~650m)
        val dist = WatchRideSession.haversineMeters(-33.4372, -70.6344, -33.4355, -70.6410)
        assertTrue("Expected ~640m, got $dist", dist in 550.0..750.0)
    }

    @Test
    fun start_pause_and_stop_resetsSessionCleanly() {
        WatchRideSession.start()
        assertTrue(WatchRideSession.state.value.recording)
        assertFalse(WatchRideSession.state.value.paused)

        WatchRideSession.togglePause()
        assertTrue(WatchRideSession.state.value.paused)

        WatchRideSession.togglePause()
        assertFalse(WatchRideSession.state.value.paused)

        WatchRideSession.incrementCheckpoints()
        assertEquals(1, WatchRideSession.state.value.checkpointsMarked)

        val loc = Location("gps").apply {
            latitude = -33.4372
            longitude = -70.6344
            accuracy = 8f
            altitude = 570.0
        }
        WatchRideSession.onLocation(loc)

        val snap = WatchRideSession.stopAndSnapshot()
        assertEquals(1, snap.checkpointsMarked)
        assertFalse(WatchRideSession.state.value.recording)
    }
}

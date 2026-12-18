package com.example.watch

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.wear.ambient.AmbientLifecycleObserver
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.example.watch.data.WatchRideRepository
import com.example.watch.ui.screens.CockpitScreen
import com.example.watch.ui.screens.QuickAlertsScreen
import com.example.watch.ui.screens.QuickCheckpointsScreen
import com.example.watch.ui.theme.CicloWatchTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val isAmbientState = mutableStateOf(false)
    private lateinit var repository: WatchRideRepository

    private val ambientCallback = object : AmbientLifecycleObserver.AmbientLifecycleCallback {
        override fun onEnterAmbient(ambientDetails: AmbientLifecycleObserver.AmbientDetails) {
            isAmbientState.value = true
        }

        override fun onExitAmbient() {
            isAmbientState.value = false
        }

        override fun onUpdateAmbient() = Unit
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        repository.refreshConnectionAndState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = WatchRideRepository.getInstance(applicationContext)
        lifecycle.addObserver(AmbientLifecycleObserver(this, ambientCallback))

        requestNeededPermissions()
        repository.refreshConnectionAndState()
        handleTileAction(intent)

        setContent {
            CicloWatchTheme {
                val navController = rememberSwipeDismissableNavController()
                val state by repository.uiState.collectAsState()
                val isAmbient by isAmbientState

                LaunchedEffect(state.statusBanner) {
                    if (!state.statusBanner.isNullOrBlank()) {
                        delay(2500L)
                        repository.clearBanner()
                    }
                }

                LaunchedEffect(intent?.getStringExtra(EXTRA_TILE_ACTION)) {
                    if (intent?.getStringExtra(EXTRA_TILE_ACTION) == ACTION_OPEN_ALERTS) {
                        navController.navigate(ROUTE_ALERTS)
                    }
                }

                SwipeDismissableNavHost(
                    navController = navController,
                    startDestination = ROUTE_COCKPIT
                ) {
                    composable(ROUTE_COCKPIT) {
                        CockpitScreen(
                            state = state,
                            isAmbient = isAmbient,
                            onStartRide = { repository.startRide() },
                            onTogglePause = { repository.togglePause() },
                            onStopRide = { repository.stopRide() },
                            onOpenAlerts = { navController.navigate(ROUTE_ALERTS) },
                            onOpenCheckpoints = { navController.navigate(ROUTE_CHECKPOINTS) }
                        )
                    }
                    composable(ROUTE_ALERTS) {
                        QuickAlertsScreen(
                            onReportAlert = { alertType ->
                                repository.reportAlert(alertType)
                                navController.popBackStack()
                            }
                        )
                    }
                    composable(ROUTE_CHECKPOINTS) {
                        QuickCheckpointsScreen(
                            onMarkCheckpoint = { category ->
                                repository.markCheckpoint(category)
                                navController.popBackStack()
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleTileAction(intent)
    }

    override fun onResume() {
        super.onResume()
        repository.refreshConnectionAndState()
    }

    private fun handleTileAction(intent: Intent?) {
        when (intent?.getStringExtra(EXTRA_TILE_ACTION)) {
            ACTION_START_RIDE -> {
                if (!repository.uiState.value.recording) {
                    repository.startRide()
                }
            }
        }
    }

    private fun requestNeededPermissions() {
        val perms = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.BODY_SENSORS)
            add(Manifest.permission.ACTIVITY_RECOGNITION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(perms)
    }

    companion object {
        const val ROUTE_COCKPIT = "cockpit"
        const val ROUTE_ALERTS = "alerts"
        const val ROUTE_CHECKPOINTS = "checkpoints"

        const val EXTRA_TILE_ACTION = "extra_tile_action"
        const val ACTION_START_RIDE = "start_ride"
        const val ACTION_OPEN_ALERTS = "open_alerts"
        const val ACTION_OPEN_COCKPIT = "open_cockpit"
    }
}

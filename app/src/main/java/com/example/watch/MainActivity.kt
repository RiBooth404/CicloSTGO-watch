package com.example.watch

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.ambient.AmbientLifecycleObserver
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.material.HorizontalPageIndicator
import androidx.wear.compose.material.PageIndicatorState
import com.example.watch.data.WatchRideRepository
import com.example.watch.ui.screens.AccountAndHistoryScreen
import com.example.watch.ui.screens.BikeMapScreen
import com.example.watch.ui.screens.CockpitScreen
import com.example.watch.ui.screens.QuickAlertsScreen
import com.example.watch.ui.screens.QuickCheckpointsScreen
import com.example.watch.ui.theme.CicloWatchTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
                val state by repository.uiState.collectAsState()
                val bikeways by repository.bikeways.collectAsState()
                val nearestBikeway by repository.nearestBikeway.collectAsState()
                val isAmbient by isAmbientState
                val pagerState = rememberPagerState(pageCount = { 5 })
                val scope = rememberCoroutineScope()

                val pageIndicatorState = remember(pagerState.currentPage, pagerState.currentPageOffsetFraction) {
                    object : PageIndicatorState {
                        override val pageOffset: Float get() = pagerState.currentPageOffsetFraction
                        override val selectedPage: Int get() = pagerState.currentPage
                        override val pageCount: Int get() = 5
                    }
                }

                LaunchedEffect(state.statusBanner) {
                    if (!state.statusBanner.isNullOrBlank()) {
                        delay(2500L)
                        repository.clearBanner()
                    }
                }

                LaunchedEffect(intent?.getStringExtra(EXTRA_TILE_ACTION)) {
                    if (intent?.getStringExtra(EXTRA_TILE_ACTION) == ACTION_OPEN_ALERTS) {
                        pagerState.scrollToPage(PAGE_ALERTS)
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        when (page) {
                            PAGE_COCKPIT -> CockpitScreen(
                                state = state,
                                isAmbient = isAmbient,
                                onStartRide = { repository.startRide() },
                                onTogglePause = { repository.togglePause() },
                                onStopRide = { repository.stopRide() },
                                onCycleMode = { repository.cycleRideMode() },
                                onOpenMap = { scope.launch { pagerState.animateScrollToPage(PAGE_MAP) } },
                                onOpenAlerts = { scope.launch { pagerState.animateScrollToPage(PAGE_ALERTS) } },
                                onOpenCheckpoints = { scope.launch { pagerState.animateScrollToPage(PAGE_CHECKPOINTS) } }
                            )
                            PAGE_MAP -> BikeMapScreen(
                                state = state,
                                bikeways = bikeways,
                                nearestBikeway = nearestBikeway,
                                onRefreshGps = { repository.refreshPassiveLocation() }
                            )
                            PAGE_ALERTS -> QuickAlertsScreen(
                                onReportAlert = { alertType ->
                                    repository.reportAlert(alertType)
                                    scope.launch { pagerState.animateScrollToPage(PAGE_COCKPIT) }
                                }
                            )
                            PAGE_CHECKPOINTS -> QuickCheckpointsScreen(
                                onMarkCheckpoint = { category ->
                                    repository.markCheckpoint(category)
                                    scope.launch { pagerState.animateScrollToPage(PAGE_COCKPIT) }
                                }
                            )
                            PAGE_ACCOUNT -> AccountAndHistoryScreen(
                                state = state,
                                onSyncPhone = { repository.refreshConnectionAndState() }
                            )
                        }
                    }

                    if (!isAmbient) {
                        HorizontalPageIndicator(
                            pageIndicatorState = pageIndicatorState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 4.dp)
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
        const val PAGE_COCKPIT = 0
        const val PAGE_MAP = 1
        const val PAGE_ALERTS = 2
        const val PAGE_CHECKPOINTS = 3
        const val PAGE_ACCOUNT = 4

        const val EXTRA_TILE_ACTION = "extra_tile_action"
        const val ACTION_START_RIDE = "start_ride"
        const val ACTION_OPEN_ALERTS = "open_alerts"
        const val ACTION_OPEN_COCKPIT = "open_cockpit"
    }
}

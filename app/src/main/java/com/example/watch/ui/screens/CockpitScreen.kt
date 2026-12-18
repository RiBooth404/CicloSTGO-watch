package com.example.watch.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import com.example.watch.model.WatchRideSource
import com.example.watch.model.WatchRideState
import com.example.watch.ui.theme.AlertAmber
import com.example.watch.ui.theme.AlertRed
import com.example.watch.ui.theme.AndeanCoral
import com.example.watch.ui.theme.CicloviaMint
import com.example.watch.ui.theme.CordilleraSky
import com.example.watch.ui.theme.MatteCard
import com.example.watch.ui.theme.MistPrimary
import com.example.watch.ui.theme.MistSecondary
import com.example.watch.ui.theme.OnCicloviaMint
import java.util.Locale

@Composable
fun CockpitScreen(
    state: WatchRideState,
    isAmbient: Boolean,
    onStartRide: () -> Unit,
    onTogglePause: () -> Unit,
    onStopRide: () -> Unit,
    onCycleMode: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenCheckpoints: () -> Unit
) {
    if (isAmbient) {
        AmbientCockpitView(state = state)
        return
    }

    val listState = rememberScalingLazyListState()
    Scaffold(
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
    ) {
        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!state.recording) {
                item {
                    IdleHeader(state = state)
                }
                item {
                    IdleNumbersCard(state = state)
                }
                item {
                    Button(
                        onClick = onStartRide,
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .height(46.dp),
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = CicloviaMint,
                            contentColor = OnCicloviaMint
                        )
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Rounded.DirectionsBike, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Iniciar Rodada",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
                item {
                    Chip(
                        onClick = onCycleMode,
                        modifier = Modifier.fillMaxWidth(0.88f),
                        label = {
                            Text(
                                text = "Modo: ${state.preferredMode.labelEs}",
                                fontSize = 11.sp,
                                color = MistPrimary
                            )
                        },
                        icon = {
                            Icon(
                                Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                tint = CordilleraSky,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = ChipDefaults.chipColors(backgroundColor = MatteCard)
                    )
                }
                item {
                    Chip(
                        onClick = onOpenMap,
                        modifier = Modifier.fillMaxWidth(0.88f),
                        label = { Text("Ver Mapa Ciclovías", fontSize = 11.sp, color = CicloviaMint) },
                        icon = {
                            Icon(
                                Icons.Rounded.Map,
                                contentDescription = null,
                                tint = CicloviaMint,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = ChipDefaults.chipColors(backgroundColor = MatteCard)
                    )
                }
                item {
                    QuickNavRow(
                        onOpenAlerts = onOpenAlerts,
                        onOpenCheckpoints = onOpenCheckpoints
                    )
                }
            } else {
                item {
                    LiveTelemetryHeader(state = state)
                }
                item {
                    MetricsGrid(state = state)
                }
                if (state.nextInstruction.isNotBlank()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.88f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MatteCard)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = state.nextInstruction,
                                color = CordilleraSky,
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                item {
                    RideControlsRow(
                        paused = state.paused,
                        onTogglePause = onTogglePause,
                        onStopRide = onStopRide
                    )
                }
                item {
                    Chip(
                        onClick = onOpenMap,
                        modifier = Modifier.fillMaxWidth(0.88f),
                        label = { Text("Ver Mapa en vivo", fontSize = 11.sp, color = CicloviaMint) },
                        icon = {
                            Icon(
                                Icons.Rounded.Map,
                                contentDescription = null,
                                tint = CicloviaMint,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = ChipDefaults.chipColors(backgroundColor = MatteCard)
                    )
                }
                item {
                    QuickNavRow(
                        onOpenAlerts = onOpenAlerts,
                        onOpenCheckpoints = onOpenCheckpoints
                    )
                }
            }

            if (!state.statusBanner.isNullOrBlank()) {
                item {
                    Text(
                        text = state.statusBanner,
                        color = AlertAmber,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AmbientCockpitView(state: WatchRideState) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        if (!state.recording) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("CicloSTGO", color = Color.LightGray, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = String.format(Locale.US, "%.1f km totales", state.totalDistanceKm),
                    color = Color.Gray,
                    fontSize = 12.sp
                )
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = String.format(Locale.US, "%.1f km/h", state.currentSpeedKmh),
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${String.format(Locale.US, "%.2f", state.distanceMeters / 1000.0)} km · ${formatClock(state.elapsedSeconds)}",
                    color = Color.LightGray,
                    fontSize = 14.sp
                )
                if (state.heartRateBpm > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "♥ ${state.heartRateBpm} bpm",
                        color = Color.LightGray,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun IdleHeader(state: WatchRideState) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
    ) {
        Text(
            text = "CicloSTGO",
            style = MaterialTheme.typography.title3,
            color = CicloviaMint,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(2.dp))
        val acctText = when {
            state.isSignedIn && state.userName.isNotBlank() -> "● ${state.userName}"
            state.phoneConnected -> "● Teléfono conectado"
            else -> "○ Reloj autónomo"
        }
        Text(
            text = acctText,
            color = if (state.isSignedIn || state.phoneConnected) CordilleraSky else MistSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun IdleNumbersCard(state: WatchRideState) {
    Column(
        modifier = Modifier
            .fillMaxWidth(0.9f)
            .clip(RoundedCornerShape(16.dp))
            .background(MatteCard)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricCell(
                label = "TOTAL",
                value = String.format(Locale.US, "%.1f km", state.totalDistanceKm),
                accent = CicloviaMint
            )
            MetricCell(
                label = "RODADAS",
                value = "${state.totalRides}",
                accent = AndeanCoral
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricCell(
                label = "ALTURA",
                value = "${state.currentAltitudeM.toInt()} m",
                accent = CordilleraSky
            )
            MetricCell(
                label = "GPS",
                value = if (state.hasGpsFix) "Listo" else "Buscando",
                accent = if (state.hasGpsFix) CicloviaMint else AlertAmber
            )
        }
    }
}

@Composable
private fun LiveTelemetryHeader(state: WatchRideState) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(top = 4.dp)
    ) {
        val badge = when {
            state.paused -> "EN PAUSA"
            state.source == WatchRideSource.PHONE_SYNC -> "SYNC TELÉFONO"
            else -> "GPS RELOJ"
        }
        Text(
            text = badge,
            color = if (state.paused) AlertAmber else CicloviaMint,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = String.format(Locale.US, "%.1f", state.currentSpeedKmh),
                color = MistPrimary,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "km/h",
                color = MistSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Text(
            text = formatClock(state.elapsedSeconds),
            color = CordilleraSky,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun MetricsGrid(state: WatchRideState) {
    Column(
        modifier = Modifier
            .fillMaxWidth(0.9f)
            .clip(RoundedCornerShape(16.dp))
            .background(MatteCard)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricCell(
                label = "DIST",
                value = String.format(Locale.US, "%.2f km", state.distanceMeters / 1000.0),
                accent = CicloviaMint
            )
            MetricCell(
                label = "ALTURA",
                value = "${state.currentAltitudeM.toInt()} m",
                accent = CordilleraSky
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricCell(
                label = "PULSO",
                value = if (state.heartRateBpm > 0) "${state.heartRateBpm} bpm" else "-- bpm",
                accent = AlertRed
            )
            MetricCell(
                label = "KCAL",
                value = if (state.caloriesKcal > 0.0) "${state.caloriesKcal.toInt()} kcal" else "--",
                accent = AndeanCoral
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricCell(
                label = "PROM",
                value = String.format(Locale.US, "%.1f km/h", state.avgSpeedKmh),
                accent = MistPrimary
            )
            MetricCell(
                label = "MAX",
                value = String.format(Locale.US, "%.1f km/h", state.maxSpeedKmh),
                accent = AlertAmber
            )
        }
    }
}

@Composable
private fun MetricCell(label: String, value: String, accent: Color) {
    Column {
        Text(text = label, color = MistSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(text = value, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RideControlsRow(
    paused: Boolean,
    onTogglePause: () -> Unit,
    onStopRide: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onTogglePause,
            modifier = Modifier.size(46.dp),
            colors = ButtonDefaults.buttonColors(
                backgroundColor = if (paused) CicloviaMint else AlertAmber,
                contentColor = Color.Black
            )
        ) {
            Icon(
                imageVector = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                contentDescription = if (paused) "Reanudar" else "Pausar"
            )
        }
        Button(
            onClick = onStopRide,
            modifier = Modifier.size(46.dp),
            colors = ButtonDefaults.buttonColors(
                backgroundColor = AlertRed,
                contentColor = Color.White
            )
        ) {
            Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = "Finalizar"
            )
        }
    }
}

@Composable
private fun QuickNavRow(
    onOpenAlerts: () -> Unit,
    onOpenCheckpoints: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(0.9f),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Chip(
            onClick = onOpenAlerts,
            modifier = Modifier.weight(1f),
            label = { Text("Alerta", fontSize = 11.sp, maxLines = 1) },
            icon = {
                Icon(
                    Icons.Rounded.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            colors = ChipDefaults.chipColors(
                backgroundColor = MatteCard,
                contentColor = AndeanCoral
            )
        )
        Chip(
            onClick = onOpenCheckpoints,
            modifier = Modifier.weight(1f),
            label = { Text("Punto", fontSize = 11.sp, maxLines = 1) },
            icon = {
                Icon(
                    Icons.Rounded.Flag,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            colors = ChipDefaults.chipColors(
                backgroundColor = MatteCard,
                contentColor = CordilleraSky
            )
        )
    }
}

fun formatClock(seconds: Long): String {
    val s = seconds.coerceAtLeast(0L)
    val hrs = s / 3600L
    val mins = (s % 3600L) / 60L
    val secs = s % 60L
    return if (hrs > 0L) String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    else String.format(Locale.US, "%02d:%02d", mins, secs)
}

package com.example.watch.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Sync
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
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.example.watch.model.WatchRideState
import com.example.watch.ui.theme.AlertAmber
import com.example.watch.ui.theme.AndeanCoral
import com.example.watch.ui.theme.CicloviaMint
import com.example.watch.ui.theme.CordilleraSky
import com.example.watch.ui.theme.MatteCard
import com.example.watch.ui.theme.MistPrimary
import com.example.watch.ui.theme.MistSecondary
import com.example.watch.ui.theme.OnCicloviaMint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AccountAndHistoryScreen(
    state: WatchRideState,
    onSyncPhone: () -> Unit
) {
    val listState = rememberScalingLazyListState()
    val dateFmt = SimpleDateFormat("dd MMM · HH:mm", Locale.forLanguageTag("es-CL"))

    Scaffold(
        timeText = { TimeText() },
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
            item {
                Text(
                    text = "Cuenta y Resumen",
                    color = CordilleraSky,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            // Account connection card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MatteCard)
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        tint = if (state.isSignedIn) CicloviaMint else AlertAmber,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    if (state.isSignedIn && state.userName.isNotBlank()) {
                        Text(
                            text = state.userName,
                            color = MistPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.userEmail.isNotBlank()) {
                            Text(
                                text = state.userEmail,
                                color = MistSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (state.friendCode.isNotBlank()) {
                            Text(
                                text = "Código: ${state.friendCode}",
                                color = CordilleraSky,
                                fontSize = 10.sp
                            )
                        }
                    } else {
                        Text(
                            text = "Sin cuenta vinculada",
                            color = AlertAmber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Inicia sesión en CicloSTGO en tu teléfono y pulsa Sincronizar.",
                            color = MistSecondary,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            item {
                Chip(
                    onClick = onSyncPhone,
                    modifier = Modifier.fillMaxWidth(0.88f),
                    label = { Text("Sincronizar con teléfono", fontSize = 11.sp) },
                    icon = {
                        Icon(
                            Icons.Rounded.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = ChipDefaults.chipColors(
                        backgroundColor = CicloviaMint,
                        contentColor = OnCicloviaMint
                    )
                )
            }

            // Stats summary
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MatteCard)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("TOTAL KM", color = MistSecondary, fontSize = 9.sp)
                        Text(
                            String.format(Locale.US, "%.1f km", state.totalDistanceKm),
                            color = CicloviaMint,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("RODADAS", color = MistSecondary, fontSize = 9.sp)
                        Text(
                            "${state.totalRides}",
                            color = AndeanCoral,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Historial en reloj",
                    color = MistSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (state.recentRides.isEmpty()) {
                item {
                    Text(
                        text = "Aún no hay rodadas guardadas en el reloj.",
                        color = MistSecondary,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }
            } else {
                items(state.recentRides) { ride ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MatteCard)
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = dateFmt.format(Date(ride.timestampMs)),
                            color = MistSecondary,
                            fontSize = 9.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.2f km", ride.distanceKm),
                                color = CicloviaMint,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${formatClock(ride.durationSeconds)} · ${String.format(Locale.US, "%.1f km/h", ride.avgSpeedKmh)}",
                                color = MistPrimary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

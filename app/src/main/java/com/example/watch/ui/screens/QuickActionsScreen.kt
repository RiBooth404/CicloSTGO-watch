package com.example.watch.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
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
import com.example.watch.model.WatchAlertType
import com.example.watch.model.WatchCheckpointCategory
import com.example.watch.ui.theme.AlertAmber
import com.example.watch.ui.theme.AlertRed
import com.example.watch.ui.theme.AndeanCoral
import com.example.watch.ui.theme.CicloviaMint
import com.example.watch.ui.theme.CordilleraSky
import com.example.watch.ui.theme.MatteCard
import com.example.watch.ui.theme.MistPrimary

@Composable
fun QuickAlertsScreen(
    onReportAlert: (WatchAlertType) -> Unit
) {
    val listState = rememberScalingLazyListState()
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
                    text = "Reportar Alerta",
                    color = AndeanCoral,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                )
            }
            items(WatchAlertType.entries) { type ->
                Chip(
                    onClick = { onReportAlert(type) },
                    modifier = Modifier.fillMaxWidth(0.9f),
                    label = { Text(type.labelEs, fontSize = 12.sp, color = MistPrimary) },
                    icon = {
                        Icon(
                            imageVector = alertIcon(type),
                            contentDescription = null,
                            tint = alertColor(type),
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = ChipDefaults.chipColors(backgroundColor = MatteCard)
                )
            }
        }
    }
}

@Composable
fun QuickCheckpointsScreen(
    onMarkCheckpoint: (WatchCheckpointCategory) -> Unit
) {
    val listState = rememberScalingLazyListState()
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
                    text = "Marcar Checkpoint",
                    color = CordilleraSky,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                )
            }
            items(WatchCheckpointCategory.entries) { cat ->
                Chip(
                    onClick = { onMarkCheckpoint(cat) },
                    modifier = Modifier.fillMaxWidth(0.9f),
                    label = { Text(cat.labelEs, fontSize = 12.sp, color = MistPrimary) },
                    icon = {
                        Icon(
                            imageVector = checkpointIcon(cat),
                            contentDescription = null,
                            tint = CordilleraSky,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = ChipDefaults.chipColors(backgroundColor = MatteCard)
                )
            }
        }
    }
}

private fun alertIcon(type: WatchAlertType): ImageVector = when (type) {
    WatchAlertType.OBSTRUCTION -> Icons.Rounded.ReportProblem
    WatchAlertType.POTHOLE -> Icons.Rounded.Warning
    WatchAlertType.TRAFFIC_HAZARD -> Icons.Rounded.Warning
    WatchAlertType.GLASS_DEBRIS -> Icons.Rounded.ReportProblem
    WatchAlertType.BIKE_REPAIR -> Icons.Rounded.Build
    WatchAlertType.LIGHTING -> Icons.Rounded.Lightbulb
}

private fun alertColor(type: WatchAlertType): Color = when (type) {
    WatchAlertType.OBSTRUCTION, WatchAlertType.TRAFFIC_HAZARD -> AlertRed
    WatchAlertType.BIKE_REPAIR -> CicloviaMint
    else -> AlertAmber
}

private fun checkpointIcon(cat: WatchCheckpointCategory): ImageVector = when (cat) {
    WatchCheckpointCategory.SCENIC -> Icons.Rounded.Landscape
    WatchCheckpointCategory.WATER -> Icons.Rounded.WaterDrop
    WatchCheckpointCategory.REPAIR -> Icons.Rounded.Build
    WatchCheckpointCategory.PARKING -> Icons.Rounded.DirectionsBike
    WatchCheckpointCategory.CUSTOM -> Icons.Rounded.Flag
}

package com.example.watch.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.Text
import com.example.watch.model.BikewayKind
import com.example.watch.model.WatchBikeway
import com.example.watch.model.WatchRideState
import com.example.watch.ui.theme.AlertAmber
import com.example.watch.ui.theme.AndeanCoral
import com.example.watch.ui.theme.CicloviaMint
import com.example.watch.ui.theme.CordilleraSky
import com.example.watch.ui.theme.MatteCard
import com.example.watch.ui.theme.MatteObsidian
import com.example.watch.ui.theme.MistPrimary
import com.example.watch.ui.theme.MistSecondary
import java.util.Locale
import kotlin.math.cos

@Composable
fun BikeMapScreen(
    state: WatchRideState,
    bikeways: List<WatchBikeway>,
    nearestBikeway: String?,
    onRefreshGps: () -> Unit
) {
    // Half-span in latitude degrees (~0.012 deg ≈ 1.3 km radius)
    var spanLat by remember { mutableDoubleStateOf(0.012) }

    val centerLat = state.currentLat
    val centerLng = state.currentLng
    val cosLat = cos(Math.toRadians(centerLat)).coerceAtLeast(0.4)
    val spanLng = spanLat / cosLat

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MatteObsidian)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val minLat = centerLat - spanLat
            val maxLat = centerLat + spanLat
            val minLng = centerLng - spanLng
            val maxLng = centerLng + spanLng

            fun toX(lng: Double): Float = (((lng - minLng) / (maxLng - minLng)) * w).toFloat()
            fun toY(lat: Double): Float = ((1.0 - (lat - minLat) / (maxLat - minLat)) * h).toFloat()

            // Subtle cartographic grid
            val gridColor = Color(0xFF1A242E)
            for (i in 1..3) {
                val gx = w * (i / 4f)
                val gy = h * (i / 4f)
                drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            }

            // Draw offline Santiago bikeways inside viewport
            for (bw in bikeways) {
                if (bw.maxLat < minLat || bw.minLat > maxLat ||
                    bw.maxLng < minLng || bw.minLng > maxLng
                ) continue

                val path = Path()
                bw.points.forEachIndexed { idx, pt ->
                    val x = toX(pt.lng)
                    val y = toY(pt.lat)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                val color = when (bw.kind) {
                    BikewayKind.DEDICATED -> CicloviaMint.copy(alpha = 0.85f)
                    BikewayKind.PARK -> CordilleraSky.copy(alpha = 0.8f)
                    BikewayKind.SHARED -> AlertAmber.copy(alpha = 0.7f)
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(
                        width = if (bw.kind == BikewayKind.DEDICATED) 3.2f else 2.2f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            // Draw recorded ride track
            if (state.trackPoints.size >= 2) {
                val trackPath = Path()
                state.trackPoints.forEachIndexed { idx, pt ->
                    val x = toX(pt.lng)
                    val y = toY(pt.lat)
                    if (idx == 0) trackPath.moveTo(x, y) else trackPath.lineTo(x, y)
                }
                drawPath(
                    path = trackPath,
                    color = AndeanCoral,
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Draw cyclist position marker at center
            val cx = toX(centerLng)
            val cy = toY(centerLat)
            drawCircle(
                color = (if (state.hasGpsFix) CordilleraSky else AlertAmber).copy(alpha = 0.25f),
                radius = 18f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White,
                radius = 8f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = if (state.hasGpsFix) CordilleraSky else AlertAmber,
                radius = 5.5f,
                center = Offset(cx, cy)
            )
        }

        // Top info pill (nearest bikeway + GPS status)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 18.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MatteCard.copy(alpha = 0.9f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                val label = nearestBikeway ?: if (state.hasGpsFix) "Santiago GPS" else "Plaza Baquedano (sin GPS)"
                Text(
                    text = label,
                    color = if (state.hasGpsFix) CicloviaMint else AlertAmber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (state.recording) {
                Text(
                    text = "${String.format(Locale.US, "%.1f", state.currentSpeedKmh)} km/h · ${String.format(Locale.US, "%.2f", state.distanceMeters / 1000.0)} km",
                    color = MistPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        // Bottom zoom & center controls
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { spanLat = (spanLat * 1.45).coerceAtMost(0.08) },
                modifier = Modifier.size(32.dp),
                colors = ButtonDefaults.buttonColors(backgroundColor = MatteCard, contentColor = MistPrimary)
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Alejar", modifier = Modifier.size(16.dp))
            }
            Button(
                onClick = onRefreshGps,
                modifier = Modifier.size(36.dp),
                colors = ButtonDefaults.buttonColors(backgroundColor = CordilleraSky, contentColor = Color.Black)
            ) {
                Icon(Icons.Rounded.MyLocation, contentDescription = "Centrar GPS", modifier = Modifier.size(18.dp))
            }
            Button(
                onClick = { spanLat = (spanLat / 1.45).coerceAtLeast(0.003) },
                modifier = Modifier.size(32.dp),
                colors = ButtonDefaults.buttonColors(backgroundColor = MatteCard, contentColor = MistPrimary)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Acercar", modifier = Modifier.size(16.dp))
            }
        }

        // Tiny legend on left
        Text(
            text = "${bikeways.size} vías",
            color = MistSecondary,
            fontSize = 8.sp,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 6.dp)
        )
    }
}

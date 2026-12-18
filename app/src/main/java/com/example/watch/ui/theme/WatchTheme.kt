package com.example.watch.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme

val MatteObsidian = Color(0xFF0C1116)
val MatteSurface = Color(0xFF141B22)
val MatteCard = Color(0xFF1B242D)
val CicloviaMint = Color(0xFF00E676)
val OnCicloviaMint = Color(0xFF031F11)
val AndeanCoral = Color(0xFFFF6B35)
val CordilleraSky = Color(0xFF00D4FF)
val AlertAmber = Color(0xFFFFD600)
val AlertRed = Color(0xFFFF4757)
val MistPrimary = Color(0xFFF8FAFC)
val MistSecondary = Color(0xFF94A3B8)

private val WatchColors = Colors(
    primary = CicloviaMint,
    primaryVariant = CordilleraSky,
    secondary = AndeanCoral,
    secondaryVariant = AlertAmber,
    background = Color.Black,
    surface = MatteCard,
    error = AlertRed,
    onPrimary = OnCicloviaMint,
    onSecondary = Color.Black,
    onBackground = MistPrimary,
    onSurface = MistPrimary,
    onSurfaceVariant = MistSecondary,
    onError = Color.White
)

@Composable
fun CicloWatchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = WatchColors,
        content = content
    )
}

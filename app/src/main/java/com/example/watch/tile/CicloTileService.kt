package com.example.watch.tile

import android.content.Context
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DeviceParametersBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material.ChipColors
import androidx.wear.protolayout.material.Colors
import androidx.wear.protolayout.material.CompactChip
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.Typography
import androidx.wear.protolayout.material.layouts.PrimaryLayout
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.example.watch.MainActivity
import com.example.watch.data.WatchStatsStore
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.guava.future
import java.util.Locale

class CicloTileService : TileService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        serviceScope.future {
            val stats = WatchStatsStore(applicationContext).getSnapshot()
            val deviceParams = requestParams.deviceConfiguration

            val kmFormatted = String.format(Locale.US, "%.1f km", stats.totalDistanceKm)
            val subtitle = if (stats.activeRecording) {
                "Rodada en curso"
            } else {
                "$kmFormatted · ${stats.totalRides} rodadas"
            }

            val rootLayout = buildTileLayout(
                context = applicationContext,
                deviceParams = deviceParams,
                subtitle = subtitle,
                activeRecording = stats.activeRecording
            )

            TileBuilders.Tile.Builder()
                .setResourcesVersion(RESOURCES_VERSION)
                .setFreshnessIntervalMillis(15 * 60 * 1000L)
                .setTileTimeline(
                    TimelineBuilders.Timeline.Builder()
                        .addTimelineEntry(
                            TimelineBuilders.TimelineEntry.Builder()
                                .setLayout(
                                    LayoutElementBuilders.Layout.Builder()
                                        .setRoot(rootLayout)
                                        .build()
                                )
                                .build()
                        )
                        .build()
                )
                .build()
        }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> = serviceScope.future {
        ResourceBuilders.Resources.Builder()
            .setVersion(RESOURCES_VERSION)
            .build()
    }

    private fun buildTileLayout(
        context: Context,
        deviceParams: DeviceParametersBuilders.DeviceParameters,
        subtitle: String,
        activeRecording: Boolean
    ): LayoutElementBuilders.LayoutElement {
        val startClickable = ModifiersBuilders.Clickable.Builder()
            .setId("start_ride")
            .setOnClick(
                ActionBuilders.LaunchAction.Builder()
                    .setAndroidActivity(
                        ActionBuilders.AndroidActivity.Builder()
                            .setPackageName(context.packageName)
                            .setClassName(MainActivity::class.java.name)
                            .addKeyToExtraMapping(
                                MainActivity.EXTRA_TILE_ACTION,
                                ActionBuilders.AndroidStringExtra.Builder()
                                    .setValue(if (activeRecording) MainActivity.ACTION_OPEN_COCKPIT else MainActivity.ACTION_START_RIDE)
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
            .build()

        val alertClickable = ModifiersBuilders.Clickable.Builder()
            .setId("quick_alert")
            .setOnClick(
                ActionBuilders.LaunchAction.Builder()
                    .setAndroidActivity(
                        ActionBuilders.AndroidActivity.Builder()
                            .setPackageName(context.packageName)
                            .setClassName(MainActivity::class.java.name)
                            .addKeyToExtraMapping(
                                MainActivity.EXTRA_TILE_ACTION,
                                ActionBuilders.AndroidStringExtra.Builder()
                                    .setValue(MainActivity.ACTION_OPEN_ALERTS)
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
            .build()

        val primaryLabel = if (activeRecording) "Ver Rodada" else "Iniciar Rodada"

        val startChip = CompactChip.Builder(context, primaryLabel, startClickable, deviceParams)
            .setChipColors(ChipColors(argb(0xFF00E676.toInt()), argb(0xFF031F11.toInt())))
            .build()

        val alertChip = CompactChip.Builder(context, "Alerta Ciclovía", alertClickable, deviceParams)
            .setChipColors(ChipColors(argb(0xFF3A1B10.toInt()), argb(0xFFFF6B35.toInt())))
            .build()

        val contentColumn = LayoutElementBuilders.Column.Builder()
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(
                Text.Builder(context, subtitle)
                    .setTypography(Typography.TYPOGRAPHY_BODY2)
                    .setColor(argb(0xFF94A3B8.toInt()))
                    .build()
            )
            .addContent(
                LayoutElementBuilders.Spacer.Builder()
                    .setHeight(androidx.wear.protolayout.DimensionBuilders.dp(8f))
                    .build()
            )
            .addContent(startChip)
            .addContent(
                LayoutElementBuilders.Spacer.Builder()
                    .setHeight(androidx.wear.protolayout.DimensionBuilders.dp(6f))
                    .build()
            )
            .addContent(alertChip)
            .build()

        return PrimaryLayout.Builder(deviceParams)
            .setPrimaryLabelTextContent(
                Text.Builder(context, "CicloSTGO")
                    .setTypography(Typography.TYPOGRAPHY_TITLE3)
                    .setColor(argb(0xFF00E676.toInt()))
                    .build()
            )
            .setContent(contentColumn)
            .build()
    }

    companion object {
        private const val RESOURCES_VERSION = "1"
    }
}

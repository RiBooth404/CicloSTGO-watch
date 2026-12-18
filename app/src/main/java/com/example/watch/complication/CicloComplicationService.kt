package com.example.watch.complication

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.example.watch.MainActivity
import com.example.watch.R
import com.example.watch.data.WatchStatsStore
import kotlinx.coroutines.runBlocking
import java.util.Locale

class CicloComplicationService : SuspendingComplicationDataSourceService() {

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        return buildComplication(type, totalKm = 18.4, goalKm = 50.0, rides = 4L, tapIntent = null)
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val stats = WatchStatsStore(applicationContext).getSnapshot()
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val tapIntent = PendingIntent.getActivity(
            applicationContext,
            101,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return buildComplication(
            type = request.complicationType,
            totalKm = stats.totalDistanceKm,
            goalKm = stats.weeklyGoalKm,
            rides = stats.totalRides,
            tapIntent = tapIntent
        )
    }

    private fun buildComplication(
        type: ComplicationType,
        totalKm: Double,
        goalKm: Double,
        rides: Long,
        tapIntent: PendingIntent?
    ): ComplicationData? {
        val shortKm = String.format(Locale.US, "%.1fkm", totalKm)
        val icon = MonochromaticImage.Builder(
            Icon.createWithResource(applicationContext, R.drawable.ic_bike)
        ).build()

        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(
                text = PlainComplicationText.Builder(shortKm).build(),
                contentDescription = PlainComplicationText.Builder("CicloSTGO $shortKm").build()
            )
                .setMonochromaticImage(icon)
                .setTapAction(tapIntent)
                .build()

            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(
                text = PlainComplicationText.Builder("$shortKm · $rides rodadas").build(),
                contentDescription = PlainComplicationText.Builder("CicloSTGO $shortKm en $rides rodadas").build()
            )
                .setMonochromaticImage(icon)
                .setTapAction(tapIntent)
                .build()

            ComplicationType.RANGED_VALUE -> {
                val maxGoal = goalKm.toFloat().coerceAtLeast(10f)
                val progress = totalKm.toFloat().coerceIn(0f, maxGoal)
                RangedValueComplicationData.Builder(
                    value = progress,
                    min = 0f,
                    max = maxGoal,
                    contentDescription = PlainComplicationText.Builder("Meta semanal CicloSTGO $shortKm").build()
                )
                    .setText(PlainComplicationText.Builder(shortKm).build())
                    .setMonochromaticImage(icon)
                    .setTapAction(tapIntent)
                    .build()
            }

            else -> null
        }
    }
}

package com.codemew.foldercounter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.codemew.foldercounter.appearance.ColorTheme
import com.codemew.foldercounter.data.DashboardStats
import com.codemew.foldercounter.data.DayRecord
import com.codemew.foldercounter.data.EventType
import com.codemew.foldercounter.data.FoldEvent
import com.codemew.foldercounter.data.RecentEvent
import com.codemew.foldercounter.data.StateDurations
import com.codemew.foldercounter.data.lastDays
import com.codemew.foldercounter.tracking.DetectionSource
import com.codemew.foldercounter.tracking.LiveFoldState
import com.codemew.foldercounter.ui.theme.FoldCounterTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Realistic sample data for previews and screenshots. */
internal object PreviewData {
    val zone: ZoneId = ZoneId.of("UTC")
    val today: LocalDate = LocalDate.of(2026, 12, 5)
    val now: Long = LocalDateTime.of(2026, 12, 5, 13, 42, 10).atZone(zone).toInstant().toEpochMilli()

    private const val MIN = 60_000L

    private val recent: List<RecentEvent> = buildList {
        // Newest first, alternating, with believable gaps.
        val gaps = listOf(4, 18, 2, 35, 6, 52, 1, 27, 9, 64, 3, 22, 7, 95, 5)
        var t = now - 4 * MIN - 12_000
        var type = EventType.UNFOLD
        for (gap in gaps) {
            add(RecentEvent(FoldEvent(t, type), previousStateMs = gap * MIN))
            type = if (type == EventType.UNFOLD) EventType.FOLD else EventType.UNFOLD
            t -= gap * MIN
        }
    }

    /** Two months of ordinary days and one with false readings. */
    private val days: List<DayRecord> = (0L..62L).map { back ->
        val unfolds = if (back == 0L) 38 else 22 + (back * 37 % 31).toInt()
        when (back) {
            3L -> DayRecord(today.minusDays(back), folds = 752, unfolds = 751, brief = 741)
            else -> DayRecord(today.minusDays(back), folds = unfolds - (back % 2).toInt(), unfolds = unfolds)
        }
    }

    val stats = DashboardStats(
        totalFolds = 1_284,
        totalUnfolds = 1_285,
        todayFolds = 37,
        todayUnfolds = 38,
        yesterdayUnfolds = 31,
        today = StateDurations(foldedMs = 580 * MIN, unfoldedMs = 242 * MIN),
        allTime = StateDurations(foldedMs = 31L * 24 * 60 * MIN, unfoldedMs = 9L * 24 * 60 * MIN),
        hourlyUnfoldsToday = listOf(0, 0, 0, 0, 0, 0, 1, 4, 6, 3, 2, 3, 7, 5, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
        lastSevenDays = lastDays(days, today, 7),
        avgUnfoldsPerDay = 41.5,
        longestUnfoldedMs = 161 * MIN,
        avgUnfoldedSessionMs = 6 * MIN,
        mostActiveHour = 21,
        recent = recent,
        lastEvent = recent.first().event,
        days = days,
    )

    val live = LiveFoldState(running = true, source = DetectionSource.HINGE_SENSOR, angle = 168f, folded = false)

    val settings = SettingsState()
}

/** Stands in for the blurred home screen that shows through the translucent window. */
@Composable
internal fun PreviewWallpaper(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF3B2A7A), Color(0xFF1C4C7C), Color(0xFF0F6A6E), Color(0xFF7A3B5C)),
                ),
            ),
    ) { content() }
}

@Composable
private fun PreviewDashboard(settings: SettingsState = PreviewData.settings) {
    FoldCounterTheme(theme = settings.appTheme, transparency = settings.appTransparency) {
        PreviewWallpaper {
            DashboardScreen(
                stats = PreviewData.stats,
                live = PreviewData.live,
                settings = settings,
                device = DeviceStatus(batteryRestricted = true),
                blurEnabled = true,
                now = PreviewData.now,
                actions = DashboardActions(),
                zone = PreviewData.zone,
            )
        }
    }
}

@Preview(name = "Cover screen", widthDp = 411, heightDp = 3200)
@Composable
private fun CoverScreenPreview() = PreviewDashboard()

@Preview(name = "Inner screen", widthDp = 840, heightDp = 2000)
@Composable
private fun InnerScreenPreview() = PreviewDashboard()

@Preview(name = "Sunset, clear glass", widthDp = 411, heightDp = 3200)
@Composable
private fun SunsetPreview() = PreviewDashboard(
    PreviewData.settings.copy(appTheme = ColorTheme.SUNSET, appTransparency = 0.85f, widgetTheme = ColorTheme.OCEAN),
)

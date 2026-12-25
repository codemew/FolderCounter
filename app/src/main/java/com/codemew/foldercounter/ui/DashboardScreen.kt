package com.codemew.foldercounter.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codemew.foldercounter.R
import com.codemew.foldercounter.appearance.ColorTheme
import com.codemew.foldercounter.data.DashboardStats
import com.codemew.foldercounter.data.EventType
import com.codemew.foldercounter.data.FoldEvent
import com.codemew.foldercounter.tracking.DetectionSource
import com.codemew.foldercounter.tracking.LiveFoldState
import com.codemew.foldercounter.tracking.Posture
import com.codemew.foldercounter.ui.components.Chevron
import com.codemew.foldercounter.ui.components.GlassBackdrop
import com.codemew.foldercounter.ui.components.GlassCard
import com.codemew.foldercounter.ui.components.GlassSwitch
import com.codemew.foldercounter.ui.components.HingeVisual
import com.codemew.foldercounter.ui.components.HourlyBars
import com.codemew.foldercounter.ui.components.IconBadge
import com.codemew.foldercounter.ui.components.LegendItem
import com.codemew.foldercounter.ui.components.ProgressRing
import com.codemew.foldercounter.ui.components.SectionLabel
import com.codemew.foldercounter.ui.components.SettingRow
import com.codemew.foldercounter.ui.components.SplitBar
import com.codemew.foldercounter.ui.components.StatusPill
import com.codemew.foldercounter.ui.components.WeekBars
import com.codemew.foldercounter.ui.components.glassChip
import com.codemew.foldercounter.ui.theme.FoldColors
import com.codemew.foldercounter.ui.theme.FoldType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.ceil

/** Device and permission facts the dashboard reacts to. */
data class DeviceStatus(
    val hasHingeSensor: Boolean = true,
    val batteryRestricted: Boolean = false,
    val notificationsBlocked: Boolean = false,
)

class DashboardActions(
    val onTrackingChange: (Boolean) -> Unit = {},
    val onNotificationsChange: (Boolean) -> Unit = {},
    val onAppThemeChange: (ColorTheme) -> Unit = {},
    /** null: follow the app's theme. */
    val onWidgetThemeChange: (ColorTheme?) -> Unit = {},
    val onAppTransparencyChange: (Float) -> Unit = {},
    val onFrostChange: (Float) -> Unit = {},
    val onWidgetTransparencyChange: (Float) -> Unit = {},
    /** Any appearance slider was let go: time to save. */
    val onSliderReleased: () -> Unit = {},
    val onFixBattery: () -> Unit = {},
    val onAllowNotifications: () -> Unit = {},
    val onDeleteDay: (LocalDate) -> Unit = {},
    val onReset: () -> Unit = {},
)

private val Gap = 14.dp

@Composable
fun DashboardScreen(
    stats: DashboardStats,
    live: LiveFoldState,
    settings: SettingsState,
    device: DeviceStatus,
    blurEnabled: Boolean,
    now: Long,
    actions: DashboardActions,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        GlassBackdrop(blurEnabled)
        // Inner screen of a Fold (~750–880dp wide) gets two columns; the cover screen gets one.
        val twoColumns = maxWidth >= 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = if (twoColumns) 24.dp else 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(Gap),
        ) {
            Header(live = live, now = now, zone = zone)
            if (!device.hasHingeSensor) NoticeCard(stringResource(R.string.not_foldable))

            if (twoColumns) {
                Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Gap)) {
                        HeroCard(live, stats, now, actions)
                        TotalsRow(stats)
                        TodayCard(stats)
                        MilestoneCard(stats)
                        TrackingCard(live, stats, settings, device, now, zone, actions)
                        AppearanceCard(settings, stats, blurEnabled, actions)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Gap)) {
                        HourlyCard(stats, now, zone)
                        WeekCard(stats)
                        InsightsCard(stats, zone)
                        RecentCard(stats, now, zone)
                    }
                }
            } else {
                HeroCard(live, stats, now, actions)
                TotalsRow(stats)
                TodayCard(stats)
                HourlyCard(stats, now, zone)
                WeekCard(stats)
                InsightsCard(stats, zone)
                MilestoneCard(stats)
                RecentCard(stats, now, zone)
                TrackingCard(live, stats, settings, device, now, zone, actions)
                AppearanceCard(settings, stats, blurEnabled, actions)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun Header(live: LiveFoldState, now: Long, zone: ZoneId) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.app_name),
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.5).sp,
                color = FoldColors.TextPrimary,
            )
            Text(
                Format.longDate(Instant.ofEpochMilli(now).atZone(zone).toLocalDate()),
                style = FoldType.Caption.copy(fontSize = 13.sp, color = FoldColors.TextSecondary),
            )
        }
        StatusPill(live.running, stringResource(R.string.live), stringResource(R.string.paused))
    }
}

@Composable
private fun NoticeCard(text: String) {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Text(text, style = FoldType.Body.copy(color = FoldColors.TextSecondary, fontSize = 13.sp))
    }
}

@Composable
private fun HeroCard(live: LiveFoldState, stats: DashboardStats, now: Long, actions: DashboardActions) {
    val angle = live.angle ?: when (live.folded) {
        true -> 0f
        false -> 180f
        null -> 90f
    }
    val postureText = when (live.posture) {
        Posture.FOLDED -> stringResource(R.string.state_folded)
        Posture.FLEX -> stringResource(R.string.state_flex)
        Posture.FLAT -> stringResource(R.string.state_unfolded)
        Posture.UNKNOWN -> stringResource(if (live.running) R.string.state_unknown else R.string.paused)
    }
    // How long the current state has lasted, if the latest recorded event matches it.
    val since = stats.lastEvent?.takeIf { e -> live.folded != null && (e.type == EventType.FOLD) == live.folded }

    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HingeVisual(angle = angle, modifier = Modifier.size(width = 136.dp, height = 108.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = postureText,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                    label = "posture",
                ) { text ->
                    Text(
                        text,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.5).sp,
                        color = FoldColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (since != null) {
                    Text(
                        stringResource(R.string.for_duration, Format.duration(now - since.timestamp, withSeconds = true)),
                        style = FoldType.Caption.copy(fontSize = 13.sp, color = FoldColors.TextSecondary),
                    )
                }
                Spacer(Modifier.height(12.dp))
                if (live.running) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            live.angle?.let { "${it.toInt()}°" } ?: stringResource(R.string.dash),
                            style = FoldType.Number,
                        )
                        Text(
                            stringResource(if (live.angle != null) R.string.hinge_angle else R.string.no_angle),
                            modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
                            style = FoldType.Caption,
                        )
                    }
                    if (live.source == DetectionSource.DISPLAY) {
                        Text(stringResource(R.string.source_display), style = FoldType.Caption.copy(fontSize = 11.sp))
                    }
                } else {
                    Text(stringResource(R.string.tracking_paused), style = FoldType.Caption)
                    Spacer(Modifier.height(6.dp))
                    PillButton(stringResource(R.string.resume)) { actions.onTrackingChange(true) }
                }
            }
        }
    }
}

/** An accent-coloured glass capsule: tinted body, bright top sheen and rim. */
@Composable
private fun PillButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(FoldColors.Unfold)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent, Color.White.copy(alpha = 0.12f))))
            .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = FoldColors.Deep)
    }
}

@Composable
private fun AnimatedCount(value: Int, style: TextStyle, modifier: Modifier = Modifier) {
    val animated by animateIntAsState(value, tween(650), label = "count")
    Text(Format.count(animated), style = style, modifier = modifier, maxLines = 1)
}

@Composable
private fun TotalsRow(stats: DashboardStats) {
    Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
        TotalTile(
            label = stringResource(R.string.total_folds),
            value = stats.totalFolds,
            today = stats.todayFolds,
            icon = R.drawable.ic_fold,
            color = FoldColors.Fold,
            modifier = Modifier.weight(1f),
        )
        TotalTile(
            label = stringResource(R.string.total_unfolds),
            value = stats.totalUnfolds,
            today = stats.todayUnfolds,
            icon = R.drawable.ic_unfold,
            color = FoldColors.Unfold,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TotalTile(label: String, value: Int, today: Int, icon: Int, color: Color, modifier: Modifier) {
    GlassCard(modifier, contentPadding = PaddingValues(18.dp)) {
        IconBadge(icon, color)
        Spacer(Modifier.height(14.dp))
        Text(label, style = FoldType.Caption.copy(fontSize = 13.sp, color = FoldColors.TextSecondary))
        AnimatedCount(value, FoldType.Display)
        Text(
            stringResource(R.string.plus_today, Format.count(today)),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = color,
        )
    }
}

@Composable
private fun TodayCard(stats: DashboardStats) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(stringResource(R.string.today), Modifier.weight(1f))
            val delta = stats.todayUnfolds - stats.yesterdayUnfolds
            if (stats.yesterdayUnfolds > 0 || stats.todayUnfolds > 0) {
                val sign = if (delta > 0) "+" else ""
                Text(
                    stringResource(R.string.vs_yesterday, "$sign${Format.count(delta)}"),
                    modifier = Modifier
                        .glassChip(CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (delta > 0) FoldColors.Positive else FoldColors.TextSecondary,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row {
            TodayFigure(stats.todayFolds, stringResource(R.string.folds), FoldColors.Fold, Modifier.weight(1f))
            TodayFigure(stats.todayUnfolds, stringResource(R.string.unfolds), FoldColors.Unfold, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        SplitBar(stats.today.unfoldedMs, stats.today.foldedMs)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendItem(FoldColors.Unfold, stringResource(R.string.time_unfolded), Format.duration(stats.today.unfoldedMs))
            LegendItem(FoldColors.Fold, stringResource(R.string.time_folded), Format.duration(stats.today.foldedMs))
        }
    }
}

@Composable
private fun TodayFigure(value: Int, label: String, color: Color, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        AnimatedCount(value, FoldType.Number.copy(fontSize = 34.sp))
        Text(
            label,
            modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
            fontSize = 13.sp,
            color = color,
        )
    }
}

@Composable
private fun HourlyCard(stats: DashboardStats, now: Long, zone: ZoneId) {
    GlassCard(Modifier.fillMaxWidth()) {
        SectionLabel(stringResource(R.string.unfolds_by_hour))
        Spacer(Modifier.height(16.dp))
        HourlyBars(
            values = stats.hourlyUnfoldsToday,
            currentHour = Instant.ofEpochMilli(now).atZone(zone).hour,
            color = FoldColors.Unfold,
        )
    }
}

@Composable
private fun WeekCard(stats: DashboardStats) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(stringResource(R.string.last_7_days), Modifier.weight(1f))
            LegendItem(FoldColors.Fold, stringResource(R.string.folds), "")
            Spacer(Modifier.width(10.dp))
            LegendItem(FoldColors.Unfold, stringResource(R.string.unfolds), "")
        }
        Spacer(Modifier.height(12.dp))
        WeekBars(stats.lastSevenDays)
    }
}

@Composable
private fun InsightsCard(stats: DashboardStats, zone: ZoneId) {
    val dash = stringResource(R.string.dash)
    val tiles = listOf(
        stringResource(R.string.avg_per_day) to
            (if (stats.trackingSince != null) Format.decimal(stats.avgUnfoldsPerDay) else dash),
        stringResource(R.string.peak_day) to
            (stats.peakDay?.let { "${Format.shortDate(it.date)} · ${Format.count(it.unfolds)}" } ?: dash),
        stringResource(R.string.longest_session) to
            (if (stats.longestUnfoldedMs >= 1_000) Format.duration(stats.longestUnfoldedMs) else dash),
        stringResource(R.string.avg_session) to
            (if (stats.avgUnfoldedSessionMs >= 1_000) Format.duration(stats.avgUnfoldedSessionMs) else dash),
        stringResource(R.string.active_hour) to (stats.mostActiveHour?.let(Format::hour) ?: dash),
        stringResource(R.string.tracking_since) to
            (stats.trackingSince?.let { Format.shortDate(Instant.ofEpochMilli(it).atZone(zone).toLocalDate()) } ?: dash),
        stringResource(R.string.all_time_unfolded) to
            (if (stats.allTime.unfoldedMs >= 1_000) Format.duration(stats.allTime.unfoldedMs) else dash),
        stringResource(R.string.all_time_folded) to
            (if (stats.allTime.foldedMs >= 1_000) Format.duration(stats.allTime.foldedMs) else dash),
    )
    GlassCard(Modifier.fillMaxWidth()) {
        SectionLabel(stringResource(R.string.insights))
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (label, value) -> InsightTile(label, value, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun InsightTile(label: String, value: String, modifier: Modifier) {
    Column(
        modifier
            .glassChip(RoundedCornerShape(18.dp), fill = Color.White.copy(alpha = 0.05f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(label, style = FoldType.Caption.copy(fontSize = 11.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
            color = FoldColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun nextMilestone(count: Int): Int {
    val steps = intArrayOf(100, 250, 500, 1_000, 2_500, 5_000, 10_000, 25_000, 50_000, 100_000, 150_000, 200_000)
    return steps.firstOrNull { it > count } ?: ((count / 100_000 + 1) * 100_000)
}

@Composable
private fun MilestoneCard(stats: DashboardStats) {
    val target = nextMilestone(stats.totalFolds)
    val progress = stats.totalFolds / target.toFloat()
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                ProgressRing(progress, Modifier.size(84.dp))
                Text(
                    stringResource(R.string.percent, (progress * 100).toInt()),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = FoldColors.TextPrimary,
                )
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                SectionLabel(stringResource(R.string.milestone))
                Spacer(Modifier.height(4.dp))
                Text(Format.count(target), style = FoldType.Number.copy(fontSize = 30.sp))
                Text(
                    stringResource(R.string.milestone_progress, Format.count(stats.totalFolds), Format.count(target)),
                    style = FoldType.Caption.copy(color = FoldColors.TextSecondary),
                )
                // Folds and unfolds pair up, so the unfold rate is a good estimate of the fold rate.
                if (stats.avgUnfoldsPerDay >= 0.5) {
                    val days = ceil((target - stats.totalFolds) / stats.avgUnfoldsPerDay).toInt()
                    Text(stringResource(R.string.eta_days, Format.count(days)), style = FoldType.Caption)
                }
            }
        }
    }
}

@Composable
private fun RecentCard(stats: DashboardStats, now: Long, zone: ZoneId) {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)) {
        SectionLabel(stringResource(R.string.recent_activity))
        Spacer(Modifier.height(6.dp))
        // Each event with the entry before it. At the edge of a deleted day that isn't an event, and no span is shown.
        val shown = stats.recent.mapIndexedNotNull { index, entry ->
            (entry as? FoldEvent)?.let { it to stats.recent.getOrNull(index + 1) as? FoldEvent }
        }.take(RECENT_SHOWN)
        if (shown.isEmpty()) {
            Text(
                stringResource(R.string.no_activity),
                modifier = Modifier.padding(vertical = 14.dp),
                style = FoldType.Caption.copy(fontSize = 13.sp),
            )
        }
        val justNow = stringResource(R.string.just_now)
        shown.forEachIndexed { index, (event, previous) ->
            if (index > 0) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 48.dp)
                        .height(1.dp)
                        .background(FoldColors.Hairline),
                )
            }
            RecentRow(event, previous, now, zone, justNow)
        }
    }
}

@Composable
private fun RecentRow(event: FoldEvent, previous: FoldEvent?, now: Long, zone: ZoneId, justNow: String) {
    val folded = event.type == EventType.FOLD
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(
            icon = if (folded) R.drawable.ic_fold else R.drawable.ic_unfold,
            tint = if (folded) FoldColors.Fold else FoldColors.Unfold,
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(if (folded) R.string.event_folded else R.string.event_unfolded),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = FoldColors.TextPrimary,
            )
            if (previous != null) {
                val span = Format.duration(event.timestamp - previous.timestamp)
                Text(
                    stringResource(if (folded) R.string.after_unfolded else R.string.after_folded, span),
                    style = FoldType.Caption,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Format.clock(event.timestamp, zone), fontSize = 14.sp, color = FoldColors.TextPrimary)
            Text(Format.relative(event.timestamp, now, justNow), style = FoldType.Caption)
        }
    }
}

@Composable
private fun TrackingCard(
    live: LiveFoldState,
    stats: DashboardStats,
    settings: SettingsState,
    device: DeviceStatus,
    now: Long,
    zone: ZoneId,
    actions: DashboardActions,
) {
    var choosingDay by rememberSaveable { mutableStateOf(false) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }

    GlassCard(Modifier.fillMaxWidth()) {
        SectionLabel(stringResource(R.string.settings))
        Spacer(Modifier.height(8.dp))

        SettingRow(
            title = stringResource(R.string.background_counting),
            subtitle = stringResource(
                when {
                    !live.running -> R.string.background_counting_desc
                    live.source == DetectionSource.DISPLAY -> R.string.source_display
                    else -> R.string.source_hinge
                },
            ),
        ) {
            GlassSwitch(checked = settings.trackingEnabled, onCheckedChange = actions.onTrackingChange)
        }

        SettingRow(
            title = stringResource(R.string.notifications),
            subtitle = stringResource(
                if (settings.notificationsEnabled) R.string.notifications_on_desc else R.string.notifications_off_desc,
            ),
        ) {
            GlassSwitch(checked = settings.notificationsEnabled, onCheckedChange = actions.onNotificationsChange)
        }

        if (settings.notificationsEnabled && device.notificationsBlocked) {
            SettingRow(
                title = stringResource(R.string.notif_perm_title),
                subtitle = stringResource(R.string.notif_perm_desc),
                onClick = actions.onAllowNotifications,
            ) { Chevron() }
        }

        if (device.batteryRestricted) {
            SettingRow(
                title = stringResource(R.string.battery_title),
                subtitle = stringResource(R.string.battery_desc),
                onClick = actions.onFixBattery,
            ) { Chevron() }
        }

        if (stats.days.isNotEmpty()) {
            SettingRow(
                title = stringResource(R.string.delete_day),
                subtitle = stringResource(R.string.delete_day_desc),
                onClick = { choosingDay = true },
            ) { Chevron() }
        }

        TextButton(onClick = { confirmReset = true }, contentPadding = PaddingValues(horizontal = 0.dp)) {
            Text(stringResource(R.string.reset_data), color = FoldColors.Danger, fontWeight = FontWeight.Medium)
        }
    }

    if (choosingDay) {
        DeleteDayDialog(
            days = stats.days,
            today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),
            onDelete = { date ->
                choosingDay = false
                actions.onDeleteDay(date)
            },
            onDismiss = { choosingDay = false },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.reset_title)) },
            text = { Text(stringResource(R.string.reset_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    actions.onReset()
                }) { Text(stringResource(R.string.reset_confirm), color = FoldColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) }
            },
            containerColor = FoldColors.Surface,
        )
    }
}

private const val RECENT_SHOWN = 15

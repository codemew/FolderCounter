package com.codemew.foldercounter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codemew.foldercounter.R
import com.codemew.foldercounter.data.DashboardStats
import com.codemew.foldercounter.data.DayRecord
import com.codemew.foldercounter.ui.components.GlassCard
import com.codemew.foldercounter.ui.components.SectionLabel
import com.codemew.foldercounter.ui.theme.FoldColors
import com.codemew.foldercounter.ui.theme.FoldType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.WeekFields

/**
 * A month at a time. The busier the day, the brighter its cell; the month's busiest day has a ring.
 * Tapping a day opens [DayDialog], where its numbers can be changed or deleted.
 */
@Composable
internal fun CalendarCard(stats: DashboardStats, today: LocalDate, actions: DashboardActions) {
    var month by rememberSaveable { mutableStateOf(YearMonth.from(today)) }
    var openDate by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val records = remember(stats.days) { stats.days.associateBy { it.date } }
    val active = remember(stats.days, month) { stats.days.filter { YearMonth.from(it.date) == month && it.peak > 0 } }
    val busiest = active.maxByOrNull { it.peak }
    val brightestAt = brightestAt(active.map { it.peak })

    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionLabel(stringResource(R.string.calendar))
                Spacer(Modifier.height(2.dp))
                Text(Format.month(month), fontSize = 20.sp, fontWeight = FontWeight.Medium, color = FoldColors.TextPrimary)
            }
            MonthButton("‹", stringResource(R.string.previous_month)) { month = month.minusMonths(1) }
            MonthButton("›", stringResource(R.string.next_month), enabled = month < YearMonth.from(today)) {
                month = month.plusMonths(1)
            }
        }
        Spacer(Modifier.height(10.dp))

        val locale = LocalConfiguration.current.locales[0]
        val firstDayOfWeek = WeekFields.of(locale).firstDayOfWeek
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CellGap)) {
            repeat(7) { i ->
                Text(
                    firstDayOfWeek.plus(i.toLong()).getDisplayName(TextStyle.SHORT, locale),
                    Modifier.weight(1f),
                    style = FoldType.Caption.copy(fontSize = 11.sp),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(CellGap)) {
            weeksOf(month, firstDayOfWeek).forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CellGap)) {
                    week.forEach { date ->
                        if (date == null) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            DayCell(
                                date = date,
                                record = records[date],
                                isBusiest = date == busiest?.date,
                                brightestAt = brightestAt,
                                today = today,
                                onClick = { openDate = date },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (busiest != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).border(BusiestRing, FoldColors.TextPrimary, RoundedCornerShape(4.dp)))
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(
                        R.string.busiest_in_month,
                        Format.shortDate(busiest.date),
                        foldsText(busiest.folds),
                        unfoldsText(busiest.unfolds),
                    ),
                    style = FoldType.Caption.copy(fontSize = 13.sp, color = FoldColors.TextSecondary),
                )
            }
            Spacer(Modifier.height(4.dp))
        }
        Text(stringResource(R.string.calendar_hint), style = FoldType.Caption)
    }

    openDate?.let { date ->
        DayDialog(
            date = date,
            record = records[date],
            isToday = date == today,
            onSave = { counts ->
                openDate = null
                actions.onSetDay(date, counts)
            },
            onDelete = {
                openDate = null
                actions.onDeleteDay(date)
            },
            onDismiss = { openDate = null },
        )
    }
}

@Composable
private fun MonthButton(symbol: String, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            symbol,
            Modifier.clearAndSetSemantics { contentDescription = label },
            fontSize = 26.sp,
            color = if (enabled) FoldColors.TextPrimary else FoldColors.TextPrimary.copy(alpha = 0.25f),
        )
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    record: DayRecord?,
    isBusiest: Boolean,
    brightestAt: Int,
    today: LocalDate,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val isFuture = date > today
    val fill = when {
        isFuture -> Color.Transparent
        record == null || record.peak == 0 -> Color.White.copy(alpha = 0.04f)
        else -> FoldColors.Unfold.copy(alpha = 0.06f + 0.49f * (record.peak / brightestAt.toFloat()).coerceAtMost(1f))
    }
    val description = when {
        record == null -> Format.fullDate(date)
        else -> "${Format.fullDate(date)}, ${foldsText(record.folds)}, ${unfoldsText(record.unfolds)}"
    }
    Box(
        modifier
            .height(48.dp)
            .clip(CellShape)
            .background(fill)
            .then(if (isBusiest) Modifier.border(BusiestRing, FoldColors.TextPrimary, CellShape) else Modifier)
            .clickable(enabled = !isFuture, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.clearAndSetSemantics { contentDescription = description },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = FoldType.Caption.copy(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal,
                    color = when {
                        isFuture -> FoldColors.TextPrimary.copy(alpha = 0.25f)
                        date == today -> FoldColors.TextPrimary
                        else -> FoldColors.TextSecondary
                    },
                ),
            )
            // The higher of the two counts, as in the weekly chart. The dialog shows both.
            Text(
                record?.let { Format.count(it.peak) }.orEmpty(),
                style = FoldType.Body.copy(fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * The count from which a cell has full brightness: the month's highest, but at most twice its median,
 * so that one extreme day doesn't make all the others look the same.
 */
internal fun brightestAt(counts: List<Int>): Int {
    if (counts.isEmpty()) return 1
    val sorted = counts.sorted()
    return minOf(sorted.last(), 2 * sorted[sorted.size / 2]).coerceAtLeast(1)
}

/** The month as rows of seven, with nulls where a week reaches into the previous or next month. */
internal fun weeksOf(month: YearMonth, firstDayOfWeek: DayOfWeek): List<List<LocalDate?>> {
    val leading = Math.floorMod(month.atDay(1).dayOfWeek.value - firstDayOfWeek.value, 7)
    val days = List<LocalDate?>(leading) { null } + List(month.lengthOfMonth()) { month.atDay(it + 1) }
    return days.chunked(7).map { week -> week + List(7 - week.size) { null } }
}

private val CellGap = 4.dp
private val CellShape = RoundedCornerShape(12.dp)
private val BusiestRing = 1.5.dp

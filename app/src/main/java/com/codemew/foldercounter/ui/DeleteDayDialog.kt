package com.codemew.foldercounter.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codemew.foldercounter.R
import com.codemew.foldercounter.data.DayRecord
import com.codemew.foldercounter.ui.theme.FoldColors
import com.codemew.foldercounter.ui.theme.FoldType
import java.time.LocalDate

/** Lists every day with records; tapping one asks for confirmation before [onDelete]. */
@Composable
internal fun DeleteDayDialog(
    days: List<DayRecord>,
    today: LocalDate,
    onDelete: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    var chosenDate by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val chosen = days.firstOrNull { it.date == chosenDate }

    if (chosen == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.delete_day_pick)) },
            text = {
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(days, key = { it.date.toEpochDay() }) { day ->
                        DayRow(day, isToday = day.date == today) { chosenDate = day.date }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            },
            containerColor = FoldColors.Surface,
        )
    } else {
        AlertDialog(
            onDismissRequest = { chosenDate = null },
            title = { Text(stringResource(R.string.delete_day_title, Format.fullDate(chosen.date))) },
            text = {
                Column {
                    Text(stringResource(R.string.delete_day_message, folds(chosen), unfolds(chosen)))
                    if (chosen.brief >= SUSPICIOUS_BRIEF) {
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.delete_day_brief, Format.count(chosen.brief)))
                    }
                    if (chosen.date == today) {
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.delete_day_today))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onDelete(chosen.date) }) {
                    Text(stringResource(R.string.delete_day_confirm), color = FoldColors.Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { chosenDate = null }) { Text(stringResource(R.string.cancel)) }
            },
            containerColor = FoldColors.Surface,
        )
    }
}

@Composable
private fun DayRow(day: DayRecord, isToday: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (isToday) stringResource(R.string.today) else Format.fullDate(day.date),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = FoldColors.TextPrimary,
            )
            Text("${folds(day)} · ${unfolds(day)}", style = FoldType.Caption)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(R.string.delete_day_confirm),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = FoldColors.Danger,
        )
    }
}

@Composable
private fun folds(day: DayRecord) = pluralStringResource(R.plurals.count_folds, day.folds, Format.count(day.folds))

@Composable
private fun unfolds(day: DayRecord) =
    pluralStringResource(R.plurals.count_unfolds, day.unfolds, Format.count(day.unfolds))

/** A few quick flips can be real; from this many on, the day's counts deserve a warning. */
private const val SUSPICIOUS_BRIEF = 10

package com.codemew.foldercounter.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.codemew.foldercounter.R
import com.codemew.foldercounter.data.DayRecord
import com.codemew.foldercounter.data.Totals
import com.codemew.foldercounter.ui.components.IconBadge
import com.codemew.foldercounter.ui.theme.FoldColors
import com.codemew.foldercounter.ui.theme.FoldType
import java.time.LocalDate

private enum class DayDialogStep { VIEW, EDIT, DELETE }

/** Shows one day's numbers and lets the user set them by hand or, after confirming, delete them. */
@Composable
internal fun DayDialog(
    date: LocalDate,
    record: DayRecord?,
    isToday: Boolean,
    onSave: (Totals) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var step by rememberSaveable { mutableStateOf(DayDialogStep.VIEW) }
    val back = { step = DayDialogStep.VIEW }
    when (step) {
        DayDialogStep.VIEW -> ViewDay(
            date = date,
            record = record,
            onEdit = { step = DayDialogStep.EDIT },
            onDelete = { step = DayDialogStep.DELETE },
            onDismiss = onDismiss,
        )
        DayDialogStep.EDIT -> EditDay(date, record, isToday, onSave, onCancel = back)
        DayDialogStep.DELETE -> DeleteDay(date, record, isToday, onDelete, onCancel = back)
    }
}

@Composable
private fun ViewDay(date: LocalDate, record: DayRecord?, onEdit: () -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Format.fullDate(date)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (record == null) {
                    Text(stringResource(R.string.day_no_records))
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                        DayNumber(R.drawable.ic_fold, FoldColors.Fold, record.folds, stringResource(R.string.folds))
                        DayNumber(R.drawable.ic_unfold, FoldColors.Unfold, record.unfolds, stringResource(R.string.unfolds))
                    }
                    if (record.setByHand) Text(stringResource(R.string.day_set_by_hand))
                    if (record.brief >= SUSPICIOUS_BRIEF) {
                        Text(stringResource(R.string.day_brief, Format.count(record.brief)))
                    }
                }
            }
        },
        confirmButton = {
            // The dialog lays these out from the end, so Edit is the last one.
            TextButton(onClick = onEdit) { Text(stringResource(R.string.edit)) }
            if (record != null) {
                TextButton(onClick = onDelete) { Text(stringResource(R.string.delete), color = FoldColors.Danger) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
        containerColor = FoldColors.Surface,
    )
}

@Composable
private fun DayNumber(icon: Int, color: Color, value: Int, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, color)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(Format.count(value), style = FoldType.Number)
            Text(label, style = FoldType.Caption)
        }
    }
}

@Composable
private fun EditDay(date: LocalDate, record: DayRecord?, isToday: Boolean, onSave: (Totals) -> Unit, onCancel: () -> Unit) {
    var folds by rememberSaveable { mutableStateOf(record?.folds?.toString().orEmpty()) }
    var unfolds by rememberSaveable { mutableStateOf(record?.unfolds?.toString().orEmpty()) }
    val counts = folds.toIntOrNull()?.let { f -> unfolds.toIntOrNull()?.let { u -> Totals(f, u) } }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(Format.fullDate(date)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CountField(folds, { folds = it }, stringResource(R.string.widget_folds), Modifier.weight(1f))
                    CountField(unfolds, { unfolds = it }, stringResource(R.string.widget_unfolds), Modifier.weight(1f))
                }
                Text(stringResource(if (isToday) R.string.day_edit_today else R.string.day_edit_message))
            }
        },
        confirmButton = {
            TextButton(onClick = { counts?.let(onSave) }, enabled = counts != null) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
        containerColor = FoldColors.Surface,
    )
}

@Composable
private fun CountField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { text -> onValueChange(text.filter { it in '0'..'9' }.take(MAX_DIGITS)) },
        modifier = modifier,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@Composable
private fun DeleteDay(date: LocalDate, record: DayRecord?, isToday: Boolean, onDelete: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.delete_day_title, Format.fullDate(date))) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val folds = foldsText(record?.folds ?: 0)
                val unfolds = unfoldsText(record?.unfolds ?: 0)
                Text(stringResource(R.string.delete_day_message, folds, unfolds))
                if (isToday) Text(stringResource(R.string.delete_day_today))
            }
        },
        confirmButton = {
            TextButton(onClick = onDelete) { Text(stringResource(R.string.delete), color = FoldColors.Danger) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
        containerColor = FoldColors.Surface,
    )
}

@Composable
internal fun foldsText(count: Int) = pluralStringResource(R.plurals.count_folds, count, Format.count(count))

@Composable
internal fun unfoldsText(count: Int) = pluralStringResource(R.plurals.count_unfolds, count, Format.count(count))

private const val MAX_DIGITS = 4

/** A few quick flips can be real; from this many on, the day's numbers deserve a warning. */
private const val SUSPICIOUS_BRIEF = 10

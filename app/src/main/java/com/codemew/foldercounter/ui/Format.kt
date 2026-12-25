package com.codemew.foldercounter.ui

import android.text.format.DateFormat
import android.text.format.DateUtils
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

internal object Format {
    private val numbers: NumberFormat get() = NumberFormat.getIntegerInstance()
    private val clock: DateTimeFormatter get() = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

    fun count(value: Int): String = numbers.format(value)

    fun decimal(value: Double): String =
        NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }.format(value)

    /** "2d 4h", "3h 12m", "12m", "45s". */
    fun duration(ms: Long, withSeconds: Boolean = false): String {
        val totalSeconds = (ms / 1000).coerceAtLeast(0)
        val days = totalSeconds / 86_400
        val hours = totalSeconds % 86_400 / 3_600
        val minutes = totalSeconds % 3_600 / 60
        val seconds = totalSeconds % 60
        return when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 && withSeconds -> "${minutes}m ${seconds}s"
            minutes > 0 -> "${minutes}m"
            else -> "${seconds}s"
        }
    }

    fun clock(timestamp: Long, zone: ZoneId): String = clock.format(Instant.ofEpochMilli(timestamp).atZone(zone))

    fun hour(hour: Int): String = clock.format(LocalTime.of(hour, 0))

    fun shortDate(date: LocalDate): String =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMd")).format(date)

    fun longDate(date: LocalDate): String =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEMMMMd")).format(date)

    /** With weekday and year, for days that can be long ago. */
    fun fullDate(date: LocalDate): String =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), "yMMMEd")).format(date)

    fun month(month: YearMonth): String =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), "yMMMM")).format(month)

    fun relative(timestamp: Long, now: Long, justNow: String): String =
        if (now - timestamp < DateUtils.MINUTE_IN_MILLIS) {
            justNow
        } else {
            DateUtils.getRelativeTimeSpanString(
                timestamp,
                now,
                DateUtils.MINUTE_IN_MILLIS,
                DateUtils.FORMAT_ABBREV_RELATIVE,
            ).toString()
        }
}

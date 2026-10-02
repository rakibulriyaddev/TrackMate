package com.trackmate.app.ui.components

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private val TimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val DayMonthFormatter = DateTimeFormatter.ofPattern("d MMM")
private val DayMonthYearFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")

/**
 * Chat-list style timestamp: "14:05" today, "Yesterday", weekday within the last week,
 * "3 Sep" this year, "3 Sep 2025" otherwise.
 */
fun formatRelativeTime(
    instant: Instant,
    yesterdayLabel: String,
    now: Instant = Instant.now(),
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): String {
    val then = instant.atZone(zone)
    val today = now.atZone(zone).toLocalDate()
    val date: LocalDate = then.toLocalDate()
    val daysAgo = ChronoUnit.DAYS.between(date, today)
    return when {
        daysAgo <= 0L -> then.format(TimeFormatter)
        daysAgo == 1L -> yesterdayLabel
        daysAgo < 7L -> date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
        date.year == today.year -> then.format(DayMonthFormatter.withLocale(locale))
        else -> then.format(DayMonthYearFormatter.withLocale(locale))
    }
}

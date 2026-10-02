package com.trackmate.app.ui.components

import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class RelativeTimeTest {
    private val zone = ZoneId.of("UTC")
    private val now = LocalDateTime.of(2026, 10, 2, 15, 30).atZone(zone).toInstant()

    private fun at(y: Int, m: Int, d: Int, h: Int = 9, min: Int = 5) =
        LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant()

    private fun format(y: Int, m: Int, d: Int, h: Int = 9, min: Int = 5) =
        formatRelativeTime(at(y, m, d, h, min), "Yesterday", now, zone, Locale.ENGLISH)

    @Test fun todayShowsClockTime() = assertEquals("09:05", format(2026, 10, 2))

    @Test fun yesterdayShowsLabel() = assertEquals("Yesterday", format(2026, 10, 1, 23, 59))

    @Test fun withinWeekShowsWeekday() = assertEquals("Mon", format(2026, 9, 28))

    @Test fun sameYearShowsDayMonth() = assertEquals("3 Sep", format(2026, 9, 3))

    @Test fun olderShowsYear() = assertEquals("3 Sep 2025", format(2025, 9, 3))

    @Test fun futureClockSkewTreatedAsToday() = assertEquals("16:00", format(2026, 10, 2, 16, 0))
}

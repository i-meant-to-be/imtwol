package com.imeanttobe.wol.feature.common

import com.imeanttobe.wol.domain.model.FavoriteSchedule
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.util.Locale

class FavoriteScheduleFormatterTest {
    @Test
    fun formats24HourTimeBoundaries() {
        assertEquals("00:00", FavoriteScheduleFormatter.formatTime(0, 0, is24HourFormat = true, Locale.ENGLISH))
        assertEquals("09:00", FavoriteScheduleFormatter.formatTime(9, 0, is24HourFormat = true, Locale.KOREAN))
        assertEquals("12:00", FavoriteScheduleFormatter.formatTime(12, 0, is24HourFormat = true, Locale.ENGLISH))
        assertEquals("21:30", FavoriteScheduleFormatter.formatTime(21, 30, is24HourFormat = true, Locale.KOREAN))
        assertEquals("23:59", FavoriteScheduleFormatter.formatTime(23, 59, is24HourFormat = true, Locale.ENGLISH))
    }

    @Test
    fun formats12HourTimeForEnglishAndKoreanLocales() {
        assertEquals("12:00 AM", FavoriteScheduleFormatter.formatTime(0, 0, is24HourFormat = false, Locale.US))
        assertEquals("9:00 AM", FavoriteScheduleFormatter.formatTime(9, 0, is24HourFormat = false, Locale.US))
        assertEquals("12:00 PM", FavoriteScheduleFormatter.formatTime(12, 0, is24HourFormat = false, Locale.US))
        assertEquals("9:30 PM", FavoriteScheduleFormatter.formatTime(21, 30, is24HourFormat = false, Locale.US))
        assertEquals("11:59 PM", FavoriteScheduleFormatter.formatTime(23, 59, is24HourFormat = false, Locale.US))

        assertEquals("오전 12:00", FavoriteScheduleFormatter.formatTime(0, 0, is24HourFormat = false, Locale.KOREAN))
        assertEquals("오전 9:00", FavoriteScheduleFormatter.formatTime(9, 0, is24HourFormat = false, Locale.KOREAN))
        assertEquals("오후 12:00", FavoriteScheduleFormatter.formatTime(12, 0, is24HourFormat = false, Locale.KOREAN))
        assertEquals("오후 9:30", FavoriteScheduleFormatter.formatTime(21, 30, is24HourFormat = false, Locale.KOREAN))
        assertEquals("오후 11:59", FavoriteScheduleFormatter.formatTime(23, 59, is24HourFormat = false, Locale.KOREAN))
    }

    @Test
    fun formatsDayGroupsAndSortsCustomDaysFromMondayToSunday() {
        val shortEn = { day: DayOfWeek ->
            when (day) {
                DayOfWeek.MONDAY -> "Mon"
                DayOfWeek.TUESDAY -> "Tue"
                DayOfWeek.WEDNESDAY -> "Wed"
                DayOfWeek.THURSDAY -> "Thu"
                DayOfWeek.FRIDAY -> "Fri"
                DayOfWeek.SATURDAY -> "Sat"
                DayOfWeek.SUNDAY -> "Sun"
            }
        }

        val labels =
            ScheduleDayLabels(
                everyDay = "Every day",
                weekdays = "Weekdays",
                weekends = "Weekends",
                shortDayLabel = shortEn,
            )

        assertEquals(
            "Every day",
            FavoriteScheduleFormatter.formatDays(
                daysOfWeek = FavoriteSchedule.ALL_DAYS,
                labels = labels,
            ),
        )
        assertEquals(
            "Weekdays",
            FavoriteScheduleFormatter.formatDays(
                daysOfWeek =
                    setOf(
                        DayOfWeek.FRIDAY,
                        DayOfWeek.MONDAY,
                        DayOfWeek.WEDNESDAY,
                        DayOfWeek.TUESDAY,
                        DayOfWeek.THURSDAY,
                    ),
                labels = labels,
            ),
        )
        assertEquals(
            "Weekends",
            FavoriteScheduleFormatter.formatDays(
                daysOfWeek = setOf(DayOfWeek.SUNDAY, DayOfWeek.SATURDAY),
                labels = labels,
            ),
        )
        assertEquals(
            "Mon, Wed, Fri, Sun",
            FavoriteScheduleFormatter.formatDays(
                daysOfWeek = setOf(DayOfWeek.SUNDAY, DayOfWeek.FRIDAY, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
                labels = labels,
            ),
        )
    }

    @Test
    fun formatsSummaryWithLocalizedPattern() {
        val schedule =
            FavoriteSchedule(
                enabled = true,
                hour = 8,
                minute = 30,
                daysOfWeek = setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY),
            )
        val summary =
            FavoriteScheduleFormatter.formatSummary(
                schedule = schedule,
                is24HourFormat = true,
                locale = Locale.KOREAN,
                summaryFormat = "%1\$s · %2\$s",
                labels =
                    ScheduleDayLabels(
                        everyDay = "매일",
                        weekdays = "평일",
                        weekends = "주말",
                        shortDayLabel = { day ->
                            if (day == DayOfWeek.MONDAY) "월" else "금"
                        },
                    ),
            )
        assertEquals("08:30 · 월, 금", summary)
    }
}

package com.imeanttobe.wol.domain.validator

import com.imeanttobe.wol.domain.model.FavoriteSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

class NextScheduleTimeCalculatorTest {
    private val calculator = NextScheduleTimeCalculator()
    private val seoulZone = ZoneId.of("Asia/Seoul")
    private val newYorkZone = ZoneId.of("America/New_York")

    @Test
    fun `returns null when schedule is disabled`() {
        val schedule =
            FavoriteSchedule(
                enabled = false,
                hour = 9,
                minute = 0,
                daysOfWeek = FavoriteSchedule.ALL_DAYS,
            )
        val now = epochMillis(2026, 12, 28, 8, 0, zoneId = seoulZone)

        assertNull(calculator.calculateNextTriggerEpochMillis(schedule, now, seoulZone))
    }

    @Test
    fun `selects same day when target time is 1ms in the future`() {
        val schedule = FavoriteSchedule.defaultEnabled()
        val now = epochMillis(2026, 12, 28, 8, 59, 59, 999, seoulZone)
        val expected = epochMillis(2026, 12, 28, 9, 0, 0, 0, seoulZone)

        assertEquals(expected, calculator.calculateNextTriggerEpochMillis(schedule, now, seoulZone))
    }

    @Test
    fun `rolls over to next day when now equals target hour and minute`() {
        val schedule = FavoriteSchedule.defaultEnabled()
        val exactMatch = epochMillis(2026, 12, 28, 9, 0, 0, 0, seoulZone)
        val laterInSameMinute = epochMillis(2026, 12, 28, 9, 0, 59, 999, seoulZone)
        val expectedNextDay = epochMillis(2026, 12, 29, 9, 0, 0, 0, seoulZone)

        assertEquals(expectedNextDay, calculator.calculateNextTriggerEpochMillis(schedule, exactMatch, seoulZone))
        assertEquals(
            expectedNextDay,
            calculator.calculateNextTriggerEpochMillis(schedule, laterInSameMinute, seoulZone),
        )
    }

    @Test
    fun `handles midnight boundaries across consecutive days and weekly rollover`() {
        val dailyMidnight =
            FavoriteSchedule(
                enabled = true,
                hour = 0,
                minute = 0,
                daysOfWeek = FavoriteSchedule.ALL_DAYS,
            )
        // Monday 23:59:59.999 -> Tuesday 00:00:00.000
        val beforeMidnight = epochMillis(2026, 12, 28, 23, 59, 59, 999, seoulZone)
        val tuesdayMidnight = epochMillis(2026, 12, 29, 0, 0, 0, 0, seoulZone)
        assertEquals(
            tuesdayMidnight,
            calculator.calculateNextTriggerEpochMillis(dailyMidnight, beforeMidnight, seoulZone),
        )

        val mondayMidnightOnly = dailyMidnight.copy(daysOfWeek = setOf(DayOfWeek.MONDAY))
        val atMondayMidnight = epochMillis(2026, 12, 28, 0, 0, 0, 0, seoulZone)
        val nextMondayMidnight = epochMillis(2027, 1, 4, 0, 0, 0, 0, seoulZone)
        assertEquals(
            nextMondayMidnight,
            calculator.calculateNextTriggerEpochMillis(mondayMidnightOnly, atMondayMidnight, seoulZone),
        )
    }

    @Test
    fun `wraps around weekend to Monday and rolls single day 7 days ahead`() {
        val weekdayMorning =
            FavoriteSchedule(
                enabled = true,
                hour = 8,
                minute = 30,
                daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            )
        // Saturday 2026-12-26 10:00 -> Monday 2026-12-28 08:30
        val saturday = epochMillis(2026, 12, 26, 10, 0, zoneId = seoulZone)
        val monday = epochMillis(2026, 12, 28, 8, 30, zoneId = seoulZone)
        assertEquals(monday, calculator.calculateNextTriggerEpochMillis(weekdayMorning, saturday, seoulZone))

        val wednesdayOnly = weekdayMorning.copy(daysOfWeek = setOf(DayOfWeek.WEDNESDAY))
        val wednesdayAtTarget = epochMillis(2026, 12, 30, 8, 30, zoneId = seoulZone)
        val nextWednesday = epochMillis(2027, 1, 6, 8, 30, zoneId = seoulZone)
        assertEquals(
            nextWednesday,
            calculator.calculateNextTriggerEpochMillis(wednesdayOnly, wednesdayAtTarget, seoulZone),
        )
    }

    @Test
    fun `handles leap day and year-end transitions`() {
        val schedule = FavoriteSchedule.defaultEnabled()
        val beforeLeapDay = epochMillis(2028, 2, 28, 12, 0, zoneId = seoulZone)
        val leapDay = epochMillis(2028, 2, 29, 9, 0, zoneId = seoulZone)
        assertEquals(leapDay, calculator.calculateNextTriggerEpochMillis(schedule, beforeLeapDay, seoulZone))

        val newYearsEve = epochMillis(2026, 12, 31, 10, 0, zoneId = seoulZone)
        val newYearsDay = epochMillis(2027, 1, 1, 9, 0, zoneId = seoulZone)
        assertEquals(newYearsDay, calculator.calculateNextTriggerEpochMillis(schedule, newYearsEve, seoulZone))
    }

    @Test
    fun `handles DST spring-forward gap in America New York`() {
        val sundaySchedule =
            FavoriteSchedule(
                enabled = true,
                hour = 2,
                minute = 30,
                daysOfWeek = setOf(DayOfWeek.SUNDAY),
            )
        // 2026-03-08: 02:00 jumps to 03:00 EDT; 02:30 resolves to 03:30 EDT.
        val beforeGap = epochMillis(2026, 3, 8, 1, 0, zoneId = newYorkZone)
        val expectedGapResolved =
            ZonedDateTime
                .of(LocalDateTime.of(2026, 3, 8, 2, 30), newYorkZone)
                .toInstant()
                .toEpochMilli()
        assertEquals(
            expectedGapResolved,
            calculator.calculateNextTriggerEpochMillis(sundaySchedule, beforeGap, newYorkZone),
        )

        val afterGap = expectedGapResolved + 1_000L
        val nextSunday =
            ZonedDateTime
                .of(LocalDateTime.of(2026, 3, 15, 2, 30), newYorkZone)
                .toInstant()
                .toEpochMilli()
        assertEquals(nextSunday, calculator.calculateNextTriggerEpochMillis(sundaySchedule, afterGap, newYorkZone))
    }

    @Test
    fun `handles DST fall-back overlap without duplicate firing in America New York`() {
        val sundaySchedule =
            FavoriteSchedule(
                enabled = true,
                hour = 1,
                minute = 30,
                daysOfWeek = setOf(DayOfWeek.SUNDAY),
            )
        val edtFirstOccurrence =
            ZonedDateTime
                .of(2026, 11, 1, 1, 30, 0, 0, newYorkZone)
                .withEarlierOffsetAtOverlap()
                .toInstant()
                .toEpochMilli()
        val beforeOverlap = edtFirstOccurrence - 60_000L
        assertEquals(
            edtFirstOccurrence,
            calculator.calculateNextTriggerEpochMillis(sundaySchedule, beforeOverlap, newYorkZone),
        )

        // 1 second after first 01:30 EDT must roll to next Sunday (01:30 EST), not repeat at 01:30 EST same day.
        val rightAfterFirstOccurrence = edtFirstOccurrence + 1_000L
        val nextSunday =
            ZonedDateTime
                .of(2026, 11, 8, 1, 30, 0, 0, newYorkZone)
                .toInstant()
                .toEpochMilli()
        assertEquals(
            nextSunday,
            calculator.calculateNextTriggerEpochMillis(sundaySchedule, rightAfterFirstOccurrence, newYorkZone),
        )
    }

    @Test
    fun `produces distinct epoch millis for different time zones`() {
        val schedule = FavoriteSchedule.defaultEnabled()
        // 2026-12-27 22:00 UTC is 2026-12-28 07:00 KST, so both zones target 2026-12-28 09:00 local time.
        val now = epochMillis(2026, 12, 27, 22, 0, zoneId = ZoneOffset.UTC)

        val seoulNext = calculator.calculateNextTriggerEpochMillis(schedule, now, seoulZone)
        val utcNext = calculator.calculateNextTriggerEpochMillis(schedule, now, ZoneOffset.UTC)

        assertNotEquals(seoulNext, utcNext)
        assertEquals(epochMillis(2026, 12, 28, 9, 0, zoneId = seoulZone), seoulNext)
        assertEquals(epochMillis(2026, 12, 28, 9, 0, zoneId = ZoneOffset.UTC), utcNext)
    }

    private fun epochMillis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int = 0,
        millisecond: Int = 0,
        zoneId: ZoneId,
    ): Long =
        ZonedDateTime
            .of(year, month, day, hour, minute, second, millisecond * 1_000_000, zoneId)
            .toInstant()
            .toEpochMilli()
}

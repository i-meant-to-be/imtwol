package com.imeanttobe.wol.domain.validator

import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteScheduleInput
import com.imeanttobe.wol.domain.model.FavoriteScheduleValidationResult
import com.imeanttobe.wol.domain.model.ScheduleValidationError
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek

class FavoriteScheduleValidatorTest {
    private val validator = FavoriteScheduleValidator()

    @Test
    fun `validate returns Valid null when input is null`() {
        assertEquals(FavoriteScheduleValidationResult.Valid(schedule = null), validator.validate(null))
    }

    @Test
    fun `validate rejects hours outside 0 to 23`() {
        listOf(-1, 24, 100).forEach { invalidHour ->
            val result =
                validator.validate(
                    FavoriteScheduleInput(
                        enabled = true,
                        hour = invalidHour,
                        minute = 0,
                        daysOfWeek = setOf(DayOfWeek.MONDAY),
                    ),
                )
            assertEquals(FavoriteScheduleValidationResult.Invalid(ScheduleValidationError.INVALID_HOUR), result)
        }
    }

    @Test
    fun `validate accepts boundary hours 0 and 23`() {
        listOf(0, 23).forEach { hour ->
            val result =
                validator.validate(
                    FavoriteScheduleInput(
                        enabled = true,
                        hour = hour,
                        minute = 30,
                        daysOfWeek = setOf(DayOfWeek.TUESDAY),
                    ),
                )
            assertEquals(
                FavoriteScheduleValidationResult.Valid(
                    FavoriteSchedule(
                        enabled = true,
                        hour = hour,
                        minute = 30,
                        daysOfWeek = setOf(DayOfWeek.TUESDAY),
                    ),
                ),
                result,
            )
        }
    }

    @Test
    fun `validate rejects minutes outside 0 to 59`() {
        listOf(-1, 60, 99).forEach { invalidMinute ->
            val result =
                validator.validate(
                    FavoriteScheduleInput(
                        enabled = true,
                        hour = 9,
                        minute = invalidMinute,
                        daysOfWeek = setOf(DayOfWeek.WEDNESDAY),
                    ),
                )
            assertEquals(FavoriteScheduleValidationResult.Invalid(ScheduleValidationError.INVALID_MINUTE), result)
        }
    }

    @Test
    fun `validate accepts boundary minutes 0 and 59`() {
        listOf(0, 59).forEach { minute ->
            val result =
                validator.validate(
                    FavoriteScheduleInput(
                        enabled = true,
                        hour = 9,
                        minute = minute,
                        daysOfWeek = setOf(DayOfWeek.THURSDAY),
                    ),
                )
            assertEquals(
                FavoriteScheduleValidationResult.Valid(
                    FavoriteSchedule(
                        enabled = true,
                        hour = 9,
                        minute = minute,
                        daysOfWeek = setOf(DayOfWeek.THURSDAY),
                    ),
                ),
                result,
            )
        }
    }

    @Test
    fun `validate rejects empty daysOfWeek when enabled`() {
        val result =
            validator.validate(
                FavoriteScheduleInput(
                    enabled = true,
                    hour = 9,
                    minute = 0,
                    daysOfWeek = emptySet(),
                ),
            )
        assertEquals(FavoriteScheduleValidationResult.Invalid(ScheduleValidationError.EMPTY_DAYS_OF_WEEK), result)
    }

    @Test
    fun `validate allows disabled schedule with empty or preserved days and time`() {
        val emptyDays =
            FavoriteScheduleInput(
                enabled = false,
                hour = 8,
                minute = 15,
                daysOfWeek = emptySet(),
            )
        assertEquals(
            FavoriteScheduleValidationResult.Valid(
                FavoriteSchedule(
                    enabled = false,
                    hour = 8,
                    minute = 15,
                    daysOfWeek = emptySet(),
                ),
            ),
            validator.validate(emptyDays),
        )

        val preservedDays = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)
        val preserved =
            FavoriteScheduleInput(
                enabled = false,
                hour = 22,
                minute = 45,
                daysOfWeek = preservedDays,
            )
        assertEquals(
            FavoriteScheduleValidationResult.Valid(
                FavoriteSchedule(
                    enabled = false,
                    hour = 22,
                    minute = 45,
                    daysOfWeek = preservedDays,
                ),
            ),
            validator.validate(preserved),
        )
    }
}

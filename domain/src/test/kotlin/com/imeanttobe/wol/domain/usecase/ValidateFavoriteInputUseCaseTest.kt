package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.FavoriteScheduleInput
import com.imeanttobe.wol.domain.model.MacValidationError
import com.imeanttobe.wol.domain.model.ScheduleValidationError
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.validator.FavoriteScheduleValidator
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class ValidateFavoriteInputUseCaseTest {
    private val useCase =
        ValidateFavoriteInputUseCase(
            targetValidator = WolTargetValidator(),
            scheduleValidator = FavoriteScheduleValidator(),
        )

    @Test
    fun returnsValidTargetAndNormalizedScheduleWhenInputsAreValid() {
        val result =
            useCase(
                targetInput =
                    WolTargetInput(
                        macAddress = "aa-bb-cc-dd-ee-ff",
                        host = "192.168.0.10",
                        port = "9",
                        alias = "  Home PC  ",
                    ),
                scheduleInput =
                    FavoriteScheduleInput(
                        enabled = true,
                        hour = 8,
                        minute = 30,
                        daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
                    ),
            )

        assertTrue(result is FavoriteInputValidationResult.Valid)
        val valid = result as FavoriteInputValidationResult.Valid
        assertEquals("AA:BB:CC:DD:EE:FF", valid.targetInput.target.macAddress)
        assertEquals(TargetHost.Ipv4("192.168.0.10"), valid.targetInput.target.host)
        assertEquals(9, valid.targetInput.target.port)
        assertEquals("Home PC", valid.targetInput.alias)
        assertEquals(8, valid.schedule?.hour)
        assertEquals(30, valid.schedule?.minute)
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), valid.schedule?.daysOfWeek)
    }

    @Test
    fun mergesTargetAndScheduleValidationErrors() {
        val result =
            useCase(
                targetInput = WolTargetInput(macAddress = "invalid"),
                scheduleInput =
                    FavoriteScheduleInput(
                        enabled = true,
                        hour = 9,
                        minute = 0,
                        daysOfWeek = emptySet(),
                    ),
            )

        assertTrue(result is FavoriteInputValidationResult.Invalid)
        val errors = (result as FavoriteInputValidationResult.Invalid).errors
        assertEquals(MacValidationError.INVALID_FORMAT, errors.macError)
        assertEquals(ScheduleValidationError.EMPTY_DAYS_OF_WEEK, errors.scheduleError)
    }

    @Test
    fun allowsDisabledScheduleWithEmptyDaysAndNullSchedule() {
        val disabledResult =
            useCase(
                targetInput = WolTargetInput(macAddress = "AA:BB:CC:DD:EE:FF"),
                scheduleInput =
                    FavoriteScheduleInput(
                        enabled = false,
                        hour = 9,
                        minute = 0,
                        daysOfWeek = emptySet(),
                    ),
            )
        assertTrue(disabledResult is FavoriteInputValidationResult.Valid)

        val nullResult =
            useCase(
                targetInput = WolTargetInput(macAddress = "AA:BB:CC:DD:EE:FF"),
                scheduleInput = null,
            )
        assertTrue(nullResult is FavoriteInputValidationResult.Valid)
        assertNull((nullResult as FavoriteInputValidationResult.Valid).schedule)
    }
}

package com.imeanttobe.wol.domain.validator

import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteScheduleInput
import com.imeanttobe.wol.domain.model.FavoriteScheduleValidationResult
import com.imeanttobe.wol.domain.model.ScheduleValidationError
import javax.inject.Inject

class FavoriteScheduleValidator
    @Inject
    constructor() {
        fun validate(input: FavoriteScheduleInput?): FavoriteScheduleValidationResult =
            when {
                input == null -> {
                    FavoriteScheduleValidationResult.Valid(schedule = null)
                }

                input.hour !in FavoriteSchedule.MIN_HOUR..FavoriteSchedule.MAX_HOUR -> {
                    FavoriteScheduleValidationResult.Invalid(ScheduleValidationError.INVALID_HOUR)
                }

                input.minute !in FavoriteSchedule.MIN_MINUTE..FavoriteSchedule.MAX_MINUTE -> {
                    FavoriteScheduleValidationResult.Invalid(ScheduleValidationError.INVALID_MINUTE)
                }

                input.enabled && input.daysOfWeek.isEmpty() -> {
                    FavoriteScheduleValidationResult.Invalid(ScheduleValidationError.EMPTY_DAYS_OF_WEEK)
                }

                else -> {
                    FavoriteScheduleValidationResult.Valid(
                        schedule =
                            FavoriteSchedule(
                                enabled = input.enabled,
                                hour = input.hour,
                                minute = input.minute,
                                daysOfWeek = input.daysOfWeek.toSet(),
                            ),
                    )
                }
            }
    }

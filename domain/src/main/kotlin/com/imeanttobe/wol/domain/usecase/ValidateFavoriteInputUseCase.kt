package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteScheduleInput
import com.imeanttobe.wol.domain.model.ValidatedWolInput
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.validator.FavoriteScheduleValidator
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import javax.inject.Inject

sealed interface FavoriteInputValidationResult {
    data class Valid(
        val targetInput: ValidatedWolInput,
        val schedule: FavoriteSchedule?,
    ) : FavoriteInputValidationResult

    data class Invalid(
        val errors: WolInputErrors,
    ) : FavoriteInputValidationResult
}

class ValidateFavoriteInputUseCase
    @Inject
    constructor(
        private val targetValidator: WolTargetValidator,
        private val scheduleValidator: FavoriteScheduleValidator,
    ) {
        operator fun invoke(
            targetInput: WolTargetInput,
            scheduleInput: FavoriteScheduleInput?,
        ): FavoriteInputValidationResult =
            when (
                val validation =
                    validateFavoriteSaveInput(
                        targetValidator = targetValidator,
                        scheduleValidator = scheduleValidator,
                        targetInput = targetInput,
                        scheduleInput = scheduleInput,
                    )
            ) {
                is FavoriteSaveValidation.Valid -> {
                    FavoriteInputValidationResult.Valid(
                        targetInput = validation.targetInput,
                        schedule = validation.schedule,
                    )
                }

                is FavoriteSaveValidation.Invalid -> {
                    FavoriteInputValidationResult.Invalid(validation.errors)
                }
            }
    }

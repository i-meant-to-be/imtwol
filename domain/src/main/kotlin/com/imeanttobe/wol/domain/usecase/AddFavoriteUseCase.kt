package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteScheduleInput
import com.imeanttobe.wol.domain.model.FavoriteScheduleValidationResult
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.ValidatedWolInput
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.model.WolValidationResult
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import com.imeanttobe.wol.domain.validator.FavoriteScheduleValidator
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import java.util.UUID
import javax.inject.Inject

sealed interface SaveFavoriteResult {
    data class ValidationFailed(
        val errors: WolInputErrors,
    ) : SaveFavoriteResult

    data object ExactAlarmPermissionRequired : SaveFavoriteResult

    data class Saved(
        val favorite: Favorite,
    ) : SaveFavoriteResult

    data class Failed(
        val error: StorageWriteError,
    ) : SaveFavoriteResult
}

internal sealed interface FavoriteSaveValidation {
    data class Valid(
        val targetInput: ValidatedWolInput,
        val schedule: FavoriteSchedule?,
    ) : FavoriteSaveValidation

    data class Invalid(
        val errors: WolInputErrors,
    ) : FavoriteSaveValidation
}

class AddFavoriteUseCase internal constructor(
    private val storageRepository: WolStorageRepository,
    private val validator: WolTargetValidator,
    private val scheduleValidator: FavoriteScheduleValidator,
    private val scheduleScheduler: FavoriteScheduleScheduler,
    private val nowEpochMillis: () -> Long = System::currentTimeMillis,
    private val generateId: () -> String = { UUID.randomUUID().toString() },
) {
    @Inject
    constructor(
        storageRepository: WolStorageRepository,
        validator: WolTargetValidator,
        scheduleValidator: FavoriteScheduleValidator,
        scheduleScheduler: FavoriteScheduleScheduler,
    ) : this(
        storageRepository = storageRepository,
        validator = validator,
        scheduleValidator = scheduleValidator,
        scheduleScheduler = scheduleScheduler,
        nowEpochMillis = System::currentTimeMillis,
        generateId = { UUID.randomUUID().toString() },
    )

    suspend operator fun invoke(
        input: WolTargetInput,
        scheduleInput: FavoriteScheduleInput? = null,
    ): SaveFavoriteResult {
        val validation =
            validateFavoriteSaveInput(
                targetValidator = validator,
                scheduleValidator = scheduleValidator,
                targetInput = input,
                scheduleInput = scheduleInput,
            )
        if (validation is FavoriteSaveValidation.Invalid) {
            return SaveFavoriteResult.ValidationFailed(validation.errors)
        }
        val validated = validation as FavoriteSaveValidation.Valid
        if (validated.schedule?.enabled == true && !scheduleScheduler.canScheduleExactAlarms()) {
            return SaveFavoriteResult.ExactAlarmPermissionRequired
        }

        val result =
            storageRepository.updateSnapshot { current ->
                AppSnapshotMutations.upsertFavorite(
                    current = current,
                    target = validated.targetInput.target,
                    alias = validated.targetInput.alias,
                    keepExistingAliasWhenBlank = false,
                    context =
                        SnapshotMutationContext(
                            nowEpochMillis = nowEpochMillis(),
                            generateId = generateId,
                        ),
                    schedulePolicy = FavoriteScheduleUpsertPolicy.Overwrite(validated.schedule),
                )
            }
        if (result is StorageWriteResult.Success) {
            syncSavedFavoriteSchedule(scheduleScheduler, result.value)
        }
        return result.toSaveFavoriteResult()
    }
}

internal fun validateFavoriteSaveInput(
    targetValidator: WolTargetValidator,
    scheduleValidator: FavoriteScheduleValidator,
    targetInput: WolTargetInput,
    scheduleInput: FavoriteScheduleInput?,
): FavoriteSaveValidation {
    val targetValidation = targetValidator.validate(targetInput)
    val scheduleValidation = scheduleValidator.validate(scheduleInput)
    val baseErrors = (targetValidation as? WolValidationResult.Invalid)?.errors ?: WolInputErrors()
    val scheduleError = (scheduleValidation as? FavoriteScheduleValidationResult.Invalid)?.error
    val mergedErrors = baseErrors.copy(scheduleError = scheduleError)

    return if (mergedErrors.hasError) {
        FavoriteSaveValidation.Invalid(mergedErrors)
    } else {
        FavoriteSaveValidation.Valid(
            targetInput = (targetValidation as WolValidationResult.Valid).input,
            schedule = (scheduleValidation as FavoriteScheduleValidationResult.Valid).schedule,
        )
    }
}

internal suspend fun syncSavedFavoriteSchedule(
    scheduler: FavoriteScheduleScheduler,
    favorite: Favorite,
) {
    if (favorite.schedule?.enabled == true) {
        if (scheduler.canScheduleExactAlarms()) {
            scheduler.schedule(favorite)
        }
    } else {
        scheduler.cancel(favorite.id)
    }
}

internal fun StorageWriteResult<Favorite>.toSaveFavoriteResult(): SaveFavoriteResult =
    when (this) {
        is StorageWriteResult.Success -> SaveFavoriteResult.Saved(value)
        is StorageWriteResult.Failure -> SaveFavoriteResult.Failed(error)
    }

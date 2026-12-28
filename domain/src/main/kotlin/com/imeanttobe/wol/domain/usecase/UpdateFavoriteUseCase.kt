package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.FavoriteScheduleUpdate
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.model.WolValidationResult
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import com.imeanttobe.wol.domain.validator.FavoriteScheduleValidator
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import javax.inject.Inject

class UpdateFavoriteUseCase internal constructor(
    private val storageRepository: WolStorageRepository,
    private val validator: WolTargetValidator,
    private val scheduleValidator: FavoriteScheduleValidator,
    private val scheduleScheduler: FavoriteScheduleScheduler,
    private val nowEpochMillis: () -> Long = System::currentTimeMillis,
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
    )

    suspend operator fun invoke(
        favoriteId: String,
        input: WolTargetInput,
        scheduleUpdate: FavoriteScheduleUpdate = FavoriteScheduleUpdate.PreserveExisting,
    ): SaveFavoriteResult =
        when (scheduleUpdate) {
            FavoriteScheduleUpdate.PreserveExisting -> {
                updatePreservingSchedule(favoriteId = favoriteId, input = input)
            }

            is FavoriteScheduleUpdate.Overwrite -> {
                updateReplacingSchedule(
                    favoriteId = favoriteId,
                    input = input,
                    scheduleUpdate = scheduleUpdate,
                )
            }
        }

    private suspend fun updatePreservingSchedule(
        favoriteId: String,
        input: WolTargetInput,
    ): SaveFavoriteResult {
        val targetValidation = validator.validate(input)
        if (targetValidation is WolValidationResult.Invalid) {
            return SaveFavoriteResult.ValidationFailed(targetValidation.errors)
        }
        val validatedTarget = (targetValidation as WolValidationResult.Valid).input

        val result =
            storageRepository.updateSnapshot { current ->
                AppSnapshotMutations.updateFavorite(
                    current = current,
                    favoriteId = favoriteId,
                    target = validatedTarget.target,
                    alias = validatedTarget.alias,
                    nowEpochMillis = nowEpochMillis(),
                    schedulePolicy = FavoriteScheduleUpsertPolicy.PreserveExisting,
                )
            }
        return result.toSaveFavoriteResult()
    }

    private suspend fun updateReplacingSchedule(
        favoriteId: String,
        input: WolTargetInput,
        scheduleUpdate: FavoriteScheduleUpdate.Overwrite,
    ): SaveFavoriteResult {
        val validation =
            validateFavoriteSaveInput(
                targetValidator = validator,
                scheduleValidator = scheduleValidator,
                targetInput = input,
                scheduleInput = scheduleUpdate.input,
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
                AppSnapshotMutations.updateFavorite(
                    current = current,
                    favoriteId = favoriteId,
                    target = validated.targetInput.target,
                    alias = validated.targetInput.alias,
                    nowEpochMillis = nowEpochMillis(),
                    schedulePolicy = FavoriteScheduleUpsertPolicy.Overwrite(validated.schedule),
                )
            }
        if (result is StorageWriteResult.Success) {
            syncSavedFavoriteSchedule(scheduleScheduler, result.value)
        }
        return result.toSaveFavoriteResult()
    }
}

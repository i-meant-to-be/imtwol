package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.model.WolValidationResult
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import javax.inject.Inject

class UpdateFavoriteUseCase internal constructor(
    private val storageRepository: WolStorageRepository,
    private val validator: WolTargetValidator,
    private val nowEpochMillis: () -> Long,
) {
    @Inject
    constructor(
        storageRepository: WolStorageRepository,
        validator: WolTargetValidator,
    ) : this(
        storageRepository = storageRepository,
        validator = validator,
        nowEpochMillis = System::currentTimeMillis,
    )

    suspend operator fun invoke(
        favoriteId: String,
        input: WolTargetInput,
    ): SaveFavoriteResult {
        val validation = validator.validate(input)
        if (validation is WolValidationResult.Invalid) {
            return SaveFavoriteResult.ValidationFailed(validation.errors)
        }
        val validated = (validation as WolValidationResult.Valid).input

        val result =
            storageRepository.updateSnapshot { current ->
                AppSnapshotMutations.updateFavorite(
                    current = current,
                    favoriteId = favoriteId,
                    target = validated.target,
                    alias = validated.alias,
                    nowEpochMillis = nowEpochMillis(),
                )
            }
        return result.toSaveFavoriteResult()
    }
}

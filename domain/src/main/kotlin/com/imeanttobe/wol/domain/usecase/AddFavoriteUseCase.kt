package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.model.WolValidationResult
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import java.util.UUID
import javax.inject.Inject

sealed interface SaveFavoriteResult {
    data class ValidationFailed(
        val errors: WolInputErrors,
    ) : SaveFavoriteResult

    data class Saved(
        val favorite: Favorite,
    ) : SaveFavoriteResult

    data class Failed(
        val error: StorageWriteError,
    ) : SaveFavoriteResult
}

class AddFavoriteUseCase internal constructor(
    private val storageRepository: WolStorageRepository,
    private val validator: WolTargetValidator,
    private val nowEpochMillis: () -> Long,
    private val generateId: () -> String,
) {
    @Inject
    constructor(
        storageRepository: WolStorageRepository,
        validator: WolTargetValidator,
    ) : this(
        storageRepository = storageRepository,
        validator = validator,
        nowEpochMillis = System::currentTimeMillis,
        generateId = { UUID.randomUUID().toString() },
    )

    suspend operator fun invoke(input: WolTargetInput): SaveFavoriteResult {
        val validation = validator.validate(input)
        if (validation is WolValidationResult.Invalid) {
            return SaveFavoriteResult.ValidationFailed(validation.errors)
        }
        val validated = (validation as WolValidationResult.Valid).input

        val result =
            storageRepository.updateSnapshot { current ->
                AppSnapshotMutations.upsertFavorite(
                    current = current,
                    target = validated.target,
                    alias = validated.alias,
                    keepExistingAliasWhenBlank = false,
                    context =
                        SnapshotMutationContext(
                            nowEpochMillis = nowEpochMillis(),
                            generateId = generateId,
                        ),
                )
            }
        return result.toSaveFavoriteResult()
    }
}

internal fun StorageWriteResult<Favorite>.toSaveFavoriteResult(): SaveFavoriteResult =
    when (this) {
        is StorageWriteResult.Success -> SaveFavoriteResult.Saved(value)
        is StorageWriteResult.Failure -> SaveFavoriteResult.Failed(error)
    }

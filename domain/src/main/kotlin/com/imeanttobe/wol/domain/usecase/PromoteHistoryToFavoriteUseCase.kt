package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.SendHistory
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import java.util.UUID
import javax.inject.Inject

class PromoteHistoryToFavoriteUseCase internal constructor(
    private val storageRepository: WolStorageRepository,
    private val nowEpochMillis: () -> Long,
    private val generateId: () -> String,
) {
    @Inject
    constructor(storageRepository: WolStorageRepository) : this(
        storageRepository = storageRepository,
        nowEpochMillis = System::currentTimeMillis,
        generateId = { UUID.randomUUID().toString() },
    )

    suspend operator fun invoke(history: SendHistory): StorageWriteResult<Favorite> =
        storageRepository.updateSnapshot { current ->
            AppSnapshotMutations.upsertFavorite(
                current = current,
                target = history.target,
                alias = history.alias,
                keepExistingAliasWhenBlank = true,
                context =
                    SnapshotMutationContext(
                        nowEpochMillis = nowEpochMillis(),
                        generateId = generateId,
                    ),
            )
        }
}

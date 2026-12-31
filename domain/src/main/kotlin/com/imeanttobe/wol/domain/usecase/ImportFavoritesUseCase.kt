package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.BackupFavoriteEntry
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteBackupReadResult
import com.imeanttobe.wol.domain.model.FavoriteImportResult
import com.imeanttobe.wol.domain.model.FavoriteImportSummary
import com.imeanttobe.wol.domain.model.FavoriteTransferError
import com.imeanttobe.wol.domain.model.SnapshotMutation
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageReadResult
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.ValidatedWolInput
import com.imeanttobe.wol.domain.model.WolValidationResult
import com.imeanttobe.wol.domain.model.sortedByOrder
import com.imeanttobe.wol.domain.repository.FavoriteBackupRepository
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import java.util.UUID
import javax.inject.Inject

class ImportFavoritesUseCase internal constructor(
    private val storageRepository: WolStorageRepository,
    private val backupRepository: FavoriteBackupRepository,
    private val validator: WolTargetValidator,
    private val nowEpochMillis: () -> Long,
    private val generateId: () -> String,
) {
    @Inject
    constructor(
        storageRepository: WolStorageRepository,
        backupRepository: FavoriteBackupRepository,
        validator: WolTargetValidator,
    ) : this(
        storageRepository = storageRepository,
        backupRepository = backupRepository,
        validator = validator,
        nowEpochMillis = System::currentTimeMillis,
        generateId = { UUID.randomUUID().toString() },
    )

    suspend operator fun invoke(documentUri: String): FavoriteImportResult {
        if (storageRepository.storageMode.value == StorageMode.TEMPORARY) {
            return FavoriteImportResult.Failure(FavoriteTransferError.BlockedInTemporaryMode)
        }

        val entries =
            when (val readResult = backupRepository.readFavorites(documentUri)) {
                is FavoriteBackupReadResult.Success -> readResult.entries
                is FavoriteBackupReadResult.Failure -> return FavoriteImportResult.Failure(readResult.error)
            }

        val context =
            SnapshotMutationContext(
                nowEpochMillis = nowEpochMillis(),
                generateId = generateId,
            )

        val currentSnapshot =
            when (val readResult = storageRepository.readSnapshot()) {
                is StorageReadResult.Success -> readResult.snapshot

                is StorageReadResult.Corrupted,
                is StorageReadResult.IoFailure,
                -> return FavoriteImportResult.Failure(FavoriteTransferError.StorageIoFailure)
            }

        val preflightBatch =
            collectImportedFavorites(
                existingFavorites = currentSnapshot.favorites,
                entries = entries,
                context = context.copy(generateId = { "" }),
            )
        if (preflightBatch.addedFavorites.isEmpty()) {
            return FavoriteImportResult.Success(preflightBatch.summary)
        }

        return when (
            val writeResult =
                storageRepository.updateSnapshot { current ->
                    mergeImportedFavorites(current, entries, context)
                }
        ) {
            is StorageWriteResult.Success -> {
                FavoriteImportResult.Success(writeResult.value)
            }

            is StorageWriteResult.Failure -> {
                FavoriteImportResult.Failure(writeResult.error.toFavoriteTransferError())
            }
        }
    }

    private fun mergeImportedFavorites(
        current: AppSnapshot,
        entries: List<BackupFavoriteEntry>,
        context: SnapshotMutationContext,
    ): SnapshotMutation.Commit<FavoriteImportSummary> {
        val batch = collectImportedFavorites(current.favorites, entries, context)
        if (batch.addedFavorites.isEmpty()) {
            return SnapshotMutation.Commit(newSnapshot = current, result = batch.summary)
        }

        val nextFavorites = current.favorites + batch.addedFavorites
        val preferredSelectedId =
            if (current.favorites.isEmpty()) {
                batch.addedFavorites.first().id
            } else {
                current.selectedFavoriteId
            }
        val nextSelectedId =
            resolveSelectedFavoriteId(
                favorites = nextFavorites,
                preferredId = preferredSelectedId,
                current = current,
            )

        return SnapshotMutation.Commit(
            newSnapshot =
                current.copy(
                    favorites = nextFavorites,
                    selectedFavoriteId = nextSelectedId,
                ),
            result = batch.summary,
        )
    }

    private fun collectImportedFavorites(
        existingFavorites: List<Favorite>,
        entries: List<BackupFavoriteEntry>,
        context: SnapshotMutationContext,
    ): ImportedFavoriteBatch {
        val knownTargets = existingFavorites.mapTo(mutableSetOf()) { it.target }
        val addedFavorites = mutableListOf<Favorite>()
        var duplicateCount = 0
        var invalidCount = 0
        var limitSkippedCount = 0
        var hasDisabledImportedSchedule = false

        entries.forEach { entry ->
            val parsed = entry as? BackupFavoriteEntry.Parsed
            val validated = parsed?.let { validateEntry(it) }
            when {
                parsed == null || validated == null -> {
                    invalidCount += 1
                }

                validated.target in knownTargets -> {
                    duplicateCount += 1
                }

                existingFavorites.size + addedFavorites.size >= AppSnapshot.MAX_FAVORITES -> {
                    limitSkippedCount += 1
                }

                else -> {
                    val schedule = parsed.schedule
                    if (schedule?.enabled == true) hasDisabledImportedSchedule = true
                    knownTargets.add(validated.target)
                    addedFavorites +=
                        Favorite(
                            id = context.generateId(),
                            target = validated.target,
                            alias = validator.normalizeImportedAlias(validated.alias),
                            createdAtEpochMillis = context.nowEpochMillis,
                            updatedAtEpochMillis = context.nowEpochMillis,
                            lastUsedAtEpochMillis = null,
                            schedule = schedule?.copy(enabled = false),
                        )
                }
            }
        }

        return ImportedFavoriteBatch(
            addedFavorites = addedFavorites,
            summary =
                FavoriteImportSummary(
                    totalEntryCount = entries.size,
                    addedCount = addedFavorites.size,
                    duplicateCount = duplicateCount,
                    invalidCount = invalidCount,
                    limitSkippedCount = limitSkippedCount,
                    hasDisabledImportedSchedule = hasDisabledImportedSchedule,
                ),
        )
    }

    private fun validateEntry(entry: BackupFavoriteEntry.Parsed): ValidatedWolInput? =
        (validator.validate(entry.input) as? WolValidationResult.Valid)?.input

    private fun resolveSelectedFavoriteId(
        favorites: List<Favorite>,
        preferredId: String?,
        current: AppSnapshot,
    ): String? {
        if (favorites.isEmpty()) {
            return null
        }
        if (preferredId != null && favorites.any { it.id == preferredId }) {
            return preferredId
        }
        return favorites.sortedByOrder(current.favoriteSortOrder).first().id
    }

    private data class ImportedFavoriteBatch(
        val addedFavorites: List<Favorite>,
        val summary: FavoriteImportSummary,
    )
}

private fun StorageWriteError.toFavoriteTransferError(): FavoriteTransferError =
    when (this) {
        StorageWriteError.BlockedInTemporaryMode -> FavoriteTransferError.BlockedInTemporaryMode

        StorageWriteError.FavoriteLimitExceeded,
        StorageWriteError.DuplicateFavoriteTarget,
        StorageWriteError.FavoriteNotFound,
        is StorageWriteError.StorageIoFailure,
        -> FavoriteTransferError.StorageIoFailure
    }

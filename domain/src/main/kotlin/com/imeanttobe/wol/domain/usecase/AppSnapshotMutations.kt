package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.DeletedFavorite
import com.imeanttobe.wol.domain.model.DeletedHistory
import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.FavoriteSortOrder
import com.imeanttobe.wol.domain.model.SendHistory
import com.imeanttobe.wol.domain.model.SnapshotMutation
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.model.sortedByOrder

internal data class SendRecordOutcome(
    val savedFavorite: Favorite?,
    val favoriteSaveError: StorageWriteError?,
)

internal data class SnapshotMutationContext(
    val nowEpochMillis: Long,
    val generateId: () -> String,
)

internal sealed interface FavoriteScheduleUpsertPolicy {
    data object PreserveExisting : FavoriteScheduleUpsertPolicy

    data class Overwrite(
        val schedule: FavoriteSchedule?,
    ) : FavoriteScheduleUpsertPolicy
}

private data class SendFavoriteResolution(
    val favorites: List<Favorite>,
    val selectedFavoriteId: String?,
    val outcome: SendRecordOutcome,
)

internal object AppSnapshotMutations {
    private fun resolveSelectedFavoriteId(
        favorites: List<Favorite>,
        preferredId: String?,
        sortOrder: FavoriteSortOrder,
    ): String? {
        if (favorites.isEmpty()) {
            return null
        }
        if (preferredId != null && favorites.any { it.id == preferredId }) {
            return preferredId
        }
        return favorites.sortedByOrder(sortOrder).first().id
    }

    fun recordSendSuccess(
        current: AppSnapshot,
        target: WolTarget,
        alias: String,
        saveToFavorite: Boolean,
        context: SnapshotMutationContext,
    ): SnapshotMutation.Commit<SendRecordOutcome> {
        val existingHistory = current.histories.firstOrNull { it.target == target }
        val mergedAlias = alias.ifBlank { existingHistory?.alias.orEmpty() }
        val mergedHistory =
            existingHistory?.copy(
                alias = mergedAlias,
                sentAtEpochMillis = context.nowEpochMillis,
            ) ?: SendHistory(
                id = context.generateId(),
                target = target,
                alias = mergedAlias,
                sentAtEpochMillis = context.nowEpochMillis,
            )
        val nextHistories = upsertAndSortHistories(current.histories, mergedHistory)
        val favoriteResolution =
            resolveSendFavoriteUpdate(
                current = current,
                target = target,
                alias = alias,
                saveToFavorite = saveToFavorite,
                context = context,
            )

        return SnapshotMutation.Commit(
            newSnapshot =
                current.copy(
                    favorites = favoriteResolution.favorites,
                    histories = nextHistories,
                    selectedFavoriteId = favoriteResolution.selectedFavoriteId,
                ),
            result = favoriteResolution.outcome,
        )
    }

    private fun resolveSendFavoriteUpdate(
        current: AppSnapshot,
        target: WolTarget,
        alias: String,
        saveToFavorite: Boolean,
        context: SnapshotMutationContext,
    ): SendFavoriteResolution {
        val existingFavorite = current.favorites.firstOrNull { it.target == target }
        return if (saveToFavorite) {
            saveFavoriteOnSend(
                current = current,
                existingFavorite = existingFavorite,
                target = target,
                alias = alias,
                context = context,
            )
        } else {
            touchExistingFavoriteLastUsed(
                current = current,
                existingFavorite = existingFavorite,
                nowEpochMillis = context.nowEpochMillis,
            )
        }
    }

    private fun touchExistingFavoriteLastUsed(
        current: AppSnapshot,
        existingFavorite: Favorite?,
        nowEpochMillis: Long,
    ): SendFavoriteResolution {
        val nextFavorites =
            if (existingFavorite != null) {
                current.favorites.map {
                    if (it.id == existingFavorite.id) {
                        it.copy(lastUsedAtEpochMillis = nowEpochMillis)
                    } else {
                        it
                    }
                }
            } else {
                current.favorites
            }
        return SendFavoriteResolution(
            favorites = nextFavorites,
            selectedFavoriteId =
                resolveSelectedFavoriteId(
                    favorites = nextFavorites,
                    preferredId = current.selectedFavoriteId,
                    sortOrder = current.favoriteSortOrder,
                ),
            outcome = SendRecordOutcome(savedFavorite = null, favoriteSaveError = null),
        )
    }

    private fun saveFavoriteOnSend(
        current: AppSnapshot,
        existingFavorite: Favorite?,
        target: WolTarget,
        alias: String,
        context: SnapshotMutationContext,
    ): SendFavoriteResolution {
        if (existingFavorite != null) {
            val updated =
                existingFavorite.copy(
                    alias = alias.ifBlank { existingFavorite.alias },
                    updatedAtEpochMillis = context.nowEpochMillis,
                    lastUsedAtEpochMillis = context.nowEpochMillis,
                )
            return SendFavoriteResolution(
                favorites = current.favorites.map { if (it.id == existingFavorite.id) updated else it },
                selectedFavoriteId = updated.id,
                outcome = SendRecordOutcome(savedFavorite = updated, favoriteSaveError = null),
            )
        }

        if (current.favorites.size >= AppSnapshot.MAX_FAVORITES) {
            return SendFavoriteResolution(
                favorites = current.favorites,
                selectedFavoriteId =
                    resolveSelectedFavoriteId(
                        favorites = current.favorites,
                        preferredId = current.selectedFavoriteId,
                        sortOrder = current.favoriteSortOrder,
                    ),
                outcome =
                    SendRecordOutcome(
                        savedFavorite = null,
                        favoriteSaveError = StorageWriteError.FavoriteLimitExceeded,
                    ),
            )
        }

        val added =
            Favorite(
                id = context.generateId(),
                target = target,
                alias = alias,
                createdAtEpochMillis = context.nowEpochMillis,
                updatedAtEpochMillis = context.nowEpochMillis,
                lastUsedAtEpochMillis = context.nowEpochMillis,
            )
        return SendFavoriteResolution(
            favorites = current.favorites + added,
            selectedFavoriteId = added.id,
            outcome = SendRecordOutcome(savedFavorite = added, favoriteSaveError = null),
        )
    }

    private fun resolveUpsertSchedule(
        existingSchedule: FavoriteSchedule?,
        schedulePolicy: FavoriteScheduleUpsertPolicy,
    ): FavoriteSchedule? =
        when (schedulePolicy) {
            FavoriteScheduleUpsertPolicy.PreserveExisting -> existingSchedule
            is FavoriteScheduleUpsertPolicy.Overwrite -> schedulePolicy.schedule
        }

    private fun updateExistingFavoriteOnUpsert(
        current: AppSnapshot,
        existing: Favorite,
        alias: String,
        nowEpochMillis: Long,
        schedulePolicy: FavoriteScheduleUpsertPolicy,
    ): SnapshotMutation.Commit<Favorite> {
        val updated =
            existing.copy(
                alias = alias,
                updatedAtEpochMillis = nowEpochMillis,
                schedule = resolveUpsertSchedule(existing.schedule, schedulePolicy),
            )
        val nextFavorites = current.favorites.map { if (it.id == existing.id) updated else it }
        val nextSelectedId =
            resolveSelectedFavoriteId(
                favorites = nextFavorites,
                preferredId = current.selectedFavoriteId,
                sortOrder = current.favoriteSortOrder,
            )
        return SnapshotMutation.Commit(
            newSnapshot =
                current.copy(
                    favorites = nextFavorites,
                    selectedFavoriteId = nextSelectedId,
                ),
            result = updated,
        )
    }

    fun upsertFavorite(
        current: AppSnapshot,
        target: WolTarget,
        alias: String,
        keepExistingAliasWhenBlank: Boolean,
        context: SnapshotMutationContext,
        schedulePolicy: FavoriteScheduleUpsertPolicy = FavoriteScheduleUpsertPolicy.PreserveExisting,
    ): SnapshotMutation<Favorite> {
        val existing = current.favorites.firstOrNull { it.target == target }
        if (existing != null) {
            val nextAlias = if (keepExistingAliasWhenBlank) alias.ifBlank { existing.alias } else alias
            return updateExistingFavoriteOnUpsert(
                current = current,
                existing = existing,
                alias = nextAlias,
                nowEpochMillis = context.nowEpochMillis,
                schedulePolicy = schedulePolicy,
            )
        }

        if (current.favorites.size >= AppSnapshot.MAX_FAVORITES) {
            return SnapshotMutation.Abort(StorageWriteError.FavoriteLimitExceeded)
        }

        val added =
            Favorite(
                id = context.generateId(),
                target = target,
                alias = alias,
                createdAtEpochMillis = context.nowEpochMillis,
                updatedAtEpochMillis = context.nowEpochMillis,
                lastUsedAtEpochMillis = null,
                schedule = resolveUpsertSchedule(existingSchedule = null, schedulePolicy = schedulePolicy),
            )
        val nextFavorites = current.favorites + added
        val nextSelectedId =
            if (current.favorites.isEmpty()) {
                added.id
            } else {
                resolveSelectedFavoriteId(
                    favorites = nextFavorites,
                    preferredId = current.selectedFavoriteId,
                    sortOrder = current.favoriteSortOrder,
                )
            }
        return SnapshotMutation.Commit(
            newSnapshot =
                current.copy(
                    favorites = nextFavorites,
                    selectedFavoriteId = nextSelectedId,
                ),
            result = added,
        )
    }

    fun updateFavorite(
        current: AppSnapshot,
        favoriteId: String,
        target: WolTarget,
        alias: String,
        nowEpochMillis: Long,
        schedulePolicy: FavoriteScheduleUpsertPolicy = FavoriteScheduleUpsertPolicy.PreserveExisting,
    ): SnapshotMutation<Favorite> {
        val existing =
            current.favorites.firstOrNull { it.id == favoriteId }
                ?: return SnapshotMutation.Abort(StorageWriteError.FavoriteNotFound)
        if (current.favorites.any { it.id != favoriteId && it.target == target }) {
            return SnapshotMutation.Abort(StorageWriteError.DuplicateFavoriteTarget)
        }

        val updated =
            existing.copy(
                target = target,
                alias = alias,
                updatedAtEpochMillis = nowEpochMillis,
                schedule = resolveUpsertSchedule(existing.schedule, schedulePolicy),
            )
        val nextFavorites = current.favorites.map { if (it.id == favoriteId) updated else it }
        val nextSelectedId =
            resolveSelectedFavoriteId(
                favorites = nextFavorites,
                preferredId = current.selectedFavoriteId,
                sortOrder = current.favoriteSortOrder,
            )
        return SnapshotMutation.Commit(
            newSnapshot =
                current.copy(
                    favorites = nextFavorites,
                    selectedFavoriteId = nextSelectedId,
                ),
            result = updated,
        )
    }

    fun deleteFavorite(
        current: AppSnapshot,
        favoriteId: String,
    ): SnapshotMutation<DeletedFavorite> {
        val removed =
            current.favorites.firstOrNull { it.id == favoriteId }
                ?: return SnapshotMutation.Abort(StorageWriteError.FavoriteNotFound)
        val remaining = current.favorites.filterNot { it.id == favoriteId }
        val preferred = if (current.selectedFavoriteId == favoriteId) null else current.selectedFavoriteId
        val nextSelectedId =
            resolveSelectedFavoriteId(
                favorites = remaining,
                preferredId = preferred,
                sortOrder = current.favoriteSortOrder,
            )
        return SnapshotMutation.Commit(
            newSnapshot =
                current.copy(
                    favorites = remaining,
                    selectedFavoriteId = nextSelectedId,
                ),
            result =
                DeletedFavorite(
                    favorite = removed,
                    previousSelectedFavoriteId = current.selectedFavoriteId,
                ),
        )
    }

    fun restoreFavorite(
        current: AppSnapshot,
        deleted: DeletedFavorite,
    ): SnapshotMutation<Favorite> {
        val favorite = deleted.favorite
        current.favorites.firstOrNull { it.id == favorite.id }?.let {
            return SnapshotMutation.Commit(current, it)
        }
        if (current.favorites.any { it.target == favorite.target }) {
            return SnapshotMutation.Abort(StorageWriteError.DuplicateFavoriteTarget)
        }
        if (current.favorites.size >= AppSnapshot.MAX_FAVORITES) {
            return SnapshotMutation.Abort(StorageWriteError.FavoriteLimitExceeded)
        }

        val nextFavorites = current.favorites + favorite
        val preferred =
            when {
                deleted.previousSelectedFavoriteId == favorite.id -> favorite.id
                current.selectedFavoriteId == null -> favorite.id
                else -> current.selectedFavoriteId
            }
        val nextSelectedId =
            resolveSelectedFavoriteId(
                favorites = nextFavorites,
                preferredId = preferred,
                sortOrder = current.favoriteSortOrder,
            )
        return SnapshotMutation.Commit(
            newSnapshot =
                current.copy(
                    favorites = nextFavorites,
                    selectedFavoriteId = nextSelectedId,
                ),
            result = favorite,
        )
    }

    fun selectFavorite(
        current: AppSnapshot,
        favoriteId: String,
    ): SnapshotMutation<String> {
        if (current.favorites.none { it.id == favoriteId }) {
            return SnapshotMutation.Abort(StorageWriteError.FavoriteNotFound)
        }
        return SnapshotMutation.Commit(
            newSnapshot = current.copy(selectedFavoriteId = favoriteId),
            result = favoriteId,
        )
    }

    fun updateFavoriteSortOrder(
        current: AppSnapshot,
        sortOrder: FavoriteSortOrder,
    ): SnapshotMutation<FavoriteSortOrder> =
        SnapshotMutation.Commit(
            newSnapshot = current.copy(favoriteSortOrder = sortOrder),
            result = sortOrder,
        )

    fun deleteHistory(
        current: AppSnapshot,
        historyId: String,
    ): SnapshotMutation<DeletedHistory?> {
        val removed =
            current.histories.firstOrNull { it.id == historyId }
                ?: return SnapshotMutation.Commit(current, null)
        return SnapshotMutation.Commit(
            newSnapshot =
                current.copy(
                    histories = current.histories.filterNot { it.id == historyId },
                ),
            result = DeletedHistory(removed),
        )
    }

    fun restoreHistory(
        current: AppSnapshot,
        deleted: DeletedHistory,
    ): SnapshotMutation<SendHistory> {
        val history = deleted.history
        current.histories.firstOrNull { it.id == history.id }?.let {
            return SnapshotMutation.Commit(current, it)
        }

        val existingSameTarget = current.histories.firstOrNull { it.target == history.target }
        val chosen =
            if (existingSameTarget != null &&
                existingSameTarget.sentAtEpochMillis > history.sentAtEpochMillis
            ) {
                existingSameTarget
            } else {
                history
            }
        val nextHistories = upsertAndSortHistories(current.histories, chosen)
        return SnapshotMutation.Commit(
            newSnapshot = current.copy(histories = nextHistories),
            result = chosen,
        )
    }

    fun clearHistories(current: AppSnapshot): SnapshotMutation<Unit> =
        SnapshotMutation.Commit(
            newSnapshot = current.copy(histories = emptyList()),
            result = Unit,
        )

    fun updateThemeMode(
        current: AppSnapshot,
        themeMode: ThemeMode,
    ): SnapshotMutation<ThemeMode> =
        SnapshotMutation.Commit(
            newSnapshot = current.copy(themeMode = themeMode),
            result = themeMode,
        )

    private fun upsertAndSortHistories(
        histories: List<SendHistory>,
        history: SendHistory,
    ): List<SendHistory> =
        (histories.filterNot { it.target == history.target } + history)
            .sortedWith(compareByDescending<SendHistory> { it.sentAtEpochMillis }.thenBy { it.id })
            .take(AppSnapshot.MAX_HISTORIES)
}

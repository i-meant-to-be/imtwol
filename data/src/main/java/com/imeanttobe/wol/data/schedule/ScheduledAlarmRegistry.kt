package com.imeanttobe.wol.data.schedule

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

interface ScheduledAlarmRegistry {
    fun getRegisteredIds(): Set<String>

    fun recordScheduled(favoriteId: String)

    fun remove(favoriteId: String)

    fun replaceAll(favoriteIds: Set<String>)

    fun clear()
}

@Singleton
class SharedPreferencesScheduledAlarmRegistry
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : ScheduledAlarmRegistry {
        private val lock = Any()

        private val preference =
            context.getSharedPreferences(
                PREFERENCES_NAME,
                Context.MODE_PRIVATE,
            )

        override fun getRegisteredIds(): Set<String> =
            preference
                .getStringSet(KEY_REGISTERED_IDS, emptySet<String>())
                .orEmpty()
                .toSet()

        override fun recordScheduled(favoriteId: String) {
            synchronized(lock) {
                replaceAllLocked(getRegisteredIds() + favoriteId)
            }
        }

        override fun remove(favoriteId: String) {
            synchronized(lock) {
                replaceAllLocked(getRegisteredIds() - favoriteId)
            }
        }

        override fun replaceAll(favoriteIds: Set<String>) {
            synchronized(lock) {
                replaceAllLocked(favoriteIds)
            }
        }

        override fun clear() {
            synchronized(lock) {
                clearLocked()
            }
        }

        private fun replaceAllLocked(favoriteIds: Set<String>) {
            if (favoriteIds.isEmpty()) {
                clearLocked()
            } else {
                // Synchronous commit prevents losing registry updates if the OS kills the process right after goAsync().
                preference.edit(commit = true) {
                    putStringSet(
                        KEY_REGISTERED_IDS,
                        favoriteIds.toSet(),
                    )
                }
            }
        }

        private fun clearLocked() {
            preference.edit(commit = true) {
                remove(KEY_REGISTERED_IDS)
            }
        }

        private companion object {
            const val PREFERENCES_NAME = "imtwol_scheduled_alarms"
            const val KEY_REGISTERED_IDS = "registered_ids"
        }
    }

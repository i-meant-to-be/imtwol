package com.imeanttobe.wol

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.usecase.ObserveAppSnapshotUseCase
import com.imeanttobe.wol.domain.usecase.ObserveStorageModeUseCase
import com.imeanttobe.wol.domain.usecase.SyncAppLanguageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MainViewModel
    @Inject
    constructor(
        observeAppSnapshotUseCase: ObserveAppSnapshotUseCase,
        observeStorageModeUseCase: ObserveStorageModeUseCase,
        private val syncAppLanguageUseCase: SyncAppLanguageUseCase,
    ) : ViewModel() {
        val themeMode: StateFlow<ThemeMode> =
            observeAppSnapshotUseCase()
                .map { it.themeMode }
                .distinctUntilChanged()
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = ThemeMode.SYSTEM,
                )

        val isAdsAllowedByApp: StateFlow<Boolean> =
            combine(
                observeAppSnapshotUseCase(),
                observeStorageModeUseCase(),
            ) { snapshot, storageMode ->
                snapshot.isAdEnabled && storageMode == StorageMode.PERSISTENT
            }.distinctUntilChanged()
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = false,
                )

        fun syncAppLanguage() {
            syncAppLanguageUseCase()
        }

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
        }
    }

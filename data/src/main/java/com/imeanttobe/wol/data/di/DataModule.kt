package com.imeanttobe.wol.data.di

import android.content.Context
import androidx.datastore.dataStoreFile
import com.imeanttobe.wol.data.backup.ContentResolverDocumentGateway
import com.imeanttobe.wol.data.backup.DocumentStreamGateway
import com.imeanttobe.wol.data.local.WOL_SNAPSHOT_FILE_NAME
import com.imeanttobe.wol.data.local.WolSnapshotLocalDataSource
import com.imeanttobe.wol.data.locale.AppCompatLocaleGateway
import com.imeanttobe.wol.data.locale.AppLocaleGateway
import com.imeanttobe.wol.data.network.AndroidBroadcastAddressResolver
import com.imeanttobe.wol.data.network.AndroidNetworkMonitor
import com.imeanttobe.wol.data.network.BroadcastAddressResolver
import com.imeanttobe.wol.data.network.NetworkMonitor
import com.imeanttobe.wol.data.repository.AppLanguageRepositoryImpl
import com.imeanttobe.wol.data.repository.FavoriteBackupRepositoryImpl
import com.imeanttobe.wol.data.repository.WolPacketRepositoryImpl
import com.imeanttobe.wol.data.repository.WolStorageRepositoryImpl
import com.imeanttobe.wol.data.schedule.NoOpFavoriteScheduleScheduler
import com.imeanttobe.wol.data.schedule.NoOpScheduleNotificationGateway
import com.imeanttobe.wol.domain.repository.AppLanguageRepository
import com.imeanttobe.wol.domain.repository.FavoriteBackupRepository
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import com.imeanttobe.wol.domain.repository.ScheduleNotificationGateway
import com.imeanttobe.wol.domain.repository.WolPacketRepository
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface DataModule {
    @Binds
    @Singleton
    fun bindNetworkMonitor(impl: AndroidNetworkMonitor): NetworkMonitor

    @Binds
    @Singleton
    fun bindBroadcastAddressResolver(impl: AndroidBroadcastAddressResolver): BroadcastAddressResolver

    @Binds
    @Singleton
    fun bindWolPacketRepository(impl: WolPacketRepositoryImpl): WolPacketRepository

    @Binds
    @Singleton
    fun bindWolStorageRepository(impl: WolStorageRepositoryImpl): WolStorageRepository

    @Binds
    @Singleton
    fun bindAppLocaleGateway(impl: AppCompatLocaleGateway): AppLocaleGateway

    @Binds
    @Singleton
    fun bindAppLanguageRepository(impl: AppLanguageRepositoryImpl): AppLanguageRepository

    @Binds
    @Singleton
    fun bindDocumentStreamGateway(impl: ContentResolverDocumentGateway): DocumentStreamGateway

    @Binds
    @Singleton
    fun bindFavoriteBackupRepository(impl: FavoriteBackupRepositoryImpl): FavoriteBackupRepository

    @Binds
    @Singleton
    fun bindFavoriteScheduleScheduler(impl: NoOpFavoriteScheduleScheduler): FavoriteScheduleScheduler

    @Binds
    @Singleton
    fun bindScheduleNotificationGateway(impl: NoOpScheduleNotificationGateway): ScheduleNotificationGateway

    companion object {
        @Provides
        @Singleton
        fun provideWolSnapshotLocalDataSource(
            @ApplicationContext context: Context,
        ): WolSnapshotLocalDataSource =
            WolSnapshotLocalDataSource.create(
                snapshotFile = context.dataStoreFile(WOL_SNAPSHOT_FILE_NAME),
            )
    }
}

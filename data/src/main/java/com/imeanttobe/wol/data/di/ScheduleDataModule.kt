package com.imeanttobe.wol.data.di

import com.imeanttobe.wol.data.schedule.AlarmManagerFavoriteScheduleScheduler
import com.imeanttobe.wol.data.schedule.AndroidAlarmManagerGateway
import com.imeanttobe.wol.data.schedule.NoOpScheduleNotificationGateway
import com.imeanttobe.wol.data.schedule.ScheduledAlarmPlatformGateway
import com.imeanttobe.wol.data.schedule.ScheduledAlarmRegistry
import com.imeanttobe.wol.data.schedule.SharedPreferencesScheduledAlarmRegistry
import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import com.imeanttobe.wol.domain.repository.ScheduleNotificationGateway
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface ScheduleDataModule {
    @Binds
    @Singleton
    fun bindFavoriteScheduleScheduler(impl: AlarmManagerFavoriteScheduleScheduler): FavoriteScheduleScheduler

    @Binds
    @Singleton
    fun bindScheduledAlarmRegistry(impl: SharedPreferencesScheduledAlarmRegistry): ScheduledAlarmRegistry

    @Binds
    @Singleton
    fun bindScheduledAlarmPlatformGateway(impl: AndroidAlarmManagerGateway): ScheduledAlarmPlatformGateway

    @Binds
    @Singleton
    fun bindScheduleNotificationGateway(impl: NoOpScheduleNotificationGateway): ScheduleNotificationGateway
}

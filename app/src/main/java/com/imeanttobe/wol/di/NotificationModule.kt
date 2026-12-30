package com.imeanttobe.wol.di

import com.imeanttobe.wol.domain.repository.ScheduleNotificationGateway
import com.imeanttobe.wol.notification.AndroidScheduleNotificationGateway
import com.imeanttobe.wol.notification.AndroidScheduledWolNotificationPlatformGateway
import com.imeanttobe.wol.notification.ScheduledWolNotificationPlatformGateway
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface NotificationModule {
    @Binds
    @Singleton
    fun bindScheduledWolNotificationPlatformGateway(
        impl: AndroidScheduledWolNotificationPlatformGateway,
    ): ScheduledWolNotificationPlatformGateway

    @Binds
    @Singleton
    fun bindScheduleNotificationGateway(impl: AndroidScheduleNotificationGateway): ScheduleNotificationGateway
}

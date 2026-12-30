package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.repository.FavoriteScheduleScheduler
import javax.inject.Inject

class CanScheduleExactAlarmsUseCase
    @Inject
    constructor(
        private val scheduleScheduler: FavoriteScheduleScheduler,
    ) {
        operator fun invoke(): Boolean = scheduleScheduler.canScheduleExactAlarms()
    }

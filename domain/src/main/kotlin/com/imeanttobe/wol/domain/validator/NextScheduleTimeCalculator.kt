package com.imeanttobe.wol.domain.validator

import com.imeanttobe.wol.domain.model.FavoriteSchedule
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

class NextScheduleTimeCalculator
    @Inject
    constructor() {
        fun calculateNextTriggerEpochMillis(
            schedule: FavoriteSchedule,
            nowEpochMillis: Long,
            zoneId: ZoneId = ZoneId.systemDefault(),
        ): Long? {
            if (!schedule.enabled || schedule.daysOfWeek.isEmpty()) {
                return null
            }

            val nowZoned = Instant.ofEpochMilli(nowEpochMillis).atZone(zoneId)
            val targetTime = LocalTime.of(schedule.hour, schedule.minute)
            val today = nowZoned.toLocalDate()

            for (dayOffset in 0L..DAYS_IN_WEEK) {
                val candidateDate = today.plusDays(dayOffset)
                if (candidateDate.dayOfWeek !in schedule.daysOfWeek) {
                    continue
                }
                // ZonedDateTime.of resolves spring-forward gaps forward and fall-back overlaps to the earlier offset,
                // avoiding duplicate firings when local time repeats.
                val candidateEpochMillis =
                    ZonedDateTime
                        .of(candidateDate, targetTime, zoneId)
                        .toInstant()
                        .toEpochMilli()
                if (candidateEpochMillis > nowEpochMillis) {
                    return candidateEpochMillis
                }
            }

            return null
        }

        private companion object {
            const val DAYS_IN_WEEK = 7L
        }
    }

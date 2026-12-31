package com.imeanttobe.wol.feature.common

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.feature.R
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ScheduleDayLabels(
    val everyDay: String,
    val weekdays: String,
    val weekends: String,
    val shortDayLabel: (DayOfWeek) -> String,
)

object FavoriteScheduleFormatter {
    private val WEEKDAYS: Set<DayOfWeek> =
        setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
        )

    private val WEEKENDS: Set<DayOfWeek> =
        setOf(
            DayOfWeek.SATURDAY,
            DayOfWeek.SUNDAY,
        )

    fun formatTime(
        hour: Int,
        minute: Int,
        is24HourFormat: Boolean,
        locale: Locale,
    ): String {
        val safeHour = hour.coerceIn(FavoriteSchedule.MIN_HOUR, FavoriteSchedule.MAX_HOUR)
        val safeMinute = minute.coerceIn(FavoriteSchedule.MIN_MINUTE, FavoriteSchedule.MAX_MINUTE)
        val pattern =
            when {
                is24HourFormat -> "HH:mm"
                locale.language == Locale.KOREAN.language -> "a h:mm"
                else -> "h:mm a"
            }
        val formatter = DateTimeFormatter.ofPattern(pattern, locale)
        return LocalTime.of(safeHour, safeMinute).format(formatter)
    }

    @Composable
    @ReadOnlyComposable
    fun formatTime(
        hour: Int,
        minute: Int,
        is24HourFormat: Boolean,
    ): String =
        formatTime(
            hour = hour,
            minute = minute,
            is24HourFormat = is24HourFormat,
            locale = LocalLocale.current.platformLocale,
        )

    fun formatDays(
        daysOfWeek: Set<DayOfWeek>,
        labels: ScheduleDayLabels,
    ): String =
        when (daysOfWeek) {
            FavoriteSchedule.ALL_DAYS -> labels.everyDay
            WEEKDAYS -> labels.weekdays
            WEEKENDS -> labels.weekends
            else -> DayOfWeek.entries.filter { it in daysOfWeek }.joinToString(", ", transform = labels.shortDayLabel)
        }

    fun formatSummary(
        schedule: FavoriteSchedule,
        is24HourFormat: Boolean,
        locale: Locale,
        summaryFormat: String,
        labels: ScheduleDayLabels,
    ): String {
        val formattedTime =
            formatTime(
                hour = schedule.hour,
                minute = schedule.minute,
                is24HourFormat = is24HourFormat,
                locale = locale,
            )
        val formattedDays = formatDays(daysOfWeek = schedule.daysOfWeek, labels = labels)
        return String.format(locale, summaryFormat, formattedTime, formattedDays)
    }

    @Composable
    @ReadOnlyComposable
    fun formatSummary(
        schedule: FavoriteSchedule,
        is24HourFormat: Boolean,
    ): String {
        val locale = LocalLocale.current.platformLocale
        val summaryFormat = stringResource(id = R.string.favorite_schedule_summary_format)
        val everyDayLabel = stringResource(id = R.string.schedule_days_every_day)
        val weekdaysLabel = stringResource(id = R.string.schedule_days_weekdays)
        val weekendsLabel = stringResource(id = R.string.schedule_days_weekends)
        val shortLabels =
            DayOfWeek.entries.associateWith { day ->
                stringResource(id = dayShortLabelResId(day))
            }
        return formatSummary(
            schedule = schedule,
            is24HourFormat = is24HourFormat,
            locale = locale,
            summaryFormat = summaryFormat,
            labels =
                ScheduleDayLabels(
                    everyDay = everyDayLabel,
                    weekdays = weekdaysLabel,
                    weekends = weekendsLabel,
                    shortDayLabel = { day -> shortLabels.getValue(day) },
                ),
        )
    }

    @StringRes
    fun dayChipLabelResId(day: DayOfWeek): Int =
        when (day) {
            DayOfWeek.MONDAY -> R.string.schedule_day_mon_chip
            DayOfWeek.TUESDAY -> R.string.schedule_day_tue_chip
            DayOfWeek.WEDNESDAY -> R.string.schedule_day_wed_chip
            DayOfWeek.THURSDAY -> R.string.schedule_day_thu_chip
            DayOfWeek.FRIDAY -> R.string.schedule_day_fri_chip
            DayOfWeek.SATURDAY -> R.string.schedule_day_sat_chip
            DayOfWeek.SUNDAY -> R.string.schedule_day_sun_chip
        }

    @StringRes
    fun dayShortLabelResId(day: DayOfWeek): Int =
        when (day) {
            DayOfWeek.MONDAY -> R.string.schedule_day_mon_short
            DayOfWeek.TUESDAY -> R.string.schedule_day_tue_short
            DayOfWeek.WEDNESDAY -> R.string.schedule_day_wed_short
            DayOfWeek.THURSDAY -> R.string.schedule_day_thu_short
            DayOfWeek.FRIDAY -> R.string.schedule_day_fri_short
            DayOfWeek.SATURDAY -> R.string.schedule_day_sat_short
            DayOfWeek.SUNDAY -> R.string.schedule_day_sun_short
        }

    @StringRes
    fun dayFullNameResId(day: DayOfWeek): Int =
        when (day) {
            DayOfWeek.MONDAY -> R.string.schedule_day_mon_full
            DayOfWeek.TUESDAY -> R.string.schedule_day_tue_full
            DayOfWeek.WEDNESDAY -> R.string.schedule_day_wed_full
            DayOfWeek.THURSDAY -> R.string.schedule_day_thu_full
            DayOfWeek.FRIDAY -> R.string.schedule_day_fri_full
            DayOfWeek.SATURDAY -> R.string.schedule_day_sat_full
            DayOfWeek.SUNDAY -> R.string.schedule_day_sun_full
        }
}

@Composable
fun rememberIs24HourFormat(refreshKey: Int = 0): Boolean {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration, refreshKey) {
        runCatching { DateFormat.is24HourFormat(context) }.getOrDefault(true)
    }
}

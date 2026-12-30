package com.imeanttobe.wol.feature.favoriteadd

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.imeanttobe.wol.domain.model.FavoriteSchedule
import com.imeanttobe.wol.domain.model.ScheduleValidationError
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.FavoriteScheduleFormatter
import com.imeanttobe.wol.feature.common.WolMessageMapper
import com.imeanttobe.wol.feature.common.asString
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import java.time.DayOfWeek

private val SCHEDULE_BORDER_WIDTH = 1.dp
private val SCHEDULE_TIME_ROW_MIN_HEIGHT = 56.dp
private val SCHEDULE_DAY_CHIP_MIN_HEIGHT = 48.dp
private val SCHEDULE_CHEVRON_SIZE = 20.dp
private const val DISABLED_CONTENT_ALPHA = 0.38f

@Composable
internal fun FavoriteScheduleSection(
    isScheduleEnabled: Boolean,
    scheduleHour: Int,
    scheduleMinute: Int,
    scheduleDays: Set<DayOfWeek>,
    is24HourFormat: Boolean,
    shouldShowExactAlarmWarning: Boolean,
    scheduleError: ScheduleValidationError?,
    enabled: Boolean,
    onToggleSchedule: (Boolean) -> Unit,
    onClickTime: () -> Unit,
    onToggleDay: (DayOfWeek) -> Unit,
    onClickOpenExactAlarmSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentAlpha = if (enabled) 1f else DISABLED_CONTENT_ALPHA
    val formattedTime =
        FavoriteScheduleFormatter.formatTime(
            hour = scheduleHour,
            minute = scheduleMinute,
            is24HourFormat = is24HourFormat,
        )
    val timeRowCd = stringResource(id = R.string.favorite_add_schedule_time_cd, formattedTime)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(color = ImtwolTheme.colors.divider)

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .toggleable(
                        value = isScheduleEnabled,
                        enabled = enabled,
                        role = Role.Switch,
                        onValueChange = onToggleSchedule,
                    ).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(id = R.string.favorite_add_schedule_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = ImtwolTheme.colors.onBackground.copy(alpha = contentAlpha),
                )
                Text(
                    text = stringResource(id = R.string.favorite_add_schedule_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ImtwolTheme.colors.onBackgroundMuted.copy(alpha = contentAlpha),
                )
            }
            Switch(
                checked = isScheduleEnabled,
                enabled = enabled,
                onCheckedChange = null,
            )
        }

        AnimatedVisibility(visible = isScheduleEnabled) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (shouldShowExactAlarmWarning) {
                    ExactAlarmPermissionWarningBanner(
                        onClickOpenSettings = onClickOpenExactAlarmSettings,
                    )
                }

                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = SCHEDULE_TIME_ROW_MIN_HEIGHT)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(
                                enabled = enabled,
                                onClick = onClickTime,
                            ).clearAndSetSemantics {
                                role = Role.Button
                                contentDescription = timeRowCd
                            },
                    shape = MaterialTheme.shapes.medium,
                    color = ImtwolTheme.colors.surface,
                    border = BorderStroke(SCHEDULE_BORDER_WIDTH, ImtwolTheme.colors.divider),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(id = R.string.favorite_add_schedule_time_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = ImtwolTheme.colors.onBackground.copy(alpha = contentAlpha),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = formattedTime,
                                style = MaterialTheme.typography.titleMedium,
                                color =
                                    if (enabled) {
                                        ImtwolTheme.colors.brand
                                    } else {
                                        ImtwolTheme.colors.onBackgroundMuted.copy(alpha = contentAlpha)
                                    },
                                maxLines = 1,
                            )
                            Icon(
                                painter = painterResource(id = R.drawable.ic_chevron_right),
                                contentDescription = null,
                                tint = ImtwolTheme.colors.onBackgroundMuted.copy(alpha = contentAlpha),
                                modifier = Modifier.size(SCHEDULE_CHEVRON_SIZE),
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(id = R.string.favorite_add_schedule_days_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ImtwolTheme.colors.onBackgroundMuted.copy(alpha = contentAlpha),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DayOfWeek.entries.forEach { day ->
                            ScheduleDayChip(
                                day = day,
                                selected = day in scheduleDays,
                                hasError = scheduleError != null,
                                enabled = enabled,
                                onToggle = { onToggleDay(day) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    scheduleError?.let { error ->
                        Text(
                            text = WolMessageMapper.toMessage(error).asString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = ImtwolTheme.colors.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExactAlarmPermissionWarningBanner(
    onClickOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = ImtwolTheme.colors.warningSurface,
        contentColor = ImtwolTheme.colors.onWarningSurface,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(id = R.string.favorite_add_schedule_exact_alarm_banner_title),
                style = MaterialTheme.typography.titleSmall,
                color = ImtwolTheme.colors.onWarningSurface,
            )
            Text(
                text = stringResource(id = R.string.favorite_add_schedule_exact_alarm_banner_description),
                style = MaterialTheme.typography.bodyMedium,
                color = ImtwolTheme.colors.onWarningSurface,
            )
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd,
            ) {
                TextButton(
                    onClick = onClickOpenSettings,
                    colors = ButtonDefaults.textButtonColors(contentColor = ImtwolTheme.colors.warning),
                ) {
                    Text(
                        text = stringResource(id = R.string.action_open_settings),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScheduleDayChip(
    day: DayOfWeek,
    selected: Boolean,
    hasError: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentAlpha = if (enabled) 1f else DISABLED_CONTENT_ALPHA
    val fullDayName = stringResource(id = FavoriteScheduleFormatter.dayFullNameResId(day))
    val chipLabel = stringResource(id = FavoriteScheduleFormatter.dayChipLabelResId(day))
    val containerColor =
        when {
            selected -> ImtwolTheme.colors.brand.copy(alpha = contentAlpha)
            else -> ImtwolTheme.colors.surface
        }
    val contentColor =
        when {
            selected -> ImtwolTheme.colors.onBrand.copy(alpha = contentAlpha)
            else -> ImtwolTheme.colors.onBackground.copy(alpha = contentAlpha)
        }
    val borderColor =
        when {
            selected -> ImtwolTheme.colors.brand.copy(alpha = contentAlpha)
            hasError -> ImtwolTheme.colors.error
            else -> ImtwolTheme.colors.divider
        }

    Surface(
        modifier =
            modifier
                .heightIn(min = SCHEDULE_DAY_CHIP_MIN_HEIGHT)
                .clip(MaterialTheme.shapes.small)
                .toggleable(
                    value = selected,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onValueChange = { onToggle() },
                ).semantics { contentDescription = fullDayName },
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(SCHEDULE_BORDER_WIDTH, borderColor),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 8.dp),
        ) {
            Text(
                text = chipLabel,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FavoriteScheduleTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    is24HourFormat: Boolean,
    onConfirm: (hour: Int, minute: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val timePickerState =
        rememberTimePickerState(
            initialHour = initialHour.coerceIn(FavoriteSchedule.MIN_HOUR, FavoriteSchedule.MAX_HOUR),
            initialMinute = initialMinute.coerceIn(FavoriteSchedule.MIN_MINUTE, FavoriteSchedule.MAX_MINUTE),
            is24Hour = is24HourFormat,
        )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ImtwolTheme.colors.surfaceElevated,
        titleContentColor = ImtwolTheme.colors.onBackground,
        textContentColor = ImtwolTheme.colors.onBackground,
        title = {
            Text(
                text = stringResource(id = R.string.favorite_add_schedule_time_picker_title),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center,
            ) {
                TimePicker(
                    state = timePickerState,
                    colors =
                        TimePickerDefaults.colors(
                            clockDialColor = ImtwolTheme.colors.surface,
                            selectorColor = ImtwolTheme.colors.brand,
                            containerColor = ImtwolTheme.colors.surfaceElevated,
                            periodSelectorBorderColor = ImtwolTheme.colors.border,
                            clockDialSelectedContentColor = ImtwolTheme.colors.onBrand,
                            clockDialContentColor = ImtwolTheme.colors.onBackground,
                            periodSelectorSelectedContainerColor = ImtwolTheme.colors.brand,
                            periodSelectorContainerColor = ImtwolTheme.colors.surface,
                            periodSelectorSelectedContentColor = ImtwolTheme.colors.onBrand,
                            periodSelectorContentColor = ImtwolTheme.colors.onBackground,
                            timeSelectorSelectedContainerColor = ImtwolTheme.colors.brand,
                            timeSelectorContainerColor = ImtwolTheme.colors.surface,
                            timeSelectorSelectedContentColor = ImtwolTheme.colors.onBrand,
                            timeSelectorContentColor = ImtwolTheme.colors.onBackground,
                        ),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(timePickerState.hour, timePickerState.minute) },
                colors = ButtonDefaults.textButtonColors(contentColor = ImtwolTheme.colors.brand),
            ) {
                Text(
                    text = stringResource(id = R.string.favorite_add_schedule_time_picker_confirm),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = ImtwolTheme.colors.onBackgroundMuted),
            ) {
                Text(
                    text = stringResource(id = R.string.action_cancel),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
}

@Composable
internal fun ExactAlarmPermissionDialog(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ImtwolTheme.colors.surfaceElevated,
        titleContentColor = ImtwolTheme.colors.onBackground,
        textContentColor = ImtwolTheme.colors.onBackground,
        title = {
            Text(
                text = stringResource(id = R.string.favorite_add_schedule_exact_alarm_dialog_title),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Text(
                text = stringResource(id = R.string.favorite_add_schedule_exact_alarm_dialog_description),
                style = MaterialTheme.typography.bodyMedium,
                color = ImtwolTheme.colors.onBackgroundMuted,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onOpenSettings,
                colors = ButtonDefaults.textButtonColors(contentColor = ImtwolTheme.colors.brand),
            ) {
                Text(
                    text = stringResource(id = R.string.action_open_settings),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = ImtwolTheme.colors.onBackgroundMuted),
            ) {
                Text(
                    text = stringResource(id = R.string.action_cancel),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
}

@Preview(name = "Schedule Expanded Light (EN)", locale = "en", showBackground = true)
@Preview(name = "Schedule Expanded Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun FavoriteScheduleExpandedLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = ImtwolTheme.colors.background) {
            FavoriteScheduleSection(
                isScheduleEnabled = true,
                scheduleHour = 9,
                scheduleMinute = 0,
                scheduleDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
                is24HourFormat = true,
                shouldShowExactAlarmWarning = false,
                scheduleError = null,
                enabled = true,
                onToggleSchedule = {},
                onClickTime = {},
                onToggleDay = {},
                onClickOpenExactAlarmSettings = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "Schedule Warning Error Dark (EN)", locale = "en", showBackground = true)
@Preview(name = "Schedule Warning Error Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun FavoriteScheduleWarningErrorDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        Surface(color = ImtwolTheme.colors.background) {
            FavoriteScheduleSection(
                isScheduleEnabled = true,
                scheduleHour = 21,
                scheduleMinute = 30,
                scheduleDays = emptySet(),
                is24HourFormat = false,
                shouldShowExactAlarmWarning = true,
                scheduleError = ScheduleValidationError.EMPTY_DAYS_OF_WEEK,
                enabled = true,
                onToggleSchedule = {},
                onClickTime = {},
                onToggleDay = {},
                onClickOpenExactAlarmSettings = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

package com.imeanttobe.wol.feature.main

import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imeanttobe.wol.domain.model.AppLanguage
import com.imeanttobe.wol.domain.model.AppSnapshot
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.common.WolMessageMapper
import com.imeanttobe.wol.feature.common.asString
import com.imeanttobe.wol.feature.component.TemporaryModeBanner
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val SECTION_CARD_BORDER_WIDTH = 1.dp
private val TRAILING_ICON_SIZE = 20.dp
private const val DISABLED_CONTENT_ALPHA = 0.38f

@Composable
fun SettingsTab(
    appVersionName: String,
    onShowSnackbar: suspend (UiText) -> Unit,
    modifier: Modifier = Modifier,
    isExportingFavorites: Boolean = false,
    isImportingFavorites: Boolean = false,
    onClickExportFavorites: () -> Unit = {},
    onClickImportFavorites: () -> Unit = {},
    bottomOverlayPadding: Dp = 0.dp,
    isAdPrivacyOptionsRequired: Boolean = false,
    onClickAdPrivacyOptions: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnShowSnackbar by rememberUpdatedState(onShowSnackbar)
    val currentOnClickExportFavorites by rememberUpdatedState(onClickExportFavorites)
    val currentOnClickImportFavorites by rememberUpdatedState(onClickImportFavorites)

    LaunchedEffect(viewModel) {
        var snackbarJob: Job? = null
        viewModel.effect.collect { effect ->
            when (effect) {
                is SettingsEffect.ShowSnackbar -> {
                    snackbarJob?.cancel()
                    snackbarJob =
                        launch {
                            currentOnShowSnackbar(effect.message)
                        }
                }
            }
        }
    }

    SettingsContent(
        uiState =
            uiState.copy(
                isExportingFavorites = isExportingFavorites,
                isImportingFavorites = isImportingFavorites,
            ),
        appVersionName = appVersionName,
        onIntent = { intent ->
            when (intent) {
                SettingsIntent.ClickExportFavorites -> currentOnClickExportFavorites()
                SettingsIntent.ClickImportFavorites -> currentOnClickImportFavorites()
                else -> viewModel.onIntent(intent)
            }
        },
        modifier = modifier,
        bottomOverlayPadding = bottomOverlayPadding,
        isAdPrivacyOptionsRequired = isAdPrivacyOptionsRequired,
        onClickAdPrivacyOptions = onClickAdPrivacyOptions,
    )
}

@Composable
fun SettingsContent(
    uiState: SettingsUiState,
    appVersionName: String,
    onIntent: (SettingsIntent) -> Unit,
    modifier: Modifier = Modifier,
    bottomOverlayPadding: Dp = 0.dp,
    isAdPrivacyOptionsRequired: Boolean = false,
    onClickAdPrivacyOptions: () -> Unit = {},
) {
    val themeSubtitle =
        if (uiState.isTemporaryMode) {
            stringResource(R.string.settings_temporary_mode_unavailable)
        } else {
            WolMessageMapper.toLabel(uiState.themeMode).asString()
        }
    val languageSubtitle = WolMessageMapper.toLabel(uiState.appLanguage).asString()

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 16.dp + bottomOverlayPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (uiState.isTemporaryMode) {
            TemporaryModeBanner()
        }

        SettingsSection(title = stringResource(R.string.settings_section_general)) {
            SettingsActionRow(
                title = stringResource(R.string.settings_theme_title),
                subtitle = themeSubtitle,
                enabled = uiState.canModifyStorage,
                onClick = { onIntent(SettingsIntent.ClickThemeSetting) },
            )
            HorizontalDivider(color = ImtwolTheme.colors.divider)
            SettingsActionRow(
                title = stringResource(R.string.settings_language_title),
                subtitle = languageSubtitle,
                enabled = true,
                onClick = { onIntent(SettingsIntent.ClickLanguageSetting) },
            )
            HorizontalDivider(color = ImtwolTheme.colors.divider)
            SettingsAdToggle(uiState = uiState, onIntent = onIntent)
            if (isAdPrivacyOptionsRequired && uiState.isAdEnabled && uiState.canModifyStorage) {
                HorizontalDivider(color = ImtwolTheme.colors.divider)
                SettingsActionRow(
                    title = stringResource(R.string.settings_ads_privacy_title),
                    subtitle = stringResource(R.string.settings_ads_privacy_subtitle),
                    enabled = true,
                    onClick = onClickAdPrivacyOptions,
                )
            }
        }

        SettingsDataSection(
            uiState = uiState,
            onIntent = onIntent,
        )

        SettingsSection(title = stringResource(R.string.settings_section_help)) {
            SettingsActionRow(
                title = stringResource(R.string.settings_guide_title),
                subtitle = stringResource(R.string.settings_guide_subtitle),
                enabled = true,
                onClick = { onIntent(SettingsIntent.ClickWolGuide) },
            )
        }

        SettingsSection(title = stringResource(R.string.settings_section_about)) {
            SettingsInfoRow(
                title = stringResource(R.string.settings_version_title),
                value = appVersionName,
            )
            HorizontalDivider(color = ImtwolTheme.colors.divider)
            SettingsActionRow(
                title = stringResource(R.string.settings_privacy_policy_title),
                subtitle = stringResource(R.string.settings_privacy_policy_subtitle),
                enabled = true,
                onClick = { onIntent(SettingsIntent.ClickPrivacyPolicy) },
            )
            HorizontalDivider(color = ImtwolTheme.colors.divider)
            SettingsActionRow(
                title = stringResource(R.string.settings_licenses_title),
                subtitle = stringResource(R.string.settings_licenses_subtitle),
                enabled = true,
                onClick = { onIntent(SettingsIntent.ClickOpenSourceLicenses) },
            )
        }
    }

    SettingsActiveDialog(
        uiState = uiState,
        onIntent = onIntent,
    )
}

@Composable
private fun SettingsAdToggle(
    uiState: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit,
) {
    val enabled = uiState.canModifyStorage
    val contentAlpha = if (enabled) 1f else DISABLED_CONTENT_ALPHA
    val subtitle =
        when {
            !enabled -> R.string.settings_temporary_mode_unavailable
            uiState.isAdEnabled -> R.string.settings_ads_on
            else -> R.string.settings_ads_off
        }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .toggleable(
                    value = uiState.isAdEnabled,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = { onIntent(SettingsIntent.ToggleAdEnabled(it)) },
                ).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_ads_title),
                style = MaterialTheme.typography.bodyLarge,
                color = ImtwolTheme.colors.onBackground.copy(alpha = contentAlpha),
            )
            Text(
                text = stringResource(subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = ImtwolTheme.colors.onBackgroundMuted.copy(alpha = contentAlpha),
            )
        }
        Switch(
            checked = uiState.isAdEnabled,
            enabled = enabled,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun SettingsDataSection(
    uiState: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit,
) {
    val exportFavoritesSubtitle =
        when {
            uiState.isTemporaryMode -> stringResource(R.string.settings_temporary_mode_unavailable)
            uiState.isExportingFavorites -> stringResource(R.string.settings_export_favorites_in_progress)
            uiState.favoriteCount <= 0 -> stringResource(R.string.settings_export_favorites_empty)
            else -> stringResource(R.string.settings_export_favorites_count, uiState.favoriteCount)
        }
    val importFavoritesSubtitle =
        when {
            uiState.isTemporaryMode -> stringResource(R.string.settings_temporary_mode_unavailable)
            uiState.isImportingFavorites -> stringResource(R.string.settings_import_favorites_in_progress)
            else -> stringResource(R.string.settings_import_favorites_subtitle, AppSnapshot.MAX_FAVORITES)
        }
    val clearHistoriesSubtitle =
        when {
            uiState.isTemporaryMode -> stringResource(R.string.settings_temporary_mode_unavailable)
            uiState.historyCount <= 0 -> stringResource(R.string.settings_clear_histories_empty)
            else -> stringResource(R.string.settings_clear_histories_count, uiState.historyCount)
        }

    SettingsSection(title = stringResource(R.string.settings_section_data)) {
        SettingsActionRow(
            title = stringResource(R.string.settings_export_favorites_title),
            subtitle = exportFavoritesSubtitle,
            enabled = uiState.canExportFavorites,
            onClick = { onIntent(SettingsIntent.ClickExportFavorites) },
        )
        HorizontalDivider(color = ImtwolTheme.colors.divider)
        SettingsActionRow(
            title = stringResource(R.string.settings_import_favorites_title),
            subtitle = importFavoritesSubtitle,
            enabled = uiState.canImportFavorites,
            onClick = { onIntent(SettingsIntent.ClickImportFavorites) },
        )
        HorizontalDivider(color = ImtwolTheme.colors.divider)
        SettingsActionRow(
            title = stringResource(R.string.settings_clear_histories_title),
            subtitle = clearHistoriesSubtitle,
            enabled = uiState.canClearHistories,
            isDestructive = true,
            onClick = { onIntent(SettingsIntent.ClickClearHistories) },
        )
    }
}

@Composable
private fun SettingsActiveDialog(
    uiState: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit,
) {
    when (uiState.activeDialog) {
        SettingsDialog.ThemeSelection -> {
            SingleChoiceSettingsDialog(
                title = stringResource(R.string.settings_theme_dialog_title),
                options = ThemeMode.entries,
                selectedOption = uiState.themeMode,
                optionLabel = { WolMessageMapper.toLabel(it).asString() },
                onSelectOption = { onIntent(SettingsIntent.SelectThemeMode(it)) },
                onDismiss = { onIntent(SettingsIntent.DismissDialog) },
            )
        }

        SettingsDialog.LanguageSelection -> {
            SingleChoiceSettingsDialog(
                title = stringResource(R.string.settings_language_dialog_title),
                options = AppLanguage.entries,
                selectedOption = uiState.appLanguage,
                optionLabel = { WolMessageMapper.toLabel(it).asString() },
                onSelectOption = { onIntent(SettingsIntent.SelectAppLanguage(it)) },
                onDismiss = { onIntent(SettingsIntent.DismissDialog) },
            )
        }

        SettingsDialog.DisableAdsConfirm -> {
            DisableAdsConfirmDialog(
                onConfirm = { onIntent(SettingsIntent.ConfirmDisableAds) },
                onDismiss = { onIntent(SettingsIntent.DismissDialog) },
            )
        }

        SettingsDialog.ClearHistoriesConfirm -> {
            ClearHistoriesConfirmDialog(
                isClearing = uiState.isClearingHistories,
                onConfirm = { onIntent(SettingsIntent.ConfirmClearHistories) },
                onDismiss = { onIntent(SettingsIntent.DismissDialog) },
            )
        }

        SettingsDialog.WolGuide -> {
            RawDocumentDialog(
                titleResId = R.string.settings_guide_dialog_title,
                rawResId = R.raw.wol_guide,
                onDismiss = { onIntent(SettingsIntent.DismissDialog) },
            )
        }

        SettingsDialog.PrivacyPolicy -> {
            RawDocumentDialog(
                titleResId = R.string.settings_privacy_policy_dialog_title,
                rawResId = R.raw.privacy_policy,
                onDismiss = { onIntent(SettingsIntent.DismissDialog) },
            )
        }

        SettingsDialog.OpenSourceLicenses -> {
            RawDocumentDialog(
                titleResId = R.string.settings_licenses_dialog_title,
                rawResId = R.raw.open_source_licenses,
                introText = stringResource(R.string.settings_licenses_intro),
                showDividers = true,
                onDismiss = { onIntent(SettingsIntent.DismissDialog) },
            )
        }

        null -> {
            Unit
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            modifier = Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.titleMedium,
            color = ImtwolTheme.colors.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ImtwolTheme.colors.surface,
            border = BorderStroke(SECTION_CARD_BORDER_WIDTH, ImtwolTheme.colors.divider),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content,
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false,
) {
    val titleColor =
        when {
            !enabled -> ImtwolTheme.colors.onBackground.copy(alpha = DISABLED_CONTENT_ALPHA)
            isDestructive -> ImtwolTheme.colors.error
            else -> ImtwolTheme.colors.onBackground
        }
    val subtitleColor =
        if (enabled) {
            ImtwolTheme.colors.onBackgroundMuted
        } else {
            ImtwolTheme.colors.onBackgroundMuted.copy(alpha = DISABLED_CONTENT_ALPHA)
        }
    val iconColor =
        if (enabled) {
            ImtwolTheme.colors.onBackgroundMuted
        } else {
            ImtwolTheme.colors.onBackgroundMuted.copy(alpha = DISABLED_CONTENT_ALPHA)
        }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = subtitleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Icon(
            painter = painterResource(id = R.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(TRAILING_ICON_SIZE),
            tint = iconColor,
        )
    }
}

@Composable
private fun SettingsInfoRow(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = ImtwolTheme.colors.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = ImtwolTheme.colors.onBackgroundMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun <T> SingleChoiceSettingsDialog(
    title: String,
    options: List<T>,
    selectedOption: T,
    optionLabel: @Composable (T) -> String,
    onSelectOption: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .selectableGroup(),
            ) {
                options.forEach { option ->
                    val isSelected = option == selectedOption
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = isSelected,
                                    onClick = { onSelectOption(option) },
                                    role = Role.RadioButton,
                                ).padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = null,
                            colors =
                                RadioButtonDefaults.colors(
                                    selectedColor = ImtwolTheme.colors.brand,
                                    unselectedColor = ImtwolTheme.colors.border,
                                    disabledSelectedColor =
                                        ImtwolTheme.colors.onBackground.copy(
                                            alpha = DISABLED_CONTENT_ALPHA,
                                        ),
                                    disabledUnselectedColor =
                                        ImtwolTheme.colors.border.copy(
                                            alpha = DISABLED_CONTENT_ALPHA,
                                        ),
                                ),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = optionLabel(option),
                            style = MaterialTheme.typography.bodyLarge,
                            color = ImtwolTheme.colors.onBackground,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
}

@Composable
private fun DisableAdsConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_ads_disable_title)) },
        text = { Text(stringResource(R.string.settings_ads_disable_description)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.settings_ads_disable))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_ads_keep))
            }
        },
        containerColor = ImtwolTheme.colors.surface,
        titleContentColor = ImtwolTheme.colors.onBackground,
        textContentColor = ImtwolTheme.colors.onBackgroundMuted,
    )
}

@Composable
private fun ClearHistoriesConfirmDialog(
    isClearing: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {
            if (!isClearing) {
                onDismiss()
            }
        },
        properties =
            DialogProperties(
                dismissOnBackPress = !isClearing,
                dismissOnClickOutside = !isClearing,
            ),
        title = {
            Text(
                text = stringResource(R.string.settings_clear_histories_dialog_title),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.settings_clear_histories_dialog_description),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !isClearing,
                colors =
                    ButtonDefaults.textButtonColors(
                        contentColor = ImtwolTheme.colors.error,
                    ),
            ) {
                Text(
                    text = stringResource(R.string.settings_clear_histories_confirm),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isClearing,
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
}

@Composable
private fun RawDocumentDialog(
    @StringRes titleResId: Int,
    @RawRes rawResId: Int,
    onDismiss: () -> Unit,
    introText: String? = null,
    showDividers: Boolean = false,
) {
    val rawText = rememberRawText(rawResId)
    val sections = remember(rawText) { parseRawArticleSections(rawText) }

    ScrollableInfoDialog(
        titleResId = titleResId,
        onDismiss = onDismiss,
    ) {
        if (introText != null) {
            Text(
                text = introText,
                style = MaterialTheme.typography.bodyMedium,
                color = ImtwolTheme.colors.onBackgroundMuted,
            )
        }
        sections.forEachIndexed { index, section ->
            InfoArticleSection(
                title = section.title,
                body = section.body,
            )
            if (showDividers && index < sections.lastIndex) {
                HorizontalDivider(color = ImtwolTheme.colors.divider)
            }
        }
    }
}

@Composable
private fun rememberRawText(
    @RawRes resId: Int,
): String {
    val resources = LocalResources.current
    val locale = LocalLocale.current
    return remember(resId, resources, locale) {
        runCatching {
            resources.openRawResource(resId).bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }
}

internal data class RawArticleSection(
    val title: String?,
    val body: String,
)

internal fun parseRawArticleSections(rawText: String): List<RawArticleSection> {
    val normalized = rawText.replace("\r\n", "\n").trim()
    if (normalized.isEmpty()) {
        return emptyList()
    }

    val sections = mutableListOf<RawArticleSection>()
    var currentTitle: String? = null
    val currentBody = mutableListOf<String>()

    fun flushSection() {
        val bodyText = currentBody.joinToString("\n").trim()
        if (currentTitle != null || bodyText.isNotEmpty()) {
            sections += RawArticleSection(title = currentTitle, body = bodyText)
        }
        currentTitle = null
        currentBody.clear()
    }

    normalized.lineSequence().forEach { line ->
        if (line.startsWith("## ")) {
            flushSection()
            currentTitle = line.removePrefix("## ").trim()
        } else {
            currentBody += line
        }
    }
    flushSection()

    return sections
}

@Composable
private fun ScrollableInfoDialog(
    @StringRes titleResId: Int,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(titleResId),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content,
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_close),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
}

@Composable
private fun InfoArticleSection(
    title: String?,
    body: String,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = ImtwolTheme.colors.onBackground,
            )
        }
        if (body.isNotEmpty()) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = ImtwolTheme.colors.onBackgroundMuted,
            )
        }
    }
}

@Preview(name = "Settings Light (EN)", locale = "en", showBackground = true)
@Preview(name = "Settings Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun SettingsContentLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        SettingsContent(
            uiState =
                SettingsUiState(
                    themeMode = ThemeMode.SYSTEM,
                    appLanguage = AppLanguage.SYSTEM,
                    favoriteCount = 4,
                    historyCount = 12,
                    isAdEnabled = true,
                ),
            appVersionName = "1.0",
            onIntent = {},
            isAdPrivacyOptionsRequired = true,
        )
    }
}

@Preview(name = "Settings Dark (EN)", locale = "en", showBackground = true)
@Preview(name = "Settings Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun SettingsContentDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        SettingsContent(
            uiState =
                SettingsUiState(
                    themeMode = ThemeMode.DARK,
                    appLanguage = AppLanguage.KOREAN,
                    historyCount = 0,
                ),
            appVersionName = "1.0",
            onIntent = {},
        )
    }
}

@Preview(name = "Settings Temporary Mode (KO)", locale = "ko", showBackground = true)
@Composable
private fun SettingsContentTemporaryModePreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        SettingsContent(
            uiState =
                SettingsUiState(
                    themeMode = ThemeMode.SYSTEM,
                    appLanguage = AppLanguage.ENGLISH,
                    historyCount = 0,
                    isTemporaryMode = true,
                ),
            appVersionName = "1.0",
            onIntent = {},
        )
    }
}

@Preview(name = "Settings Clear Histories Dialog (KO)", locale = "ko", showBackground = true)
@Composable
private fun SettingsClearHistoriesDialogPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        SettingsContent(
            uiState =
                SettingsUiState(
                    historyCount = 5,
                    activeDialog = SettingsDialog.ClearHistoriesConfirm,
                ),
            appVersionName = "1.0",
            onIntent = {},
        )
    }
}

@Preview(name = "Settings WoL Guide Dialog (KO)", locale = "ko", showBackground = true)
@Composable
private fun SettingsWolGuideDialogPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        SettingsContent(
            uiState =
                SettingsUiState(
                    activeDialog = SettingsDialog.WolGuide,
                ),
            appVersionName = "1.0",
            onIntent = {},
        )
    }
}

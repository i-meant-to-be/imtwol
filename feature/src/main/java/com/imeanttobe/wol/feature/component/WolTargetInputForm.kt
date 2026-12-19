package com.imeanttobe.wol.feature.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.imeanttobe.wol.domain.model.HostValidationError
import com.imeanttobe.wol.domain.model.MacValidationError
import com.imeanttobe.wol.domain.model.PortValidationError
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.common.WolMessageMapper
import com.imeanttobe.wol.feature.common.asString
import com.imeanttobe.wol.feature.theme.ImtwolTheme

private const val HOST_COLUMN_WEIGHT = 0.7f
private const val PORT_COLUMN_WEIGHT = 0.3f

@Composable
fun WolTargetInputForm(
    macInput: String,
    onMacChange: (String) -> Unit,
    hostInput: String,
    onHostChange: (String) -> Unit,
    portInput: String,
    onPortChange: (String) -> Unit,
    aliasInput: String,
    onAliasChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    errors: WolInputErrors = WolInputErrors(),
    enabled: Boolean = true,
    onDoneAction: (() -> Unit)? = null,
) {
    val displayedMac = macInput.replace(':', '-')
    var macEditor by remember { mutableStateOf(TextFieldValue()) }
    val currentMac =
        macEditor.takeIf { it.text == displayedMac }
            ?: TextFieldValue(displayedMac, TextRange(displayedMac.length))

    val macErrorMessage = errors.macError?.let(WolMessageMapper::toMessage)?.asString()
    val hostErrorMessage = errors.hostError?.let(WolMessageMapper::toMessage)?.asString()
    val portErrorMessage = errors.portError?.let(WolMessageMapper::toMessage)?.asString()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = currentMac,
            onValueChange = { proposed ->
                val edit =
                    editMacInput(
                        currentMac.text,
                        proposed.text,
                        proposed.selection.start,
                        proposed.selection.end,
                    )
                if (edit != null) {
                    macEditor =
                        proposed.copy(
                            text = edit.text,
                            selection = TextRange(edit.selectionStart, edit.selectionEnd),
                            composition = proposed.composition.takeIf { edit.text == proposed.text },
                        )
                    if (edit.text != displayedMac) onMacChange(edit.text)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            label = {
                Text(
                    text = stringResource(R.string.input_mac_label),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            placeholder = {
                Text(
                    text = stringResource(R.string.input_mac_placeholder),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            isError = macErrorMessage != null,
            supportingText =
                macErrorMessage?.let { message ->
                    { Text(text = message) }
                },
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Next,
                ),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = hostInput,
                onValueChange = onHostChange,
                modifier = Modifier.weight(HOST_COLUMN_WEIGHT),
                enabled = enabled,
                singleLine = true,
                label = {
                    Text(
                        text = stringResource(R.string.input_host_label),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                placeholder = {
                    Text(
                        text = stringResource(R.string.input_host_placeholder),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                isError = hostErrorMessage != null,
                supportingText =
                    hostErrorMessage?.let { message ->
                        { Text(text = message) }
                    },
                keyboardOptions =
                    KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next,
                    ),
            )

            OutlinedTextField(
                value = portInput,
                onValueChange = { if (it.length <= MAX_PORT_INPUT_LENGTH) onPortChange(it) },
                modifier = Modifier.weight(PORT_COLUMN_WEIGHT),
                enabled = enabled,
                singleLine = true,
                label = {
                    Text(
                        text = stringResource(R.string.input_port_label),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                placeholder = {
                    Text(
                        text = stringResource(R.string.input_port_placeholder),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                isError = portErrorMessage != null,
                supportingText =
                    portErrorMessage?.let { message ->
                        { Text(text = message) }
                    },
                keyboardOptions =
                    KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                    ),
            )
        }

        OutlinedTextField(
            value = aliasInput,
            onValueChange = { if (canEditAlias(aliasInput, it)) onAliasChange(it) },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            label = {
                Text(
                    text = stringResource(R.string.input_alias_label),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            placeholder = {
                Text(
                    text = stringResource(R.string.input_alias_placeholder),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            keyboardOptions =
                KeyboardOptions(
                    imeAction = if (onDoneAction != null) ImeAction.Done else ImeAction.Default,
                ),
            keyboardActions =
                KeyboardActions(
                    onDone = { onDoneAction?.invoke() },
                ),
        )
    }
}

@Preview(name = "Empty Light (EN)", locale = "en", showBackground = true)
@Preview(name = "Empty Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun WolTargetInputFormEmptyLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = ImtwolTheme.colors.background) {
            WolTargetInputForm(
                macInput = "",
                onMacChange = {},
                hostInput = "",
                onHostChange = {},
                portInput = "",
                onPortChange = {},
                aliasInput = "",
                onAliasChange = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "Empty Dark (EN)", locale = "en", showBackground = true)
@Preview(name = "Empty Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun WolTargetInputFormEmptyDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        Surface(color = ImtwolTheme.colors.background) {
            WolTargetInputForm(
                macInput = "",
                onMacChange = {},
                hostInput = "",
                onHostChange = {},
                portInput = "",
                onPortChange = {},
                aliasInput = "",
                onAliasChange = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "Error Light (EN)", locale = "en", showBackground = true)
@Preview(name = "Error Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun WolTargetInputFormErrorLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = ImtwolTheme.colors.background) {
            WolTargetInputForm(
                macInput = "ZZ:11",
                onMacChange = {},
                hostInput = "bad host",
                onHostChange = {},
                portInput = "70000",
                onPortChange = {},
                aliasInput = "Home desktop",
                onAliasChange = {},
                errors =
                    WolInputErrors(
                        macError = MacValidationError.INVALID_FORMAT,
                        hostError = HostValidationError.INVALID_FORMAT,
                        portError = PortValidationError.OUT_OF_RANGE,
                    ),
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "Error Dark (EN)", locale = "en", showBackground = true)
@Preview(name = "Error Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun WolTargetInputFormErrorDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        Surface(color = ImtwolTheme.colors.background) {
            WolTargetInputForm(
                macInput = "ZZ:11",
                onMacChange = {},
                hostInput = "bad host",
                onHostChange = {},
                portInput = "70000",
                onPortChange = {},
                aliasInput = "Home desktop",
                onAliasChange = {},
                errors =
                    WolInputErrors(
                        macError = MacValidationError.INVALID_FORMAT,
                        hostError = HostValidationError.INVALID_FORMAT,
                        portError = PortValidationError.OUT_OF_RANGE,
                    ),
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

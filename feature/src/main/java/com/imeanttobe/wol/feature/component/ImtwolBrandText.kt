package com.imeanttobe.wol.feature.component

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.feature.theme.ImtwolTheme

const val IMTWOL_BRAND_NAME = "imtwol"

/**
 * Renders the single-line "imtwol" brand wordmark using theme-aware typography.
 * Defaults to high-contrast brand emphasis color on app surfaces while preserving
 * `LocalContentColor` inside colored containers unless an explicit [color] is provided.
 */
@Composable
fun ImtwolBrandText(
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.headlineLarge,
    color: Color = Color.Unspecified,
) {
    val contentColor = LocalContentColor.current
    val resolvedColor = when {
        color != Color.Unspecified -> color
        contentColor == MaterialTheme.colorScheme.onSurface ||
            contentColor == MaterialTheme.colorScheme.onBackground -> {
            ImtwolTheme.extendedColors.onSurfaceEnhanced
        }
        else -> contentColor
    }

    Text(
        text = IMTWOL_BRAND_NAME,
        modifier = modifier,
        color = resolvedColor,
        style = style,
        maxLines = 1,
    )
}

@Preview(showBackground = true)
@Composable
private fun ImtwolBrandTextLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            ImtwolBrandText(modifier = Modifier.padding(24.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ImtwolBrandTextDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        Surface(color = MaterialTheme.colorScheme.background) {
            ImtwolBrandText(modifier = Modifier.padding(24.dp))
        }
    }
}

package com.imeanttobe.wol.feature.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.theme.ImtwolTheme

@Composable
fun TemporaryModeBanner(
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = ImtwolTheme.colors.warningSurface,
        contentColor = ImtwolTheme.colors.onWarningSurface,
    ) {
        Text(
            text = stringResource(R.string.connect_temporary_mode_banner),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

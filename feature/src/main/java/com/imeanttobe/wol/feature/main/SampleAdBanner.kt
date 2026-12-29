package com.imeanttobe.wol.feature.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.theme.ImtwolTheme

@Composable
fun SampleAdBanner(
    isImeVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!isImeVisible) {
        Column(modifier = modifier) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.connect_sample_ad_banner),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ImtwolTheme.colors.onBackgroundMuted,
                )
            }
            HorizontalDivider(color = ImtwolTheme.colors.divider)
        }
    }
}

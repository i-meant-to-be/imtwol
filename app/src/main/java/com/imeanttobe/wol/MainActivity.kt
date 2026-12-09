package com.imeanttobe.wol

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.feature.component.ImtwolBrandText
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ImtwolTheme {
                ImtwolPlaceholderContent()
            }
        }
    }
}

@Composable
private fun ImtwolPlaceholderContent(modifier: Modifier = Modifier) {
    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            ImtwolBrandText()
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ImtwolAppLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        ImtwolPlaceholderContent()
    }
}

@Preview(showBackground = true)
@Composable
private fun ImtwolAppDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        ImtwolPlaceholderContent()
    }
}

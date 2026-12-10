package com.imeanttobe.wol.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.imeanttobe.wol.feature.component.ImtwolBrandText

@Composable
fun ImtwolNavDisplay(
    modifier: Modifier = Modifier,
) {
    val backStack = rememberNavBackStack(ImtwolRoute.Splash)

    NavDisplay(
        backStack = backStack,
        modifier = modifier.fillMaxSize(),
        onBack = { backStack.navigateBack() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<ImtwolRoute.Splash> {
                SplashPlaceholderEntry(
                    onNavigateToMain = { backStack.replaceWithMain() },
                )
            }
            entry<ImtwolRoute.Main> {
                MainPlaceholderEntry(
                    onNavigateToFavoriteAdd = { favoriteId ->
                        backStack.navigateToFavoriteAdd(favoriteId)
                    },
                )
            }
            entry<ImtwolRoute.FavoriteAdd> { route ->
                FavoriteAddPlaceholderEntry(
                    favoriteId = route.favoriteId,
                    onNavigateBack = { backStack.navigateBack() },
                )
            }
        },
    )
}

@Composable
private fun SplashPlaceholderEntry(
    onNavigateToMain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ImtwolBrandText()
            Button(onClick = onNavigateToMain) {
                Text(
                    text = "메인으로 이동",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun MainPlaceholderEntry(
    onNavigateToFavoriteAdd: (favoriteId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ImtwolBrandText(style = MaterialTheme.typography.titleLarge)
            Button(onClick = { onNavigateToFavoriteAdd(null) }) {
                Text(
                    text = "즐겨찾기 추가",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            OutlinedButton(onClick = { onNavigateToFavoriteAdd("preview-favorite-id") }) {
                Text(
                    text = "즐겨찾기 수정 확인",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun FavoriteAddPlaceholderEntry(
    favoriteId: String?,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = if (favoriteId == null) "즐겨찾기 추가" else "즐겨찾기 수정"
    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
            )
            if (favoriteId != null) {
                Text(
                    text = favoriteId,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = onNavigateBack) {
                Text(
                    text = "뒤로가기",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

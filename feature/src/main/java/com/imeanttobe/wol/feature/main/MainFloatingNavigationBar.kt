package com.imeanttobe.wol.feature.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.feature.theme.ImtwolTheme

private val FLOATING_BAR_MARGIN = 20.dp
private val FLOATING_BAR_INNER_PADDING = 6.dp
private val FLOATING_BAR_ITEM_SPACING = 6.dp
private val FLOATING_BAR_ITEM_HEIGHT = 48.dp
private val FLOATING_BAR_ICON_SIZE = 24.dp
private val FLOATING_BAR_ELEVATION = 6.dp
private val FLOATING_BAR_BORDER_WIDTH = 1.dp

@Composable
fun MainFloatingNavigationBar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(
                    start = FLOATING_BAR_MARGIN,
                    end = FLOATING_BAR_MARGIN,
                    bottom = FLOATING_BAR_MARGIN,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CircleShape,
            color = ImtwolTheme.colors.surface,
            shadowElevation = FLOATING_BAR_ELEVATION,
            tonalElevation = 0.dp,
            border =
                BorderStroke(
                    width = FLOATING_BAR_BORDER_WIDTH,
                    color = ImtwolTheme.colors.divider,
                ),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .selectableGroup()
                        .padding(FLOATING_BAR_INNER_PADDING),
                horizontalArrangement = Arrangement.spacedBy(FLOATING_BAR_ITEM_SPACING),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val activeContainerColor = ImtwolTheme.colors.surfaceElevated
                MainTab.entries.forEach { tab ->
                    key(tab) {
                        val selected = tab == selectedTab
                        val containerAlpha by animateFloatAsState(
                            targetValue = if (selected) 1f else 0f,
                            label = "floatingNavContainerAlpha",
                        )
                        val contentColor by animateColorAsState(
                            targetValue =
                                if (selected) {
                                    ImtwolTheme.colors.onBackground
                                } else {
                                    ImtwolTheme.colors.onBackgroundMuted
                                },
                            label = "floatingNavContentColor",
                        )

                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(FLOATING_BAR_ITEM_HEIGHT)
                                    .clip(CircleShape)
                                    .drawBehind {
                                        if (containerAlpha > 0f) {
                                            drawRect(color = activeContainerColor.copy(alpha = containerAlpha))
                                        }
                                    }.selectable(
                                        selected = selected,
                                        onClick = { onSelectTab(tab) },
                                        role = Role.Tab,
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(id = tab.iconResId),
                                contentDescription = stringResource(id = tab.labelResId),
                                tint = contentColor,
                                modifier = Modifier.size(FLOATING_BAR_ICON_SIZE),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Light - Connect", showBackground = true)
@Composable
private fun MainFloatingNavigationBarLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = ImtwolTheme.colors.background) {
            MainFloatingNavigationBar(
                selectedTab = MainTab.CONNECT,
                onSelectTab = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Preview(name = "Dark - History", showBackground = true)
@Composable
private fun MainFloatingNavigationBarDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        Surface(color = ImtwolTheme.colors.background) {
            MainFloatingNavigationBar(
                selectedTab = MainTab.HISTORY,
                onSelectTab = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

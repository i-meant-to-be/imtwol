package com.imeanttobe.wol.feature.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import kotlin.math.abs

private val FLOATING_BAR_MARGIN = 20.dp
private val FLOATING_BAR_INNER_PADDING = 6.dp
private val FLOATING_BAR_ITEM_SPACING = 6.dp
private val FLOATING_BAR_MIN_ITEM_WIDTH = 80.dp
private val FLOATING_BAR_MIN_ITEM_HEIGHT = 48.dp
private val FLOATING_BAR_ITEM_HORIZONTAL_PADDING = 12.dp
private val FLOATING_BAR_ITEM_VERTICAL_PADDING = 6.dp
private val FLOATING_BAR_ICON_LABEL_SPACING = 2.dp
private val FLOATING_BAR_ICON_SIZE = 24.dp
private val FLOATING_BAR_ELEVATION = 6.dp
private val FLOATING_BAR_BORDER_WIDTH = 1.dp

@Composable
fun MainFloatingNavigationBar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    indicatorPosition: () -> Float = { selectedTab.ordinal.toFloat() },
) {
    val activeContainerColor = ImtwolTheme.colors.surfaceElevated
    val activeContentColor = ImtwolTheme.colors.onBackground
    val inactiveContentColor = ImtwolTheme.colors.onBackgroundMuted
    val layoutDirection = LocalLayoutDirection.current
    val labelStyle = MaterialTheme.typography.labelMedium
    val labels = MainTab.entries.map { stringResource(id = it.labelResId) }
    val textMeasurer = rememberTextMeasurer()
    val widestLabelPx =
        labels.maxOf { label ->
            textMeasurer
                .measure(
                    text = label,
                    style = labelStyle,
                    softWrap = false,
                    maxLines = 1,
                ).size.width
        }
    val barWidth =
        with(LocalDensity.current) {
            val labelWidthPx = widestLabelPx + 2 * FLOATING_BAR_ITEM_HORIZONTAL_PADDING.roundToPx()
            val itemWidthPx = maxOf(FLOATING_BAR_MIN_ITEM_WIDTH.roundToPx(), labelWidthPx)
            val innerPaddingPx = 2 * FLOATING_BAR_INNER_PADDING.roundToPx()
            val spacingPx = (labels.size - 1) * FLOATING_BAR_ITEM_SPACING.roundToPx()
            (itemWidthPx * labels.size + innerPaddingPx + spacingPx).toDp()
        }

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
            modifier = Modifier.width(barWidth),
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
                        .padding(FLOATING_BAR_INNER_PADDING)
                        .drawBehind {
                            val tabCount = MainTab.entries.size
                            val spacingPx = FLOATING_BAR_ITEM_SPACING.roundToPx().toFloat()
                            val slotWidthPx =
                                calculateFloatingNavItemWidthPx(
                                    totalWidthPx = size.width,
                                    tabCount = tabCount,
                                    spacingPx = spacingPx,
                                )
                            if (slotWidthPx > 0f) {
                                val leftPx =
                                    calculateFloatingNavIndicatorLeftPx(
                                        position = indicatorPosition(),
                                        tabCount = tabCount,
                                        totalWidthPx = size.width,
                                        spacingPx = spacingPx,
                                        isRtl = layoutDirection == LayoutDirection.Rtl,
                                    )
                                val cornerRadiusPx = size.height / 2f
                                drawRoundRect(
                                    color = activeContainerColor,
                                    topLeft = Offset(x = leftPx, y = 0f),
                                    size = Size(width = slotWidthPx, height = size.height),
                                    cornerRadius = CornerRadius(x = cornerRadiusPx, y = cornerRadiusPx),
                                )
                            }
                        },
                horizontalArrangement = Arrangement.spacedBy(FLOATING_BAR_ITEM_SPACING),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val currentIndicatorPosition = indicatorPosition()
                MainTab.entries.forEachIndexed { index, tab ->
                    key(tab) {
                        val selected = tab == selectedTab
                        val selectionFraction =
                            calculateTabSelectionFraction(
                                indicatorPosition = currentIndicatorPosition,
                                tabIndex = index,
                            )
                        val contentColor =
                            lerp(
                                start = inactiveContentColor,
                                stop = activeContentColor,
                                fraction = selectionFraction,
                            )

                        Column(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = FLOATING_BAR_MIN_ITEM_HEIGHT)
                                    .clip(CircleShape)
                                    .selectable(
                                        selected = selected,
                                        onClick = { onSelectTab(tab) },
                                        role = Role.Tab,
                                    ).padding(
                                        horizontal = FLOATING_BAR_ITEM_HORIZONTAL_PADDING,
                                        vertical = FLOATING_BAR_ITEM_VERTICAL_PADDING,
                                    ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement =
                                Arrangement.spacedBy(
                                    FLOATING_BAR_ICON_LABEL_SPACING,
                                    Alignment.CenterVertically,
                                ),
                        ) {
                            Icon(
                                painter = painterResource(id = tab.iconResId),
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(FLOATING_BAR_ICON_SIZE),
                            )
                            Text(
                                text = labels[index],
                                color = contentColor,
                                style = labelStyle,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun calculateFloatingNavItemWidthPx(
    totalWidthPx: Float,
    tabCount: Int,
    spacingPx: Float,
): Float {
    if (totalWidthPx <= 0f || tabCount <= 0) return 0f
    return (totalWidthPx - spacingPx * (tabCount - 1)).coerceAtLeast(0f) / tabCount
}

internal fun calculateFloatingNavIndicatorLeftPx(
    position: Float,
    tabCount: Int,
    totalWidthPx: Float,
    spacingPx: Float,
    isRtl: Boolean,
): Float {
    if (totalWidthPx <= 0f || tabCount <= 0) return 0f
    val itemWidthPx =
        calculateFloatingNavItemWidthPx(
            totalWidthPx = totalWidthPx,
            tabCount = tabCount,
            spacingPx = spacingPx,
        )
    val maxIndex = (tabCount - 1).toFloat()
    val clampedPosition = position.coerceIn(0f, maxIndex)
    val visualPosition = if (isRtl) maxIndex - clampedPosition else clampedPosition
    return visualPosition * (itemWidthPx + spacingPx)
}

internal fun calculateTabSelectionFraction(
    indicatorPosition: Float,
    tabIndex: Int,
): Float = (1f - abs(indicatorPosition - tabIndex.toFloat())).coerceIn(0f, 1f)

@Preview(name = "Light - Connect (EN)", locale = "en", showBackground = true)
@Preview(name = "Light - Connect (KO)", locale = "ko", showBackground = true)
@Preview(
    name = "Light - Narrow with large text (EN)",
    locale = "en",
    widthDp = 240,
    fontScale = 2f,
    showBackground = true,
)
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

@Preview(name = "Light - Swipe Midpoint", showBackground = true)
@Composable
private fun MainFloatingNavigationBarMidSwipePreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = ImtwolTheme.colors.background) {
            MainFloatingNavigationBar(
                selectedTab = MainTab.CONNECT,
                onSelectTab = {},
                indicatorPosition = { 0.5f },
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

package com.imeanttobe.wol.feature.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.imeanttobe.wol.domain.model.ThemeMode
import com.imeanttobe.wol.feature.R
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

internal const val IMTWOL_SNACKBAR_SURFACE_TAG = "imtwol_snackbar_surface"
internal const val IMTWOL_SNACKBAR_MESSAGE_TAG = "imtwol_snackbar_message"
internal const val IMTWOL_SNACKBAR_ACTION_TAG = "imtwol_snackbar_action"

private val SNACKBAR_OUTER_HORIZONTAL_PADDING = 16.dp
private val SNACKBAR_OUTER_VERTICAL_PADDING = 12.dp
private val SNACKBAR_MIN_HEIGHT = 48.dp
private val SNACKBAR_CONTENT_HORIZONTAL_PADDING = 16.dp
private val SNACKBAR_CONTENT_END_PADDING_WITH_ACTION = 8.dp
private val SNACKBAR_MESSAGE_VERTICAL_PADDING = 14.dp
private val SNACKBAR_ACTION_SPACING = 8.dp
private val SNACKBAR_ACTION_HORIZONTAL_PADDING = 12.dp
private val SNACKBAR_ACTION_VERTICAL_PADDING = 10.dp
private val SNACKBAR_ACTION_MAX_WIDTH = 152.dp
private val SNACKBAR_ELEVATION = 6.dp
private val SWIPE_DISMISS_VELOCITY_THRESHOLD = 800.dp
private const val SWIPE_DISMISS_DISTANCE_FRACTION = 0.35f
private const val SWIPE_DISMISS_DURATION_MILLIS = 160
private const val DISABLED_ACTION_ALPHA = 0.6f

/**
 * 프로젝트 공용 커스텀 스낵바 호스트.
 *
 * Material 3 기본 `SnackbarHost`의 상태·타임아웃·접근성(`LiveRegionMode.Polite`, `Dismiss` 액션) 계약을 유지하면서
 * 상하 대칭 여백과 좌우 스와이프 닫기를 제공하는 [ImtwolSnackbar]를 렌더링함.
 * 닫기는 좌우 스와이프와 접근성 액션으로 지원하므로 `SnackbarVisuals.withDismissAction` 별도 닫기 버튼은 표시하지 않음.
 */
@Composable
fun ImtwolSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier,
    ) { snackbarData ->
        key(snackbarData) {
            ImtwolSnackbar(snackbarData = snackbarData)
        }
    }
}

/**
 * 상하 대칭 여백과 좌우 스와이프 닫기를 적용한 단일 스낵바 UI.
 *
 * 단독 호출 시에도 상태가 잔류하지 않도록 `snackbarData` 단위로 스와이프 상태를 초기화함.
 * `SnackbarVisuals.withDismissAction`은 현재 범위에서 별도 닫기 아이콘으로 렌더링하지 않음.
 */
@Composable
fun ImtwolSnackbar(
    snackbarData: SnackbarData,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val velocityThresholdPx = with(density) { SWIPE_DISMISS_VELOCITY_THRESHOLD.toPx() }
    val offsetX = remember(snackbarData) { Animatable(0f) }
    var widthPx by remember { mutableIntStateOf(0) }
    var dismissWidthPx by remember(snackbarData) { mutableIntStateOf(0) }
    var isDismissing by remember(snackbarData) { mutableStateOf(false) }

    val draggableState =
        rememberDraggableState { delta ->
            if (!isDismissing) {
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    offsetX.snapTo(offsetX.value + delta)
                }
            }
        }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(
                    horizontal = SNACKBAR_OUTER_HORIZONTAL_PADDING,
                    vertical = SNACKBAR_OUTER_VERTICAL_PADDING,
                ).onSizeChanged { widthPx = it.width }
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Horizontal,
                    enabled = !isDismissing,
                    onDragStarted = { offsetX.stop() },
                    onDragStopped = { velocity ->
                        val direction =
                            resolveSnackbarSwipeDismissDirection(
                                offsetX = offsetX.value,
                                velocityX = velocity,
                                widthPx = widthPx,
                                velocityThresholdPx = velocityThresholdPx,
                            )
                        if (direction != 0) {
                            val exitWidthPx = widthPx
                            dismissWidthPx = exitWidthPx
                            isDismissing = true
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = direction * exitWidthPx.toFloat(),
                                    animationSpec =
                                        tween(
                                            durationMillis = SWIPE_DISMISS_DURATION_MILLIS,
                                            easing = FastOutLinearInEasing,
                                        ),
                                )
                                snackbarData.dismiss()
                            }
                        } else {
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = 0f,
                                    initialVelocity = velocity,
                                    animationSpec =
                                        spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                )
                            }
                        }
                    },
                ),
    ) {
        val actionLabel = snackbarData.visuals.actionLabel
        val alphaReferenceWidthPx = if (isDismissing && dismissWidthPx > 0) dismissWidthPx else widthPx
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .absoluteOffset { IntOffset(offsetX.value.roundToInt(), 0) }
                    .testTag(IMTWOL_SNACKBAR_SURFACE_TAG)
                    .graphicsLayer {
                        alpha =
                            calculateSnackbarSwipeAlpha(
                                offsetX = offsetX.value,
                                widthPx = alphaReferenceWidthPx,
                            )
                    },
            shape = MaterialTheme.shapes.medium,
            color = ImtwolTheme.colors.inverseSurface,
            contentColor = ImtwolTheme.colors.onInverseSurface,
            shadowElevation = SNACKBAR_ELEVATION,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = SNACKBAR_MIN_HEIGHT)
                        .padding(
                            start = SNACKBAR_CONTENT_HORIZONTAL_PADDING,
                            end =
                                if (actionLabel != null) {
                                    SNACKBAR_CONTENT_END_PADDING_WITH_ACTION
                                } else {
                                    SNACKBAR_CONTENT_HORIZONTAL_PADDING
                                },
                        ),
                horizontalArrangement = Arrangement.spacedBy(SNACKBAR_ACTION_SPACING),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = snackbarData.visuals.message,
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(vertical = SNACKBAR_MESSAGE_VERTICAL_PADDING)
                            .testTag(IMTWOL_SNACKBAR_MESSAGE_TAG),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ImtwolTheme.colors.onInverseSurface,
                )

                if (actionLabel != null) {
                    TextButton(
                        onClick = { snackbarData.performAction() },
                        enabled = !isDismissing,
                        modifier =
                            Modifier
                                .widthIn(max = SNACKBAR_ACTION_MAX_WIDTH)
                                .testTag(IMTWOL_SNACKBAR_ACTION_TAG),
                        colors =
                            ButtonDefaults.textButtonColors(
                                contentColor = ImtwolTheme.colors.inverseBrand,
                                disabledContentColor =
                                    ImtwolTheme.colors.inverseBrand.copy(
                                        alpha = DISABLED_ACTION_ALPHA,
                                    ),
                            ),
                        contentPadding =
                            PaddingValues(
                                horizontal = SNACKBAR_ACTION_HORIZONTAL_PADDING,
                                vertical = SNACKBAR_ACTION_VERTICAL_PADDING,
                            ),
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

internal fun resolveSnackbarSwipeDismissDirection(
    offsetX: Float,
    velocityX: Float,
    widthPx: Int,
    velocityThresholdPx: Float,
    distanceFraction: Float = SWIPE_DISMISS_DISTANCE_FRACTION,
): Int {
    if (widthPx <= 0) return 0
    val distanceThresholdPx = widthPx * distanceFraction
    val isOpposingFling =
        offsetX != 0f &&
            abs(velocityX) >= velocityThresholdPx &&
            offsetX.sign != velocityX.sign
    if (isOpposingFling) return 0

    return when {
        abs(offsetX) >= distanceThresholdPx -> offsetX.sign.toInt()
        abs(velocityX) >= velocityThresholdPx -> velocityX.sign.toInt()
        else -> 0
    }
}

internal fun calculateSnackbarSwipeAlpha(
    offsetX: Float,
    widthPx: Int,
): Float {
    if (widthPx <= 0) return 1f
    return (1f - (abs(offsetX) / widthPx.toFloat())).coerceIn(0f, 1f)
}

private class PreviewSnackbarData(
    message: String,
    actionLabel: String? = null,
) : SnackbarData {
    override val visuals: SnackbarVisuals =
        object : SnackbarVisuals {
            override val message: String = message
            override val actionLabel: String? = actionLabel
            override val withDismissAction: Boolean = false
            override val duration: SnackbarDuration = SnackbarDuration.Short
        }

    override fun performAction() = Unit

    override fun dismiss() = Unit
}

@Preview(name = "Single Line Light (EN)", locale = "en", showBackground = true)
@Preview(name = "Single Line Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun ImtwolSnackbarSingleLineLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = ImtwolTheme.colors.background) {
            ImtwolSnackbar(
                snackbarData =
                    PreviewSnackbarData(
                        message = stringResource(id = R.string.wol_send_success),
                    ),
            )
        }
    }
}

@Preview(name = "Single Line Dark (EN)", locale = "en", showBackground = true)
@Preview(name = "Single Line Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun ImtwolSnackbarSingleLineDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        Surface(color = ImtwolTheme.colors.background) {
            ImtwolSnackbar(
                snackbarData =
                    PreviewSnackbarData(
                        message = stringResource(id = R.string.wol_send_success),
                    ),
            )
        }
    }
}

@Preview(name = "Action Light (EN)", locale = "en", showBackground = true)
@Preview(name = "Action Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun ImtwolSnackbarWithActionLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = ImtwolTheme.colors.background) {
            ImtwolSnackbar(
                snackbarData =
                    PreviewSnackbarData(
                        message =
                            stringResource(
                                id = R.string.history_deleted_message,
                                "Home desktop",
                            ),
                        actionLabel = stringResource(id = R.string.action_undo),
                    ),
            )
        }
    }
}

@Preview(name = "Action Dark (EN)", locale = "en", showBackground = true)
@Preview(name = "Action Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun ImtwolSnackbarWithActionDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        Surface(color = ImtwolTheme.colors.background) {
            ImtwolSnackbar(
                snackbarData =
                    PreviewSnackbarData(
                        message =
                            stringResource(
                                id = R.string.history_deleted_message,
                                "Home desktop",
                            ),
                        actionLabel = stringResource(id = R.string.action_undo),
                    ),
            )
        }
    }
}

@Preview(name = "Multiline Action Light (EN)", locale = "en", showBackground = true)
@Preview(name = "Multiline Action Light (KO)", locale = "ko", showBackground = true)
@Composable
private fun ImtwolSnackbarMultilineActionLightPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = ImtwolTheme.colors.background) {
            ImtwolSnackbar(
                snackbarData =
                    PreviewSnackbarData(
                        message =
                            stringResource(
                                id = R.string.error_send_local_network_permission_required,
                            ),
                        actionLabel = stringResource(id = R.string.action_open_settings),
                    ),
            )
        }
    }
}

@Preview(name = "Multiline Action Dark (EN)", locale = "en", showBackground = true)
@Preview(name = "Multiline Action Dark (KO)", locale = "ko", showBackground = true)
@Composable
private fun ImtwolSnackbarMultilineActionDarkPreview() {
    ImtwolTheme(themeMode = ThemeMode.DARK) {
        Surface(color = ImtwolTheme.colors.background) {
            ImtwolSnackbar(
                snackbarData =
                    PreviewSnackbarData(
                        message =
                            stringResource(
                                id = R.string.error_send_local_network_permission_required,
                            ),
                        actionLabel = stringResource(id = R.string.action_open_settings),
                    ),
            )
        }
    }
}

@Preview(
    name = "Multiline Large Font (EN)",
    locale = "en",
    fontScale = 1.8f,
    showBackground = true,
)
@Preview(
    name = "Multiline Large Font (KO)",
    locale = "ko",
    fontScale = 1.8f,
    showBackground = true,
)
@Composable
private fun ImtwolSnackbarMultilineLargeFontPreview() {
    ImtwolTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = ImtwolTheme.colors.background) {
            ImtwolSnackbar(
                snackbarData =
                    PreviewSnackbarData(
                        message =
                            stringResource(
                                id = R.string.error_send_local_network_permission_required,
                            ),
                        actionLabel = stringResource(id = R.string.action_open_settings),
                    ),
            )
        }
    }
}

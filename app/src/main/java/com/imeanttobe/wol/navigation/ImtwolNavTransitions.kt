package com.imeanttobe.wol.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt

internal const val SHARED_AXIS_X_DURATION_MILLIS = 300
internal const val SHARED_AXIS_X_FADE_OUT_MILLIS = 90
internal const val SHARED_AXIS_X_FADE_IN_MILLIS = 210
internal const val SHARED_AXIS_X_SLIDE_FRACTION = 0.25f

internal fun calculateSharedAxisOffsetPx(
    fullWidthPx: Int,
    isForward: Boolean,
    isIncoming: Boolean,
    isRtl: Boolean,
): Int {
    if (fullWidthPx <= 0) return 0
    val distancePx = (fullWidthPx * SHARED_AXIS_X_SLIDE_FRACTION).roundToInt()
    val directionSign = if (isRtl) -1 else 1
    val travelSign = if (isForward == isIncoming) 1 else -1
    return distancePx * directionSign * travelSign
}

internal fun sharedAxisXPushTransition(layoutDirection: LayoutDirection): ContentTransform {
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val enter =
        slideInHorizontally(
            animationSpec = tween(durationMillis = SHARED_AXIS_X_DURATION_MILLIS, easing = FastOutSlowInEasing),
            initialOffsetX = { fullWidth ->
                calculateSharedAxisOffsetPx(
                    fullWidthPx = fullWidth,
                    isForward = true,
                    isIncoming = true,
                    isRtl = isRtl,
                )
            },
        ) +
            fadeIn(
                animationSpec =
                    tween(
                        durationMillis = SHARED_AXIS_X_FADE_IN_MILLIS,
                        delayMillis = SHARED_AXIS_X_FADE_OUT_MILLIS,
                        easing = LinearOutSlowInEasing,
                    ),
            )
    val exit =
        slideOutHorizontally(
            animationSpec = tween(durationMillis = SHARED_AXIS_X_DURATION_MILLIS, easing = FastOutSlowInEasing),
            targetOffsetX = { fullWidth ->
                calculateSharedAxisOffsetPx(
                    fullWidthPx = fullWidth,
                    isForward = true,
                    isIncoming = false,
                    isRtl = isRtl,
                )
            },
        ) +
            fadeOut(
                animationSpec =
                    tween(
                        durationMillis = SHARED_AXIS_X_FADE_OUT_MILLIS,
                        easing = FastOutLinearInEasing,
                    ),
            )
    return enter togetherWith exit
}

internal fun sharedAxisXPopTransition(layoutDirection: LayoutDirection): ContentTransform {
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val enter =
        slideInHorizontally(
            animationSpec = tween(durationMillis = SHARED_AXIS_X_DURATION_MILLIS, easing = FastOutSlowInEasing),
            initialOffsetX = { fullWidth ->
                calculateSharedAxisOffsetPx(
                    fullWidthPx = fullWidth,
                    isForward = false,
                    isIncoming = true,
                    isRtl = isRtl,
                )
            },
        ) +
            fadeIn(
                animationSpec =
                    tween(
                        durationMillis = SHARED_AXIS_X_FADE_IN_MILLIS,
                        delayMillis = SHARED_AXIS_X_FADE_OUT_MILLIS,
                        easing = LinearOutSlowInEasing,
                    ),
            )
    val exit =
        slideOutHorizontally(
            animationSpec = tween(durationMillis = SHARED_AXIS_X_DURATION_MILLIS, easing = FastOutSlowInEasing),
            targetOffsetX = { fullWidth ->
                calculateSharedAxisOffsetPx(
                    fullWidthPx = fullWidth,
                    isForward = false,
                    isIncoming = false,
                    isRtl = isRtl,
                )
            },
        ) +
            fadeOut(
                animationSpec =
                    tween(
                        durationMillis = SHARED_AXIS_X_FADE_OUT_MILLIS,
                        easing = FastOutLinearInEasing,
                    ),
            )
    return enter togetherWith exit
}

internal fun sharedAxisXPredictivePopTransition(layoutDirection: LayoutDirection): ContentTransform {
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val enter =
        slideInHorizontally(
            animationSpec = tween(durationMillis = SHARED_AXIS_X_DURATION_MILLIS, easing = LinearEasing),
            initialOffsetX = { fullWidth ->
                calculateSharedAxisOffsetPx(
                    fullWidthPx = fullWidth,
                    isForward = false,
                    isIncoming = true,
                    isRtl = isRtl,
                )
            },
        ) +
            fadeIn(
                animationSpec = tween(durationMillis = SHARED_AXIS_X_DURATION_MILLIS, easing = LinearEasing),
            )
    val exit =
        slideOutHorizontally(
            animationSpec = tween(durationMillis = SHARED_AXIS_X_DURATION_MILLIS, easing = LinearEasing),
            targetOffsetX = { fullWidth ->
                calculateSharedAxisOffsetPx(
                    fullWidthPx = fullWidth,
                    isForward = false,
                    isIncoming = false,
                    isRtl = isRtl,
                )
            },
        ) +
            fadeOut(
                animationSpec = tween(durationMillis = SHARED_AXIS_X_DURATION_MILLIS, easing = LinearEasing),
            )
    return enter togetherWith exit
}

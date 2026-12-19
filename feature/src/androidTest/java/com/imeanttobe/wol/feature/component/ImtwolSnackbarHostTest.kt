package com.imeanttobe.wol.feature.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class ImtwolSnackbarHostTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var hostState: SnackbarHostState
    private lateinit var scope: CoroutineScope

    @Test
    fun multilineSnackbarWithActionHasSymmetricVerticalMargins() {
        setHostContent()
        showSnackbar(
            message = "로컬 네트워크 기기를 깨우려면 로컬 네트워크 접근 권한이 필요합니다. 앱 설정에서 권한을 허용한 뒤 다시 시도해 주세요.",
            actionLabel = "설정 열기",
        )

        val surfaceBounds =
            compose
                .onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
        val messageBounds =
            compose
                .onNodeWithTag(IMTWOL_SNACKBAR_MESSAGE_TAG)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()

        val topMarginDp = (messageBounds.top - surfaceBounds.top).value
        val bottomMarginDp = (surfaceBounds.bottom - messageBounds.bottom).value
        assertTrue(
            "Expected symmetric vertical padding (top=$topMarginDp, bottom=$bottomMarginDp)",
            abs(topMarginDp - bottomMarginDp) <= 1f,
        )
        assertTrue(
            "Expected vertical padding near 14dp (top=$topMarginDp, bottom=$bottomMarginDp)",
            topMarginDp in 12f..16f && bottomMarginDp in 12f..16f,
        )
    }

    @Test
    fun singleLineSnackbarWithActionHasSymmetricVerticalMargins() {
        setHostContent()
        showSnackbar(
            message = "집 데스크톱 기록을 삭제했습니다.",
            actionLabel = "실행 취소",
        )

        val surfaceBounds =
            compose
                .onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
        val messageBounds =
            compose
                .onNodeWithTag(IMTWOL_SNACKBAR_MESSAGE_TAG)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()

        val topMarginDp = (messageBounds.top - surfaceBounds.top).value
        val bottomMarginDp = (surfaceBounds.bottom - messageBounds.bottom).value
        assertTrue(
            "Expected symmetric single-line vertical padding (top=$topMarginDp, bottom=$bottomMarginDp)",
            abs(topMarginDp - bottomMarginDp) <= 1f,
        )
        assertTrue(
            "Expected vertical padding near 14dp (top=$topMarginDp, bottom=$bottomMarginDp)",
            topMarginDp in 12f..16f && bottomMarginDp in 12f..16f,
        )
    }

    @Test
    fun actionButtonClickReturnsActionPerformed() {
        setHostContent()
        var result: SnackbarResult? = null
        showSnackbar(
            message = "집 데스크톱 기록을 삭제했습니다.",
            actionLabel = "실행 취소",
            onResult = { result = it },
        )

        compose
            .onNodeWithTag(IMTWOL_SNACKBAR_ACTION_TAG)
            .assertIsDisplayed()
            .performClick()
        compose.waitForIdle()

        assertEquals(SnackbarResult.ActionPerformed, result)
        compose.onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG).assertDoesNotExist()
    }

    @Test
    fun swipingLeftAndRightDismissesAndResetsStateForNextSnackbar() {
        setHostContent()
        var firstResult: SnackbarResult? = null
        showSnackbar(
            message = "첫 번째 스낵바",
            actionLabel = "실행 취소",
            onResult = { firstResult = it },
        )

        val initialBounds =
            compose
                .onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()

        compose
            .onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG)
            .performTouchInput { swipeRight() }
        compose.waitForIdle()

        assertEquals(SnackbarResult.Dismissed, firstResult)
        compose.onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG).assertDoesNotExist()

        // Second snackbar should start centered with zero residual offset and support left swipe.
        var secondResult: SnackbarResult? = null
        showSnackbar(
            message = "두 번째 스낵바",
            actionLabel = "설정 열기",
            onResult = { secondResult = it },
        )

        val secondBounds =
            compose
                .onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
        assertEquals(initialBounds.left.value, secondBounds.left.value, 1f)

        compose
            .onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG)
            .performTouchInput { swipeLeft() }
        compose.waitForIdle()

        assertEquals(SnackbarResult.Dismissed, secondResult)
        compose.onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG).assertDoesNotExist()
    }

    @Test
    fun shortSwipeSnapsBackAndAllowsSubsequentActionClick() {
        setHostContent()
        var result: SnackbarResult? = null
        showSnackbar(
            message = "짧은 스와이프 복귀 테스트",
            actionLabel = "실행 취소",
            onResult = { result = it },
        )

        val initialBounds =
            compose
                .onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()

        compose
            .onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG)
            .performTouchInput {
                down(center)
                moveTo(Offset(center.x + width * 0.12f, center.y), delayMillis = 300L)
                up()
            }
        compose.waitForIdle()

        val snappedBounds =
            compose
                .onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
        assertEquals(initialBounds.left.value, snappedBounds.left.value, 1f)
        assertEquals(null, result)

        compose.onNodeWithTag(IMTWOL_SNACKBAR_ACTION_TAG).performClick()
        compose.waitForIdle()
        assertEquals(SnackbarResult.ActionPerformed, result)
    }

    @Test
    fun swipingRightInRtlMovesPhysicallyRightAndDismisses() {
        setHostContent(layoutDirection = LayoutDirection.Rtl)
        var result: SnackbarResult? = null
        showSnackbar(
            message = "RTL 스와이프 테스트",
            actionLabel = "실행 취소",
            onResult = { result = it },
        )

        val initialLeft =
            compose
                .onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
                .left

        compose.mainClock.autoAdvance = false
        try {
            compose
                .onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG)
                .performTouchInput {
                    down(center)
                    moveTo(Offset(center.x + width * 0.45f, center.y), delayMillis = 300L)
                    up()
                }
            compose.mainClock.advanceTimeBy(48L)

            val dismissingLeft =
                compose
                    .onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG)
                    .getUnclippedBoundsInRoot()
                    .left
            assertTrue(
                "Expected positive physical X displacement in RTL (initial=$initialLeft, dismissing=$dismissingLeft)",
                dismissingLeft > initialLeft,
            )

            compose.mainClock.advanceTimeBy(500L)
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.waitForIdle()

        assertEquals(SnackbarResult.Dismissed, result)
        compose.onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG).assertDoesNotExist()
    }

    @Test
    fun actionButtonIsDisabledDuringDismissAnimation() {
        setHostContent()
        var result: SnackbarResult? = null
        showSnackbar(
            message = "퇴장 중 액션 비활성 테스트",
            actionLabel = "실행 취소",
            onResult = { result = it },
        )

        compose.mainClock.autoAdvance = false
        try {
            compose
                .onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG)
                .performTouchInput {
                    down(center)
                    moveTo(Offset(center.x + width * 0.5f, center.y), delayMillis = 300L)
                    up()
                }
            compose.mainClock.advanceTimeBy(32L)

            compose.onNodeWithTag(IMTWOL_SNACKBAR_ACTION_TAG).assertIsNotEnabled()
            compose.mainClock.advanceTimeBy(500L)
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.waitForIdle()

        assertEquals(SnackbarResult.Dismissed, result)
        compose.onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG).assertDoesNotExist()
    }

    @Test
    fun accessibilityDismissActionDismissesSnackbar() {
        setHostContent()
        var result: SnackbarResult? = null
        showSnackbar(
            message = "접근성 닫기 테스트",
            onResult = { result = it },
        )

        compose
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
            .performSemanticsAction(SemanticsActions.Dismiss)
        compose.waitForIdle()

        assertEquals(SnackbarResult.Dismissed, result)
        compose.onNodeWithTag(IMTWOL_SNACKBAR_SURFACE_TAG).assertDoesNotExist()
    }

    private fun setHostContent(layoutDirection: LayoutDirection = LayoutDirection.Ltr) {
        hostState = SnackbarHostState()
        compose.setContent {
            scope = rememberCoroutineScope()
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                ImtwolTheme {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        ImtwolSnackbarHost(hostState = hostState)
                    }
                }
            }
        }
    }

    private fun showSnackbar(
        message: String,
        actionLabel: String? = null,
        onResult: (SnackbarResult) -> Unit = {},
    ) {
        compose.runOnIdle {
            scope.launch {
                val result =
                    hostState.showSnackbar(
                        message = message,
                        actionLabel = actionLabel,
                        duration = SnackbarDuration.Indefinite,
                    )
                onResult(result)
            }
        }
        compose.waitForIdle()
    }
}

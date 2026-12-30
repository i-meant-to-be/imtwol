package com.imeanttobe.wol

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.animation.AccelerateInterpolator
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.core.animation.doOnCancel
import androidx.core.animation.doOnEnd
import androidx.core.os.LocaleListCompat
import androidx.core.splashscreen.SplashScreen
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.imeanttobe.wol.ad.AdConsentSession
import com.imeanttobe.wol.ad.AdMobBanner
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.splash.SplashContent
import com.imeanttobe.wol.feature.splash.SplashEffect
import com.imeanttobe.wol.feature.splash.SplashViewModel
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import com.imeanttobe.wol.feature.theme.isDarkTheme
import com.imeanttobe.wol.navigation.ImtwolNavDisplay
import com.imeanttobe.wol.notification.ScheduledWolNotificationContract
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val splashViewModel: SplashViewModel by viewModels()
    private var pendingOpenRecentHistory by mutableStateOf(false)
    private var splashExitAnimator: ObjectAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val splashUiStateFlow = splashViewModel.uiState
        splashScreen.setKeepOnScreenCondition {
            splashUiStateFlow.value.isLoading
        }
        configureSplashExitAnimation(splashScreen)
        viewModel.syncAppLanguage()
        pendingOpenRecentHistory =
            savedInstanceState?.getBoolean(
                KEY_PENDING_OPEN_RECENT_HISTORY,
                false,
            ) ?: ScheduledWolNotificationContract.shouldOpenRecentHistory(intent)
        setContent {
            MainActivityContent(app = application as ImtwolApplication)
        }
    }

    @Composable
    private fun MainActivityContent(app: ImtwolApplication) {
        val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
        val isAdsAllowedByApp by viewModel.isAdsAllowedByApp.collectAsStateWithLifecycle()
        val consentState by app.adConsentManager.state.collectAsStateWithLifecycle()
        val splashUiState by splashViewModel.uiState.collectAsStateWithLifecycle()
        val darkTheme = themeMode.isDarkTheme(isSystemInDarkTheme())
        var pendingStartupSnackbarMessage by remember { mutableStateOf<UiText?>(null) }

        val shouldRunConsentFlow =
            !app.adsDisabledForInstrumentation && splashUiState.isReadyForMain && isAdsAllowedByApp
        val canRenderAdBanner = shouldRunConsentFlow && consentState.canRequestAds
        val isAdPrivacyOptionsRequired = shouldRunConsentFlow && consentState.isPrivacyOptionsRequired
        val consentSession =
            rememberManagedAdConsentSession(
                app = app,
                isReadyForMain = splashUiState.isReadyForMain,
                shouldRunConsentFlow = shouldRunConsentFlow,
            )
        val currentCanRenderAdBanner by rememberUpdatedState(canRenderAdBanner)
        val adBannerContent: @Composable (Boolean) -> Unit =
            remember(app) {
                { isImeVisible ->
                    if (currentCanRenderAdBanner) {
                        AdMobBanner(isImeVisible, app.adMobInitializer)
                    }
                }
            }

        LaunchedEffect(splashViewModel) {
            splashViewModel.effect.collect { effect ->
                when (effect) {
                    is SplashEffect.NavigateToMain -> {
                        pendingStartupSnackbarMessage = effect.initialSnackbarMessage
                    }
                }
            }
        }

        DisposableEffect(darkTheme) {
            enableEdgeToEdge(
                statusBarStyle =
                    SystemBarStyle.auto(
                        lightScrim = Color.TRANSPARENT,
                        darkScrim = Color.TRANSPARENT,
                        detectDarkMode = { darkTheme },
                    ),
                navigationBarStyle =
                    SystemBarStyle.auto(
                        lightScrim = DEFAULT_LIGHT_SCRIM,
                        darkScrim = DEFAULT_DARK_SCRIM,
                        detectDarkMode = { darkTheme },
                    ),
            )
            onDispose {}
        }

        ImtwolTheme(themeMode = themeMode) {
            when {
                splashUiState.isReadyForMain -> {
                    ImtwolNavDisplay(
                        adBannerContent = adBannerContent,
                        isAdPrivacyOptionsRequired = isAdPrivacyOptionsRequired,
                        onClickAdPrivacyOptions = {
                            consentSession?.let { app.adConsentManager.showPrivacyOptionsForm(it) }
                        },
                        initialSnackbarMessage = pendingStartupSnackbarMessage,
                        onInitialSnackbarConsumed = { pendingStartupSnackbarMessage = null },
                        shouldOpenRecentHistory = pendingOpenRecentHistory,
                        onOpenRecentHistoryConsumed = { pendingOpenRecentHistory = false },
                    )
                }

                splashUiState.isCorruptionDialogVisible -> {
                    SplashContent(
                        uiState = splashUiState,
                        onIntent = splashViewModel::onIntent,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.syncAppLanguage()
    }

    override fun onLocalesChanged(locales: LocaleListCompat) {
        super.onLocalesChanged(locales)
        viewModel.syncAppLanguage()
        (application as ImtwolApplication).ensureNotificationChannel()
    }

    override fun onDestroy() {
        splashExitAnimator?.cancel()
        splashExitAnimator = null
        super.onDestroy()
    }

    @Composable
    private fun rememberManagedAdConsentSession(
        app: ImtwolApplication,
        isReadyForMain: Boolean,
        shouldRunConsentFlow: Boolean,
    ): AdConsentSession? {
        val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
        val isHostStarted = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
        // adsDisabledForInstrumentation은 Activity 생성 전 테스트 러너가 고정하는 프로세스 플래그임.
        val consentSession =
            remember(this, app) {
                if (app.adsDisabledForInstrumentation) {
                    null
                } else {
                    app.createAdConsentSession(this)
                }
            }
        DisposableEffect(consentSession) {
            onDispose {
                consentSession?.let { app.adConsentManager.onHostDisposed(it) }
            }
        }
        LaunchedEffect(isReadyForMain, shouldRunConsentFlow, consentSession, isHostStarted) {
            if (!isReadyForMain) {
                return@LaunchedEffect
            }
            if (!shouldRunConsentFlow) {
                app.adConsentManager.onAdsDisabled()
            } else if (isHostStarted) {
                consentSession?.let { app.adConsentManager.requestConsentIfNeeded(it) }
            }
        }
        return consentSession
    }

    private fun configureSplashExitAnimation(splashScreen: SplashScreen) {
        splashScreen.setOnExitAnimationListener { splashScreenView ->
            if (!ValueAnimator.areAnimatorsEnabled()) {
                splashScreenView.remove()
                return@setOnExitAnimationListener
            }
            var isRemoved = false
            val removeOnce = {
                if (!isRemoved) {
                    isRemoved = true
                    splashExitAnimator = null
                    splashScreenView.remove()
                }
            }
            splashExitAnimator?.cancel()
            splashExitAnimator =
                ObjectAnimator
                    .ofFloat(splashScreenView.view, View.ALPHA, 1f, 0f)
                    .apply {
                        duration = SPLASH_EXIT_FADE_DURATION_MILLIS
                        interpolator = AccelerateInterpolator()
                        doOnEnd { removeOnce() }
                        doOnCancel { removeOnce() }
                        start()
                    }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_PENDING_OPEN_RECENT_HISTORY, pendingOpenRecentHistory)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        if (ScheduledWolNotificationContract.shouldOpenRecentHistory(intent)) pendingOpenRecentHistory = true
    }

    private companion object {
        const val SPLASH_EXIT_FADE_DURATION_MILLIS = 220L
        const val KEY_PENDING_OPEN_RECENT_HISTORY = "pending_open_recent_history"
        val DEFAULT_LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DEFAULT_DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}

package com.imeanttobe.wol

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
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
import androidx.compose.runtime.setValue
import androidx.core.animation.doOnCancel
import androidx.core.animation.doOnEnd
import androidx.core.os.LocaleListCompat
import androidx.core.splashscreen.SplashScreen
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imeanttobe.wol.ad.AdMobBanner
import com.imeanttobe.wol.feature.common.UiText
import com.imeanttobe.wol.feature.splash.SplashContent
import com.imeanttobe.wol.feature.splash.SplashEffect
import com.imeanttobe.wol.feature.splash.SplashViewModel
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import com.imeanttobe.wol.feature.theme.isDarkTheme
import com.imeanttobe.wol.navigation.ImtwolNavDisplay
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val splashViewModel: SplashViewModel by viewModels()
    private var splashExitAnimator: ObjectAnimator? = null

    private val adBannerContent: @Composable (Boolean) -> Unit by lazy {
        val app = application as ImtwolApplication
        // #61에서 릴리스의 광고 허용 여부를 UMP 동의 상태에 연결한다.
        if (BuildConfig.DEBUG && !app.adsDisabledForInstrumentation) {
            { isImeVisible -> AdMobBanner(isImeVisible, app.adMobInitializer) }
        } else {
            {}
        }
    }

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
        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val splashUiState by splashUiStateFlow.collectAsStateWithLifecycle()
            val darkTheme = themeMode.isDarkTheme(isSystemInDarkTheme())
            var pendingStartupSnackbarMessage by remember { mutableStateOf<UiText?>(null) }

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
                            initialSnackbarMessage = pendingStartupSnackbarMessage,
                            onInitialSnackbarConsumed = { pendingStartupSnackbarMessage = null },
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
    }

    override fun onResume() {
        super.onResume()
        viewModel.syncAppLanguage()
    }

    override fun onLocalesChanged(locales: LocaleListCompat) {
        super.onLocalesChanged(locales)
        viewModel.syncAppLanguage()
    }

    override fun onDestroy() {
        splashExitAnimator?.cancel()
        splashExitAnimator = null
        super.onDestroy()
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

    private companion object {
        const val SPLASH_EXIT_FADE_DURATION_MILLIS = 220L
        val DEFAULT_LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DEFAULT_DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}

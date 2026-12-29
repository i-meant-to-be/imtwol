package com.imeanttobe.wol.ad

import android.content.Context
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnAttach
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.imeanttobe.wol.BuildConfig
import com.imeanttobe.wol.feature.theme.ImtwolTheme

/** 설정과 저장 모드가 허용한 슬롯에서 초기화를 기다린 뒤 배너를 구성한다. */
@Composable
internal fun AdMobBanner(
    isImeVisible: Boolean,
    initializer: AdMobInitializer,
    modifier: Modifier = Modifier,
    createBanner: (Context, AdSize) -> BannerAd = ::GoogleBannerAd,
) {
    var isReady by remember(initializer) { mutableStateOf(false) }
    LaunchedEffect(initializer) {
        isReady = initializer.awaitReady()
    }
    if (isReady) {
        val context = LocalContext.current
        val configuration = LocalConfiguration.current
        BoxWithConstraints(modifier.fillMaxWidth()) {
            val widthDp = maxWidth.value.toInt()
            if (widthDp > 0) {
                val adSize =
                    remember(context, widthDp, configuration.orientation) {
                        smallAdaptiveBannerSize(context, widthDp)
                    }
                if (adSize.height > 0) {
                    key(context, adSize, configuration.orientation) {
                        BannerHost(isImeVisible, adSize.height.dp) { bannerContext ->
                            createBanner(bannerContext, adSize)
                        }
                    }
                }
            }
        }
    }
}

// 기존 소형 배너의 높이 정책을 유지한다.
@Suppress("DEPRECATION")
private fun smallAdaptiveBannerSize(
    context: Context,
    widthDp: Int,
): AdSize = AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp)

@Composable
internal fun BannerHost(
    isImeVisible: Boolean,
    bannerHeight: Dp,
    modifier: Modifier = Modifier,
    createBanner: (Context) -> BannerAd,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var banner by remember(context, lifecycle) { mutableStateOf<BannerAd?>(null) }
    var isLoaded by remember(context, lifecycle) { mutableStateOf(false) }
    val isLifecycleResumed = rememberIsLifecycleResumed(lifecycle)

    DisposableEffect(context, lifecycle) {
        val current = createBanner(context)
        banner = current
        onDispose {
            banner = null
            current.destroy()
        }
    }

    val current = banner ?: return
    val isVisible = isLoaded && !isImeVisible
    val shouldBeActive = isLifecycleResumed && !(isLoaded && isImeVisible)
    LaunchedEffect(current, shouldBeActive) {
        if (shouldBeActive) {
            current.resume()
        } else {
            current.pause()
        }
    }
    Column(modifier.fillMaxWidth().background(ImtwolTheme.colors.background)) {
        key(current) {
            AndroidView(
                factory = {
                    current.view.apply {
                        visibility = View.INVISIBLE
                        doOnAttach {
                            if (banner === current) {
                                current.load { loaded ->
                                    if (banner === current && loaded) {
                                        isLoaded = true
                                    }
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(if (isVisible) bannerHeight else 0.dp),
                update = { it.visibility = if (isVisible) View.VISIBLE else View.INVISIBLE },
            )
        }
        if (isVisible) {
            HorizontalDivider(color = ImtwolTheme.colors.divider)
        }
    }
}

@Composable
private fun rememberIsLifecycleResumed(lifecycle: Lifecycle): Boolean {
    var isResumed by remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycle) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> isResumed = true
                    Lifecycle.Event.ON_PAUSE -> isResumed = false
                    else -> Unit
                }
            }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return isResumed
}

internal interface BannerAd {
    val view: View

    fun load(onResult: (Boolean) -> Unit)

    fun resume()

    fun pause()

    fun destroy()
}

private class GoogleBannerAd(
    context: Context,
    adSize: AdSize,
) : BannerAd {
    override val view =
        AdView(context).apply {
            adUnitId = BuildConfig.ADMOB_BANNER_AD_UNIT_ID
            setAdSize(adSize)
        }

    override fun load(onResult: (Boolean) -> Unit) {
        view.adListener =
            object : AdListener() {
                override fun onAdLoaded() = onResult(true)

                override fun onAdFailedToLoad(error: LoadAdError) = onResult(false)
            }
        view.loadAd(AdRequest.Builder().build())
    }

    override fun resume() = view.resume()

    override fun pause() = view.pause()

    override fun destroy() {
        view.adListener = object : AdListener() {}
        view.destroy()
    }
}

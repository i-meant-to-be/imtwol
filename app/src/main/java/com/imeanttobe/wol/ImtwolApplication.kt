package com.imeanttobe.wol

import android.app.Application
import com.google.android.gms.ads.MobileAds
import com.imeanttobe.wol.ad.AdMobInitializer
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@HiltAndroidApp
class ImtwolApplication : Application() {
    internal var adsDisabledForInstrumentation = false

    // 앱 조립 지점에서 프로세스 수명의 초기화 스코프를 구성한다.
    @Suppress("InjectDispatcher")
    internal val adMobInitializer by lazy {
        AdMobInitializer(CoroutineScope(SupervisorJob() + Dispatchers.IO)) { onReady ->
            MobileAds.initialize(this) { onReady() }
        }
    }
}

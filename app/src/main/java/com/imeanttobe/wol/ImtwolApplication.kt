package com.imeanttobe.wol

import android.app.Activity
import android.app.Application
import com.google.android.gms.ads.MobileAds
import com.imeanttobe.wol.ad.AdConsentManager
import com.imeanttobe.wol.ad.AdConsentSession
import com.imeanttobe.wol.ad.AdMobInitializer
import com.imeanttobe.wol.ad.GoogleAdConsentSession
import com.imeanttobe.wol.domain.repository.AppLanguageRepository
import com.imeanttobe.wol.notification.ScheduledWolNotificationPlatformGateway
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Inject

@HiltAndroidApp
class ImtwolApplication : Application() {
    internal var adsDisabledForInstrumentation = false

    internal val adConsentManager by lazy { AdConsentManager() }

    @Inject lateinit var appLanguageRepository: AppLanguageRepository

    @Inject lateinit var notificationPlatformGateway: ScheduledWolNotificationPlatformGateway

    // 앱 조립 지점에서 프로세스 수명의 초기화 스코프를 구성한다.
    @Suppress("InjectDispatcher")
    internal val adMobInitializer by lazy {
        AdMobInitializer(CoroutineScope(SupervisorJob() + Dispatchers.IO)) { onReady ->
            MobileAds.initialize(this) { onReady() }
        }
    }

    internal fun createAdConsentSession(activity: Activity): AdConsentSession = GoogleAdConsentSession(activity)

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    internal fun ensureNotificationChannel() {
        appLanguageRepository.syncAppLanguage()
        notificationPlatformGateway.ensureChannel(appLanguage = appLanguageRepository.appLanguage.value)
    }
}

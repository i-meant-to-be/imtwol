package com.imeanttobe.wol.ad

import android.app.Activity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.imeanttobe.wol.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class AdConsentState(
    val canRequestAds: Boolean = false,
    val isPrivacyOptionsRequired: Boolean = false,
)

internal interface AdConsentSession {
    val canRequestAds: Boolean
    val isPrivacyOptionsRequired: Boolean
    val isHostActive: Boolean

    fun requestConsentInfoUpdate(
        onSuccess: () -> Unit,
        onFailure: () -> Unit,
    )

    fun loadAndShowConsentFormIfRequired(onDismissed: (succeeded: Boolean) -> Unit)

    fun showPrivacyOptionsForm(onDismissed: () -> Unit)
}

/** 광고 허용 상태와 UMP 동의 동기화 수명주기를 메인 스레드에서 조정한다. */
internal class AdConsentManager {
    private val _state = MutableStateFlow(AdConsentState())
    val state: StateFlow<AdConsentState> = _state.asStateFlow()

    private var isAdsCurrentlyAllowed = false
    private var hasCompletedSync = false
    private var syncGeneration = 0L
    private var activeConsentRequestSession: AdConsentSession? = null
    private var activePrivacyFormSession: AdConsentSession? = null

    fun requestConsentIfNeeded(session: AdConsentSession) {
        if (!session.isHostActive) {
            return
        }
        isAdsCurrentlyAllowed = true
        if (hasCompletedSync || activeConsentRequestSession?.isHostActive == true) {
            return
        }

        publishState(session)
        val generation = syncGeneration
        activeConsentRequestSession = session

        session.requestConsentInfoUpdate(
            onSuccess = { handleConsentUpdateSuccess(session, generation) },
            onFailure = { handleConsentUpdateFailure(session, generation) },
        )
    }

    fun showPrivacyOptionsForm(session: AdConsentSession) {
        if (!isAdsCurrentlyAllowed || activePrivacyFormSession?.isHostActive == true || !session.isHostActive) {
            return
        }

        val generation = syncGeneration
        activePrivacyFormSession = session

        session.showPrivacyOptionsForm {
            if (activePrivacyFormSession === session) {
                activePrivacyFormSession = null
            }
            if (generation == syncGeneration && isAdsCurrentlyAllowed) {
                publishState(session)
            }
        }
    }

    fun onHostDisposed(session: AdConsentSession) {
        if (activeConsentRequestSession === session) {
            activeConsentRequestSession = null
        }
        if (activePrivacyFormSession === session) {
            activePrivacyFormSession = null
        }
    }

    fun onAdsDisabled() {
        isAdsCurrentlyAllowed = false
        hasCompletedSync = false
        activeConsentRequestSession = null
        activePrivacyFormSession = null
        syncGeneration += 1L
        _state.value = AdConsentState()
    }

    private fun handleConsentUpdateSuccess(
        session: AdConsentSession,
        generation: Long,
    ) {
        if (generation != syncGeneration || activeConsentRequestSession !== session) {
            return
        }
        if (!session.isHostActive) {
            activeConsentRequestSession = null
            publishState(session)
            return
        }
        session.loadAndShowConsentFormIfRequired { succeeded ->
            if (generation != syncGeneration || activeConsentRequestSession !== session) {
                return@loadAndShowConsentFormIfRequired
            }
            activeConsentRequestSession = null
            hasCompletedSync = succeeded
            publishState(session)
        }
    }

    private fun handleConsentUpdateFailure(
        session: AdConsentSession,
        generation: Long,
    ) {
        if (generation != syncGeneration || activeConsentRequestSession !== session) {
            return
        }
        activeConsentRequestSession = null
        hasCompletedSync = true
        publishState(session)
    }

    private fun publishState(session: AdConsentSession) {
        _state.value =
            AdConsentState(
                canRequestAds = session.canRequestAds,
                isPrivacyOptionsRequired = session.isPrivacyOptionsRequired,
            )
    }
}

/** Activity와 Google UMP SDK 호출을 연결하며 예외 시 fail-closed로 보호한다. */
internal class GoogleAdConsentSession(
    private val activity: Activity,
) : AdConsentSession {
    private val consentInformation: ConsentInformation by lazy {
        UserMessagingPlatform.getConsentInformation(activity.applicationContext)
    }

    override val canRequestAds: Boolean
        get() =
            // SDK 조회 예외는 광고 비활성(fail-closed)으로 처리한다.
            @Suppress("TooGenericExceptionCaught")
            try {
                consentInformation.canRequestAds()
            } catch (_: Exception) {
                false
            }

    override val isPrivacyOptionsRequired: Boolean
        get() =
            // SDK 조회 예외는 옵션 비노출(fail-closed)로 처리한다.
            @Suppress("TooGenericExceptionCaught")
            try {
                consentInformation.privacyOptionsRequirementStatus ==
                    ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
            } catch (_: Exception) {
                false
            }

    override val isHostActive: Boolean
        get() {
            if (activity.isFinishing || activity.isDestroyed) {
                return false
            }
            val lifecycleOwner = activity as? LifecycleOwner
            return lifecycleOwner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) ?: true
        }

    override fun requestConsentInfoUpdate(
        onSuccess: () -> Unit,
        onFailure: () -> Unit,
    ) {
        // UMP 요청 예외로 핵심 WoL 기능이 중단되지 않도록 실패 콜백으로 폴백한다.
        @Suppress("TooGenericExceptionCaught")
        try {
            consentInformation.requestConsentInfoUpdate(
                activity,
                buildConsentRequestParameters(),
                { onSuccess() },
                { onFailure() },
            )
        } catch (_: Exception) {
            onFailure()
        }
    }

    override fun loadAndShowConsentFormIfRequired(onDismissed: (succeeded: Boolean) -> Unit) {
        // UMP 폼 표시 예외로 핵심 WoL 기능이 중단되지 않도록 종료 콜백을 보장한다.
        @Suppress("TooGenericExceptionCaught")
        try {
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                onDismissed(formError == null)
            }
        } catch (_: Exception) {
            onDismissed(false)
        }
    }

    override fun showPrivacyOptionsForm(onDismissed: () -> Unit) {
        // 개인정보 옵션 폼 예외로 앱이 중단되지 않도록 종료 콜백을 보장한다.
        @Suppress("TooGenericExceptionCaught")
        try {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) {
                onDismissed()
            }
        } catch (_: Exception) {
            onDismissed()
        }
    }

    private fun buildConsentRequestParameters(): ConsentRequestParameters {
        val builder = ConsentRequestParameters.Builder()
        if (BuildConfig.DEBUG && BuildConfig.UMP_DEBUG_FORCE_EEA) {
            val debugSettingsBuilder =
                ConsentDebugSettings
                    .Builder(activity)
                    .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
            if (BuildConfig.UMP_DEBUG_TEST_DEVICE_HASHED_ID.isNotEmpty()) {
                debugSettingsBuilder.addTestDeviceHashedId(BuildConfig.UMP_DEBUG_TEST_DEVICE_HASHED_ID)
            }
            builder.setConsentDebugSettings(debugSettingsBuilder.build())
        }
        return builder.build()
    }
}

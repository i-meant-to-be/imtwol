package com.imeanttobe.wol.ad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdConsentManagerTest {
    @Test
    fun initialStateIsFailClosed() {
        val manager = AdConsentManager()
        assertEquals(
            AdConsentState(canRequestAds = false, isPrivacyOptionsRequired = false),
            manager.state.value,
        )
    }

    @Test
    fun successfulConsentFlowPublishesUpdatedStateAndSkipsDuplicateSync() {
        val manager = AdConsentManager()
        val session = FakeAdConsentSession(canRequestAds = false, isPrivacyOptionsRequired = false)

        manager.requestConsentIfNeeded(session)
        manager.requestConsentIfNeeded(session)
        assertEquals(1, session.updateCalls)

        session.canRequestAds = true
        session.isPrivacyOptionsRequired = true
        session.completeUpdateSuccess()
        assertEquals(1, session.consentFormCalls)

        session.dismissConsentForm()
        assertEquals(
            AdConsentState(canRequestAds = true, isPrivacyOptionsRequired = true),
            manager.state.value,
        )

        manager.requestConsentIfNeeded(session)
        assertEquals(1, session.updateCalls)
        assertEquals(1, session.consentFormCalls)
    }

    @Test
    fun failedConsentUpdateFallsBackToCachedStateWithoutThrowing() {
        val manager = AdConsentManager()
        val session = FakeAdConsentSession(canRequestAds = true, isPrivacyOptionsRequired = true)

        manager.requestConsentIfNeeded(session)
        assertEquals(
            AdConsentState(canRequestAds = true, isPrivacyOptionsRequired = true),
            manager.state.value,
        )

        session.completeUpdateFailure()
        assertEquals(0, session.consentFormCalls)
        assertEquals(
            AdConsentState(canRequestAds = true, isPrivacyOptionsRequired = true),
            manager.state.value,
        )

        manager.requestConsentIfNeeded(session)
        assertEquals(1, session.updateCalls)
    }

    @Test
    fun inactiveSessionOnSuccessSkipsFormAndAllowsRecreatedSessionToSync() {
        val manager = AdConsentManager()
        val staleSession = FakeAdConsentSession(canRequestAds = false, isPrivacyOptionsRequired = false)
        val recreatedSession = FakeAdConsentSession(canRequestAds = false, isPrivacyOptionsRequired = false)

        manager.requestConsentIfNeeded(staleSession)
        staleSession.isHostActive = false
        staleSession.completeUpdateSuccess()
        assertEquals(0, staleSession.consentFormCalls)

        manager.requestConsentIfNeeded(recreatedSession)
        assertEquals(1, recreatedSession.updateCalls)

        recreatedSession.canRequestAds = true
        recreatedSession.completeUpdateSuccess()
        assertEquals(1, recreatedSession.consentFormCalls)
        recreatedSession.dismissConsentForm()
        assertTrue(manager.state.value.canRequestAds)
    }

    @Test
    fun disablingAdsSuppressesInFlightCallbacksAndAllowsResyncWhenReenabled() {
        val manager = AdConsentManager()
        val firstSession = FakeAdConsentSession(canRequestAds = true, isPrivacyOptionsRequired = true)

        manager.requestConsentIfNeeded(firstSession)
        manager.onAdsDisabled()
        assertEquals(AdConsentState(), manager.state.value)

        firstSession.completeUpdateSuccess()
        assertEquals(0, firstSession.consentFormCalls)
        assertEquals(AdConsentState(), manager.state.value)

        val secondSession = FakeAdConsentSession(canRequestAds = false, isPrivacyOptionsRequired = false)
        manager.requestConsentIfNeeded(secondSession)
        assertEquals(1, secondSession.updateCalls)

        secondSession.canRequestAds = true
        secondSession.completeUpdateSuccess()
        secondSession.dismissConsentForm()
        assertTrue(manager.state.value.canRequestAds)
    }

    @Test
    fun privacyOptionsFormPreventsDuplicateOpenRefreshesStateAndUnblocksDeadHost() {
        val manager = AdConsentManager()
        val session = FakeAdConsentSession(canRequestAds = true, isPrivacyOptionsRequired = true)

        manager.requestConsentIfNeeded(session)
        session.completeUpdateSuccess()
        session.dismissConsentForm()
        assertEquals(
            AdConsentState(canRequestAds = true, isPrivacyOptionsRequired = true),
            manager.state.value,
        )

        manager.showPrivacyOptionsForm(session)
        manager.showPrivacyOptionsForm(session)
        assertEquals(1, session.privacyFormCalls)

        session.canRequestAds = false
        session.isPrivacyOptionsRequired = true
        session.dismissPrivacyForm()
        assertFalse(manager.state.value.canRequestAds)
        assertTrue(manager.state.value.isPrivacyOptionsRequired)

        manager.showPrivacyOptionsForm(session)
        assertEquals(2, session.privacyFormCalls)
        session.isHostActive = false

        val recreatedSession = FakeAdConsentSession(canRequestAds = false, isPrivacyOptionsRequired = true)
        manager.showPrivacyOptionsForm(recreatedSession)
        assertEquals(1, recreatedSession.privacyFormCalls)

        recreatedSession.canRequestAds = true
        recreatedSession.isPrivacyOptionsRequired = false
        recreatedSession.dismissPrivacyForm()
        assertEquals(
            AdConsentState(canRequestAds = true, isPrivacyOptionsRequired = false),
            manager.state.value,
        )
    }

    @Test
    fun consentFormFailureAllowsRetryOnNextRequestAndHostDisposedClearsSession() {
        val manager = AdConsentManager()
        val firstSession = FakeAdConsentSession(canRequestAds = false, isPrivacyOptionsRequired = false)

        manager.requestConsentIfNeeded(firstSession)
        firstSession.completeUpdateSuccess()
        firstSession.dismissConsentForm(succeeded = false)

        val retrySession = FakeAdConsentSession(canRequestAds = false, isPrivacyOptionsRequired = false)
        manager.requestConsentIfNeeded(retrySession)
        assertEquals(1, retrySession.updateCalls)

        manager.onHostDisposed(retrySession)
        retrySession.completeUpdateSuccess()
        assertEquals(0, retrySession.consentFormCalls)

        val thirdSession = FakeAdConsentSession(canRequestAds = false, isPrivacyOptionsRequired = false)
        manager.requestConsentIfNeeded(thirdSession)
        assertEquals(1, thirdSession.updateCalls)
    }

    @Test
    fun disablingAdsSuppressesStaleConsentAndPrivacyFormDismissCallbacks() {
        val manager = AdConsentManager()
        val session = FakeAdConsentSession(canRequestAds = true, isPrivacyOptionsRequired = true)

        manager.requestConsentIfNeeded(session)
        session.completeUpdateSuccess()
        manager.onAdsDisabled()
        session.dismissConsentForm(succeeded = true)
        assertEquals(AdConsentState(), manager.state.value)

        val secondSession = FakeAdConsentSession(canRequestAds = true, isPrivacyOptionsRequired = true)
        manager.requestConsentIfNeeded(secondSession)
        secondSession.completeUpdateSuccess()
        secondSession.dismissConsentForm(succeeded = true)
        manager.showPrivacyOptionsForm(secondSession)
        manager.onAdsDisabled()
        secondSession.dismissPrivacyForm()
        assertEquals(AdConsentState(), manager.state.value)
    }

    private class FakeAdConsentSession(
        override var canRequestAds: Boolean,
        override var isPrivacyOptionsRequired: Boolean,
        override var isHostActive: Boolean = true,
    ) : AdConsentSession {
        var updateCalls = 0
        var consentFormCalls = 0
        var privacyFormCalls = 0
        private var pendingUpdateSuccess: (() -> Unit)? = null
        private var pendingUpdateFailure: (() -> Unit)? = null
        private var pendingConsentDismiss: ((Boolean) -> Unit)? = null
        private var pendingPrivacyDismiss: (() -> Unit)? = null

        override fun requestConsentInfoUpdate(
            onSuccess: () -> Unit,
            onFailure: () -> Unit,
        ) {
            updateCalls += 1
            pendingUpdateSuccess = onSuccess
            pendingUpdateFailure = onFailure
        }

        override fun loadAndShowConsentFormIfRequired(onDismissed: (succeeded: Boolean) -> Unit) {
            consentFormCalls += 1
            pendingConsentDismiss = onDismissed
        }

        override fun showPrivacyOptionsForm(onDismissed: () -> Unit) {
            privacyFormCalls += 1
            pendingPrivacyDismiss = onDismissed
        }

        fun completeUpdateSuccess() {
            val callback = pendingUpdateSuccess
            pendingUpdateSuccess = null
            pendingUpdateFailure = null
            callback?.invoke()
        }

        fun completeUpdateFailure() {
            val callback = pendingUpdateFailure
            pendingUpdateSuccess = null
            pendingUpdateFailure = null
            callback?.invoke()
        }

        fun dismissConsentForm(succeeded: Boolean = true) {
            val callback = pendingConsentDismiss
            pendingConsentDismiss = null
            callback?.invoke(succeeded)
        }

        fun dismissPrivacyForm() {
            val callback = pendingPrivacyDismiss
            pendingPrivacyDismiss = null
            callback?.invoke()
        }
    }
}

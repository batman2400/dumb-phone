package com.example.dumbphone.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Coordinates Google User Messaging Platform (UMP) consent for EEA/UK/Switzerland
 * and initializes MobileAds only after consent permits ad requests.
 */
class AdConsentManager(context: Context) {

    private val appContext = context.applicationContext
    private val consentInformation: ConsentInformation =
        UserMessagingPlatform.getConsentInformation(appContext)
    private val isMobileAdsInitialized = AtomicBoolean(false)

    private val _isPrivacyOptionsRequired = MutableStateFlow(
        consentInformation.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED,
    )
    val isPrivacyOptionsRequired: StateFlow<Boolean> = _isPrivacyOptionsRequired.asStateFlow()

    val canRequestAds: Boolean
        get() = consentInformation.canRequestAds()

    fun initializeMobileAdsIfAllowed() {
        if (consentInformation.canRequestAds() && isMobileAdsInitialized.compareAndSet(false, true)) {
            MobileAds.initialize(appContext) {}
        }
    }

    fun gatherConsent(activity: Activity, onComplete: () -> Unit = {}) {
        // Initialize immediately if consent was already granted in a prior session.
        initializeMobileAdsIfAllowed()

        val params = ConsentRequestParameters.Builder().build()
        consentInformation.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    if (formError != null) {
                        Log.w(TAG, "UMP consent form error: ${formError.message}")
                    }
                    updatePrivacyOptionsFlag()
                    initializeMobileAdsIfAllowed()
                    onComplete()
                }
            },
            { requestError ->
                Log.w(TAG, "UMP consent info update failed: ${requestError.message}")
                updatePrivacyOptionsFlag()
                initializeMobileAdsIfAllowed()
                onComplete()
            },
        )
    }

    fun showPrivacyOptionsForm(activity: Activity, onDismissed: () -> Unit = {}) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            if (formError != null) {
                Log.w(TAG, "UMP privacy options error: ${formError.message}")
            }
            updatePrivacyOptionsFlag()
            initializeMobileAdsIfAllowed()
            onDismissed()
        }
    }

    private fun updatePrivacyOptionsFlag() {
        _isPrivacyOptionsRequired.value =
            consentInformation.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    companion object {
        private const val TAG = "AdConsentManager"
    }
}

package com.crowntave.checkers

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * AdMob integration.
 *
 * - Consent first: Google's User Messaging Platform shows the GDPR/UK consent form where required;
 *   ads are only requested once [ConsentInformation.canRequestAds] is true.
 * - Debug builds use Google's official test ad units (safe to tap); release builds use the real
 *   CrownTave units. The IDs come from BuildConfig (see app/build.gradle.kts).
 * - Banner: bottom of the Home and Game screens, away from the board.
 * - Interstitial: only between matches (after a finished match, when the player leaves it), never
 *   during play, at most once every [MIN_INTERSTITIAL_GAP_MS].
 * - The game never waits on ads: offline, everything works and ad slots stay empty.
 */
object Ads {
    private const val MIN_INTERSTITIAL_GAP_MS = 3 * 60 * 1000L

    private val initStarted = AtomicBoolean(false)
    private val _ready = MutableStateFlow(false)
    /** True once consent allows ads and the SDK is initialised. */
    val ready: StateFlow<Boolean> = _ready

    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired

    private var consent: ConsentInformation? = null
    private var interstitial: InterstitialAd? = null
    private var loadingInterstitial = false
    private var lastInterstitialAt = 0L

    /** Call from MainActivity.onCreate: gathers consent if needed, then starts the SDK. */
    fun start(activity: Activity) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        consent = info
        val params = ConsentRequestParameters.Builder().build()
        info.requestConsentInfoUpdate(
            activity, params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ ->
                    updatePrivacyFlag()
                    if (info.canRequestAds()) initSdk(activity.applicationContext)
                }
            },
            { _ -> if (info.canRequestAds()) initSdk(activity.applicationContext) },
        )
        // Consent from a previous session lets ads start right away.
        if (info.canRequestAds()) initSdk(activity.applicationContext)
    }

    private fun updatePrivacyFlag() {
        _privacyOptionsRequired.value = consent?.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    /** Lets the player review or change their ad consent (shown in Settings where required). */
    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { _ -> updatePrivacyFlag() }
    }

    private fun initSdk(context: Context) {
        if (!initStarted.compareAndSet(false, true)) return
        CoroutineScope(Dispatchers.IO).launch {
            MobileAds.initialize(context) {}
            withContext(Dispatchers.Main) {
                _ready.value = true
                loadInterstitial(context)
            }
        }
    }

    private fun loadInterstitial(context: Context) {
        if (!_ready.value || interstitial != null || loadingInterstitial) return
        loadingInterstitial = true
        InterstitialAd.load(
            context, BuildConfig.ADMOB_INTERSTITIAL_ID, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitial = ad
                    loadingInterstitial = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitial = null
                    loadingInterstitial = false
                }
            },
        )
    }

    /**
     * At a natural break (leaving a finished match): shows an interstitial if one is loaded and
     * the frequency cap allows, then runs [next]. Without an ad, [next] runs immediately.
     */
    fun showBetweenMatches(context: Context, next: () -> Unit) {
        val activity = context.findActivity()
        val ad = interstitial
        val now = SystemClock.elapsedRealtime()
        if (activity == null || ad == null || (lastInterstitialAt != 0L && now - lastInterstitialAt < MIN_INTERSTITIAL_GAP_MS)) {
            next()
            if (activity != null) loadInterstitial(activity.applicationContext)
            return
        }
        interstitial = null
        lastInterstitialAt = now
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadInterstitial(activity.applicationContext)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                loadInterstitial(activity.applicationContext)
            }
        }
        // Move on underneath, so dismissing the ad lands on the next screen.
        next()
        ad.show(activity)
    }
}

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

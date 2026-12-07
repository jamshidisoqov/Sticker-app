package uz.gita.sticker_app.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import uz.gita.sticker_app.BuildConfig
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Single entry point for AdMob in this app.
 *
 * Ad unit ids come from BuildConfig: debug builds always use Google's test ids,
 * release builds read `admob.*` from gradle.properties (falling back to test ids
 * until real ones are filled in).
 */
object Ads {
    private const val TAG = "Ads"

    /** Minimum gap between two interstitials, so ads never feel spammy. */
    private const val INTERSTITIAL_MIN_GAP_MS = 60_000L

    /** Show an interstitial only every Nth natural break (e.g. finished round). */
    private const val INTERSTITIAL_EVERY = 3

    private val initStarted = AtomicBoolean(false)
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready

    private var interstitial: InterstitialAd? = null
    private var rewarded: RewardedAd? = null
    private var lastInterstitialAt = 0L
    private var breaks = 0
    private var loadingInterstitial = false
    private var loadingRewarded = false

    /** Apps in Google Play's Families programme must pass true. */
    var childDirected: Boolean = false

    /** Runs the UMP consent flow (GDPR etc.), then initialises the SDK. */
    fun start(activity: Activity) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(childDirected)
            .build()
        info.requestConsentInfoUpdate(activity, params, {
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { err ->
                if (err != null) Log.w(TAG, "consent form: ${err.message}")
                if (info.canRequestAds()) init(activity)
            }
        }, { err ->
            Log.w(TAG, "consent update: ${err.message}")
            if (info.canRequestAds()) init(activity)
        })
        // Consent from a previous session lets ads start right away.
        if (info.canRequestAds()) init(activity)
    }

    fun privacyOptionsRequired(context: Context): Boolean =
        UserMessagingPlatform.getConsentInformation(context).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { }
    }

    private fun init(context: Context) {
        if (!initStarted.compareAndSet(false, true)) return
        val config = RequestConfiguration.Builder().apply {
            if (childDirected) {
                setTagForChildDirectedTreatment(RequestConfiguration.TAG_FOR_CHILD_DIRECTED_TREATMENT_TRUE)
                setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
            } else {
                setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_PG)
            }
        }.build()
        MobileAds.setRequestConfiguration(config)
        Thread {
            MobileAds.initialize(context.applicationContext) {
                _ready.value = true
                preload(context.applicationContext)
            }
        }.start()
    }

    private fun request(): AdRequest = AdRequest.Builder().build()

    fun preload(context: Context) {
        if (!_ready.value) return
        if (interstitial == null && !loadingInterstitial) {
            loadingInterstitial = true
            InterstitialAd.load(context, BuildConfig.AD_INTERSTITIAL, request(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        interstitial = ad; loadingInterstitial = false
                    }
                    override fun onAdFailedToLoad(e: LoadAdError) {
                        loadingInterstitial = false; Log.d(TAG, "interstitial: ${e.message}")
                    }
                })
        }
        if (rewarded == null && !loadingRewarded) {
            loadingRewarded = true
            RewardedAd.load(context, BuildConfig.AD_REWARDED, request(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        rewarded = ad; loadingRewarded = false
                    }
                    override fun onAdFailedToLoad(e: LoadAdError) {
                        loadingRewarded = false; Log.d(TAG, "rewarded: ${e.message}")
                    }
                })
        }
    }

    /**
     * Call at a natural break (round finished, note saved, ...). Shows an
     * interstitial every [INTERSTITIAL_EVERY] breaks, at most once a minute,
     * then runs [onDone]. [onDone] always runs, ad or not.
     */
    fun onBreak(activity: Activity?, onDone: () -> Unit = {}) {
        breaks++
        val ad = interstitial
        val now = SystemClock.elapsedRealtime()
        val due = breaks % INTERSTITIAL_EVERY == 0 &&
            now - lastInterstitialAt > INTERSTITIAL_MIN_GAP_MS
        if (activity == null || ad == null || !due) {
            activity?.let { preload(it) }
            onDone(); return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitial = null; preload(activity); onDone()
            }
            override fun onAdFailedToShowFullScreenContent(e: com.google.android.gms.ads.AdError) {
                interstitial = null; preload(activity); onDone()
            }
        }
        lastInterstitialAt = now
        ad.show(activity)
    }

    fun rewardedAvailable(): Boolean = rewarded != null

    /** Shows a rewarded ad; [onReward] runs only if the user earned it. */
    fun showRewarded(activity: Activity?, onReward: () -> Unit, onUnavailable: () -> Unit = {}) {
        val ad = rewarded
        if (activity == null || ad == null) {
            activity?.let { preload(it) }
            onUnavailable(); return
        }
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewarded = null; preload(activity)
                if (earned) onReward()
            }
            override fun onAdFailedToShowFullScreenContent(e: com.google.android.gms.ads.AdError) {
                rewarded = null; preload(activity); onUnavailable()
            }
        }
        ad.show(activity) { earned = true }
    }
}

/** Adaptive anchored banner. Renders nothing until the SDK is ready. */
@Composable
fun BannerAd(modifier: Modifier = Modifier) {
    if (LocalInspectionMode.current) return
    val context = LocalContext.current
    val widthDp = LocalConfiguration.current.screenWidthDp
    val adView = remember {
        AdView(context).apply {
            adUnitId = BuildConfig.AD_BANNER
            setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp))
            adListener = object : AdListener() {}
        }
    }
    val ready by Ads.ready.collectAsState()
    LaunchedEffect(ready) {
        if (ready) adView.loadAd(AdRequest.Builder().build())
    }
    DisposableEffect(adView) {
        onDispose { adView.destroy() }
    }
    AndroidView(
        factory = { adView },
        modifier = modifier.fillMaxWidth().wrapContentHeight(),
    )
}

fun Context.findActivity(): Activity? {
    var c = this
    while (c is android.content.ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

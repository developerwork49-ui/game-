package com.oddoneout.brainpuzzle.ads

import android.app.Activity
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.AgeRestrictedTreatment
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.oddoneout.brainpuzzle.BuildConfig
import com.oddoneout.brainpuzzle.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Advertising, isolated behind a tiny interface so the ad network can be
 * swapped (or removed) without touching game code.
 *
 * Policy decisions baked in here (see docs/ADS.md):
 *  - Banner only, in a fixed slot at the bottom of the screen. No
 *    interstitials, no rewarded ads, nothing that interrupts a level.
 *  - The slot's height is reserved up-front, so content never jumps when an
 *    ad loads (a common cause of accidental clicks).
 *  - Every request is tagged child-directed and under the age of consent,
 *    capped at "G" content, and therefore non-personalized. The AD_ID
 *    permission is removed in the manifest.
 */
interface AdProvider {
    /** Called once from the main activity. Must not block. */
    fun initialize(activity: Activity)

    /** True once the SDK may request ads. */
    val ready: StateFlow<Boolean>

    /** Draws the banner, or nothing when ads are unavailable. */
    @Composable
    fun Banner(modifier: Modifier)
}

object Ads {
    val provider: AdProvider by lazy {
        if (BuildConfig.ADS_ENABLED) AdMobProvider(BuildConfig.ADMOB_BANNER_ID) else NoAdsProvider
    }
}

/** Used when ads are switched off at build time (`-Poddoneout.adsEnabled=false`). */
object NoAdsProvider : AdProvider {
    override fun initialize(activity: Activity) = Unit
    override val ready: StateFlow<Boolean> = MutableStateFlow(false)

    @Composable
    override fun Banner(modifier: Modifier) = Unit
}

class AdMobProvider(private val bannerUnitId: String) : AdProvider {

    private val started = AtomicBoolean(false)
    private val initStarted = AtomicBoolean(false)
    private val _ready = MutableStateFlow(false)
    override val ready: StateFlow<Boolean> = _ready.asStateFlow()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun initialize(activity: Activity) {
        if (!started.compareAndSet(false, true)) return

        // Must be set before MobileAds.initialize and before any request.
        MobileAds.setRequestConfiguration(
            RequestConfiguration.Builder()
                // Replaces the deprecated child-directed / under-age-of-consent tags.
                .setAgeRestrictedTreatment(AgeRestrictedTreatment.CHILD)
                .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
                .setTestDeviceIds(
                    BuildConfig.ADMOB_TEST_DEVICE_IDS.split(',').map { it.trim() }.filter { it.isNotEmpty() },
                )
                .build(),
        )

        // Google's consent SDK (required for EEA/UK/Switzerland). With the
        // under-age tag set, no consent form is shown and only non-personalized,
        // child-safe ads are served.
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder().setTagForUnderAgeOfConsent(true).build()
        consent.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.w(TAG, "Consent form: ${error.message}")
                    if (consent.canRequestAds()) startSdk(activity)
                }
            },
            { error ->
                Log.w(TAG, "Consent update failed: ${error.message}")
                if (consent.canRequestAds()) startSdk(activity)
            },
        )
        // Consent obtained in a previous session: start right away.
        if (consent.canRequestAds()) startSdk(activity)
    }

    private fun startSdk(activity: Activity) {
        if (!initStarted.compareAndSet(false, true)) return
        val appContext = activity.applicationContext
        scope.launch {
            MobileAds.initialize(appContext) { _ready.value = true }
        }
    }

    @Composable
    override fun Banner(modifier: Modifier) {
        if (LocalInspectionMode.current) return
        val isReady by ready.collectAsState()
        BoxWithConstraints(modifier.fillMaxWidth()) {
            val widthDp = maxWidth.value.toInt().coerceAtLeast(320)
            val context = LocalContext.current
            val adSize = remember(widthDp) {
                AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp)
            }
            var loaded by remember { mutableStateOf(false) }

            // Fixed-height slot: label row + banner, reserved even before the ad arrives.
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (loaded) stringResource(R.string.ad_label) else "",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.height(12.dp),
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(adSize.height.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isReady) {
                        val lifecycle = LocalLifecycleOwner.current.lifecycle
                        val adView = remember(adSize) {
                            AdView(context).apply {
                                setAdSize(adSize)
                                adUnitId = bannerUnitId
                                adListener = object : AdListener() {
                                    override fun onAdLoaded() { loaded = true }
                                    override fun onAdFailedToLoad(error: LoadAdError) {
                                        loaded = false
                                        Log.i(TAG, "Banner not filled: ${error.message}")
                                    }
                                }
                                loadAd(AdRequest.Builder().build())
                            }
                        }
                        DisposableEffect(adView, lifecycle) {
                            val observer = LifecycleEventObserver { _, event ->
                                when (event) {
                                    Lifecycle.Event.ON_PAUSE -> adView.pause()
                                    Lifecycle.Event.ON_RESUME -> adView.resume()
                                    else -> Unit
                                }
                            }
                            lifecycle.addObserver(observer)
                            onDispose {
                                lifecycle.removeObserver(observer)
                                adView.destroy()
                            }
                        }
                        AndroidView(factory = { adView }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }

    private companion object {
        const val TAG = "Ads"
    }
}

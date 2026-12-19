package com.arshad.royalwatersort.ads

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.util.Log
import android.os.Looper
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import kotlin.coroutines.resume

/**
 * ONLY 4 ad formats: App Open, Anchored Adaptive Banner, Interstitial, Rewarded.
 *
 * Rules:
 *  - All full-screen ads are preloaded. If an ad is not ready or fails, we skip it and the game continues.
 *  - Never two full-screen ads together (one global "showing" flag + cool-down gaps).
 *  - App Open: on game opening, never during the first-install session, max once every 4 hours.
 *  - Interstitial: after Level Complete, every 3 levels.
 *  - Rewarded: locked bottle (1 ad = 1 bottle), Undo (after the free one), +Bottle.
 */
object AdManager : DefaultLifecycleObserver {

    // ------------------------------------------------------------------ IDs

    /** Google's official TEST ad units. Safe to click while developing. */
    private object TestIds {
        const val APP_OPEN = "ca-app-pub-3940256099942544/9257395921"
        const val BANNER = "ca-app-pub-3940256099942544/9214589741"
        const val INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
        const val REWARDED = "ca-app-pub-3940256099942544/5224354917"
    }

    /** Paste your REAL ad unit IDs from the AdMob console here before publishing. */
    private object RealIds {
        const val APP_OPEN = "ca-app-pub-7320553706117279/3434267252"
        const val BANNER = "ca-app-pub-7320553706117279/2354311847"
        const val INTERSTITIAL = "ca-app-pub-7320553706117279/4691508608"
        const val REWARDED = "ca-app-pub-7320553706117279/4499936918"
    }

    /**
     * Debug builds (APK for your phone) always use Google's TEST ads. Release builds (.aab) use your REAL ads.
     * For the store release: fill RealIds, put your real App ID in AndroidManifest.xml, then set this to false.
     * (If a real ID still starts with "REAL_", the test ID is used automatically, so nothing breaks.)
     */
    val USE_TEST_ADS: Boolean = com.arshad.royalwatersort.BuildConfig.DEBUG

    private fun pick(test: String, real: String) = if (USE_TEST_ADS || real.startsWith("REAL_")) test else real
    val appOpenId: String get() = pick(TestIds.APP_OPEN, RealIds.APP_OPEN)
    val bannerId: String get() = pick(TestIds.BANNER, RealIds.BANNER)
    val interstitialId: String get() = pick(TestIds.INTERSTITIAL, RealIds.INTERSTITIAL)
    val rewardedId: String get() = pick(TestIds.REWARDED, RealIds.REWARDED)

    // ------------------------------------------------------------------ timing rules

    private const val APP_OPEN_INTERVAL_MS = 4L * 60 * 60 * 1000      // max 1 App Open per 4 hours
    private const val APP_OPEN_EXPIRY_MS = 4L * 60 * 60 * 1000        // Google: app open ads expire after 4 h
    private const val GAP_AFTER_FULLSCREEN_MS = 30_000L               // breathing room between full-screen ads
    private const val INTERSTITIAL_GAP_MS = 15_000L

    private const val TAG = "RoyalAds"
    private const val REWARDED_WAIT_MS = 5_000L
    private const val PREFS = "royal_ads"
    private const val KEY_FIRST_OPEN_DONE = "first_open_done"
    private const val KEY_LAST_APP_OPEN = "last_app_open"

    // ------------------------------------------------------------------ state

    private lateinit var appContext: Context
    private lateinit var prefs: SharedPreferences
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var initStarted = false
    private var initialized = false
    private var firstInstallSession = true
    private var coldStartHandled = false
    private var currentActivity: WeakReference<Activity>? = null

    @Volatile private var isShowingFullScreen = false
    private var lastFullScreenClosedAt = 0L
    private var suppressAppOpenUntil = 0L

    private var appOpenAd: AppOpenAd? = null
    private var appOpenLoadedAt = 0L
    private var appOpenLoading = false
    private var appOpenRetry = 0

    private var interstitialAd: InterstitialAd? = null
    private var interstitialLoading = false
    private var interstitialRetry = 0

    private var rewardedAd: RewardedAd? = null
    private var rewardedLoading = false
    private var rewardedRetry = 0

    /** Observable by Compose (e.g. to show a small loading state on AD buttons). */
    var rewardedReady by mutableStateOf(false)
        private set

    // ------------------------------------------------------------------ init

    fun initialize(activity: Activity) {
        attach(activity)
        if (initStarted) return
        initStarted = true
        appContext = activity.applicationContext
        prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        // First install session: never show App Open.
        firstInstallSession = !prefs.getBoolean(KEY_FIRST_OPEN_DONE, false)
        if (firstInstallSession) prefs.edit().putBoolean(KEY_FIRST_OPEN_DONE, true).apply()

        ProcessLifecycleOwner.get().lifecycle.addObserver(this)

        // Optional: show test ads on your own phone with REAL ids (see logcat for your device hash)
        // MobileAds.setRequestConfiguration(
        //     RequestConfiguration.Builder().setTestDeviceIds(listOf("YOUR_DEVICE_HASH")).build()
        // )

        scope.launch {
            withContext(Dispatchers.IO) {
                try {
                    MobileAds.initialize(appContext) {}
                } catch (_: Throwable) {
                }
            }
            initialized = true
            preloadAll()
        }
    }

    fun attach(activity: Activity) {
        currentActivity = WeakReference(activity)
    }

    private fun preloadAll() {
        loadAppOpen()
        loadInterstitial()
        loadRewarded()
    }

    private fun now() = System.currentTimeMillis()

    private fun retryDelay(attempt: Int): Long = minOf(60_000L, 5_000L * (1L shl minOf(attempt, 4)))

    // ------------------------------------------------------------------ APP OPEN

    private fun loadAppOpen() {
        if (!initialized || appOpenLoading || isAppOpenReady()) return
        appOpenLoading = true
        AppOpenAd.load(
            appContext, appOpenId, AdRequest.Builder().build(),
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    appOpenAd = ad
                    appOpenLoadedAt = now()
                    appOpenLoading = false
                    appOpenRetry = 0
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "AppOpen load failed: code=${error.code} msg=${error.message}")
                    appOpenLoading = false
                    main.postDelayed({ loadAppOpen() }, retryDelay(appOpenRetry++))
                }
            },
        )
    }

    private fun isAppOpenReady(): Boolean = appOpenAd != null && now() - appOpenLoadedAt < APP_OPEN_EXPIRY_MS

    /** Policy check: not first install, max once per 4 h, nothing else on screen, not right after another ad. */
    private fun appOpenAllowed(): Boolean {
        if (!initStarted || firstInstallSession) return false
        if (isShowingFullScreen) return false
        val t = now()
        if (t - lastFullScreenClosedAt < GAP_AFTER_FULLSCREEN_MS) return false
        if (t < suppressAppOpenUntil) return false
        return t - prefs.getLong(KEY_LAST_APP_OPEN, 0L) >= APP_OPEN_INTERVAL_MS
    }

    /**
     * Cold start (called from the Splash screen): waits a short time for the App Open ad,
     * shows it if allowed, then returns. Never blocks longer than [maxWaitMs].
     */
    suspend fun showAppOpenOnLaunch(activity: Activity, maxWaitMs: Long = 2500L) {
        try {
            if (!appOpenAllowed()) return
            val start = SystemClock.elapsedRealtime()
            while (!isAppOpenReady() && SystemClock.elapsedRealtime() - start < maxWaitMs) delay(100)
            if (!isAppOpenReady() || !appOpenAllowed()) return
            suspendCancellableCoroutine { cont ->
                showAppOpen(activity) { if (cont.isActive) cont.resume(Unit) }
            }
        } finally {
            coldStartHandled = true
        }
    }

    /** Warm start: the app comes back to the foreground. */
    override fun onStart(owner: LifecycleOwner) {
        if (!coldStartHandled) return
        val activity = currentActivity?.get() ?: return
        if (activity.isFinishing) return
        if (appOpenAllowed() && isAppOpenReady()) showAppOpen(activity) {}
    }

    private fun showAppOpen(activity: Activity, onDone: () -> Unit) {
        val ad = appOpenAd
        if (ad == null) {
            onDone()
            return
        }
        var finished = false
        fun finish() {
            if (finished) return
            finished = true
            onDone()
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                prefs.edit().putLong(KEY_LAST_APP_OPEN, now()).apply()
            }

            override fun onAdDismissedFullScreenContent() {
                appOpenAd = null
                isShowingFullScreen = false
                lastFullScreenClosedAt = now()
                loadAppOpen()
                finish()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                appOpenAd = null
                isShowingFullScreen = false
                loadAppOpen()
                finish()
            }

            override fun onAdClicked() {
                suppressAppOpenUntil = now() + 60_000L
            }
        }
        isShowingFullScreen = true
        try {
            ad.show(activity)
        } catch (_: Throwable) {
            appOpenAd = null
            isShowingFullScreen = false
            finish()
        }
    }

    // ------------------------------------------------------------------ INTERSTITIAL

    private fun loadInterstitial() {
        if (!initialized || interstitialLoading || interstitialAd != null) return
        interstitialLoading = true
        InterstitialAd.load(
            appContext, interstitialId, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    interstitialLoading = false
                    interstitialRetry = 0
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Interstitial load failed: code=${error.code} msg=${error.message}")
                    interstitialLoading = false
                    main.postDelayed({ loadInterstitial() }, retryDelay(interstitialRetry++))
                }
            },
        )
    }

    /** Shows the interstitial if ready and allowed; [onDone] ALWAYS runs (game never blocks). */
    fun showInterstitial(activity: Activity, onDone: () -> Unit) {
        val ad = interstitialAd
        val tooSoon = now() - lastFullScreenClosedAt < INTERSTITIAL_GAP_MS
        if (ad == null || isShowingFullScreen || tooSoon || activity.isFinishing) {
            if (ad == null) loadInterstitial()
            onDone()
            return
        }
        var finished = false
        fun finish() {
            if (finished) return
            finished = true
            onDone()
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                isShowingFullScreen = false
                lastFullScreenClosedAt = now()
                loadInterstitial()
                finish()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                interstitialAd = null
                isShowingFullScreen = false
                loadInterstitial()
                finish()
            }

            override fun onAdClicked() {
                suppressAppOpenUntil = now() + 60_000L
            }
        }
        isShowingFullScreen = true
        try {
            ad.show(activity)
        } catch (_: Throwable) {
            interstitialAd = null
            isShowingFullScreen = false
            finish()
        }
    }

    // ------------------------------------------------------------------ REWARDED

    private fun loadRewarded() {
        if (!initialized || rewardedLoading || rewardedAd != null) return
        rewardedLoading = true
        RewardedAd.load(
            appContext, rewardedId, AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    rewardedLoading = false
                    rewardedRetry = 0
                    rewardedReady = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Rewarded load failed: code=${error.code} msg=${error.message}")
                    rewardedLoading = false
                    rewardedReady = false
                    main.postDelayed({ loadRewarded() }, retryDelay(rewardedRetry++))
                }
            },
        )
    }

    private var waitingForRewarded = false

    /**
     * If no rewarded ad is ready yet, starts loading and waits up to [REWARDED_WAIT_MS] for it
     * ([onLoading] runs first so the UI can say "Loading ad..."), then shows it.
     * Falls back to [onUnavailable] if it still isn't ready.
     */
    fun showRewardedWhenReady(
        activity: Activity,
        onRewarded: () -> Unit,
        onUnavailable: () -> Unit,
        onLoading: () -> Unit,
    ) {
        if (rewardedAd != null || isShowingFullScreen) {
            showRewarded(activity, onRewarded, onUnavailable)
            return
        }
        if (waitingForRewarded) return // ignore repeat taps while waiting
        waitingForRewarded = true
        loadRewarded()
        onLoading()
        scope.launch {
            val start = SystemClock.elapsedRealtime()
            while (rewardedAd == null && SystemClock.elapsedRealtime() - start < REWARDED_WAIT_MS) delay(100)
            waitingForRewarded = false
            if (activity.isFinishing) return@launch
            showRewarded(activity, onRewarded, onUnavailable)
        }
    }

    /**
     * Shows a rewarded ad. [onRewarded] runs only if the user earned the reward (after the ad closes).
     * [onUnavailable] runs if no ad is ready or it failed - the game just continues.
     */
    fun showRewarded(activity: Activity, onRewarded: () -> Unit, onUnavailable: () -> Unit) {
        val ad = rewardedAd
        if (ad == null || isShowingFullScreen || activity.isFinishing) {
            loadRewarded()
            onUnavailable()
            return
        }
        var earned = false
        var dismissed = false
        var rewardDelivered = false
        fun deliver() {
            if (rewardDelivered) return
            rewardDelivered = true
            onRewarded()
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                dismissed = true
                rewardedAd = null
                rewardedReady = false
                isShowingFullScreen = false
                lastFullScreenClosedAt = now()
                loadRewarded()
                if (earned) deliver()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                rewardedAd = null
                rewardedReady = false
                isShowingFullScreen = false
                loadRewarded()
                onUnavailable()
            }

            override fun onAdClicked() {
                suppressAppOpenUntil = now() + 60_000L
            }
        }
        isShowingFullScreen = true
        try {
            ad.show(activity) {
                earned = true
                if (dismissed) deliver() // in case the reward callback arrives after closing
            }
        } catch (_: Throwable) {
            rewardedAd = null
            rewardedReady = false
            isShowingFullScreen = false
            onUnavailable()
        }
    }
}

/**
 * Anchored adaptive banner. Its height is reserved up-front and it sits BELOW the game area
 * in the layout, so it can never cover bottles or shift them around.
 */
@Composable
fun AnchoredBannerAd(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val widthDp = LocalConfiguration.current.screenWidthDp
    val adSize = remember(widthDp) {
        AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp)
    }
    var failed by remember { mutableStateOf(false) }
    val adView = remember(adSize) {
        AdView(context).apply {
            setAdSize(adSize)
            adUnitId = AdManager.bannerId
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    failed = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    failed = true
                }
            }
            loadAd(AdRequest.Builder().build())
        }
    }

    // Retry quietly when offline / no fill. The reserved space stays, so nothing jumps.
    LaunchedEffect(failed) {
        if (failed) {
            delay(30_000)
            adView.loadAd(AdRequest.Builder().build())
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(adView, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> adView.resume()
                Lifecycle.Event.ON_PAUSE -> adView.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            adView.destroy()
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(adSize.height.dp)
            .background(Color.Black.copy(alpha = 0.25f)),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(factory = { adView })
    }
}

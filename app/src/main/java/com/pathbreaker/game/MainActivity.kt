package com.pathbreaker.game

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.unity3d.mediation.LevelPlay
import com.unity3d.mediation.LevelPlayAdError
import com.unity3d.mediation.LevelPlayAdInfo
import com.unity3d.mediation.LevelPlayAdSize
import com.unity3d.mediation.LevelPlayConfiguration
import com.unity3d.mediation.LevelPlayInitError
import com.unity3d.mediation.LevelPlayInitListener
import com.unity3d.mediation.LevelPlayInitRequest
import com.unity3d.mediation.banner.LevelPlayBannerAdView
import com.unity3d.mediation.banner.LevelPlayBannerAdViewListener
import com.unity3d.mediation.interstitial.LevelPlayInterstitialAd
import com.unity3d.mediation.interstitial.LevelPlayInterstitialAdListener
import com.unity3d.mediation.rewarded.LevelPlayReward
import com.unity3d.mediation.rewarded.LevelPlayRewardedAd
import com.unity3d.mediation.rewarded.LevelPlayRewardedAdListener

// ---- LevelPlay (IronSource) IDs for Path Breaker ----
private const val APP_KEY = "2a446238d"
private const val REWARDED_ID = "3cnxi7p931gazqlx"
private const val INTERSTITIAL_ID = "4i5bvi6rflx1ldff"
private const val BANNER_ID = "pc8f7ta3u23y7hy1"
private const val TAG = "PathBreakerAds"

class MainActivity : Activity() {

    private lateinit var web: WebView
    private lateinit var bannerBox: FrameLayout
    private val handler = Handler(Looper.getMainLooper())

    private var sdkReady = false
    private var rewarded: LevelPlayRewardedAd? = null
    private var interstitial: LevelPlayInterstitialAd? = null
    private var banner: LevelPlayBannerAdView? = null
    private var bannerWanted = false

    @Volatile private var rewardedReady = false
    @Volatile private var interstitialReady = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0b0d12"))
        }
        web = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#0b0d12"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()
            addJavascriptInterface(Bridge(), "PBAds")
        }
        bannerBox = FrameLayout(this).apply {
            visibility = View.GONE
        }
        root.addView(web, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(
            bannerBox,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        setContentView(root)

        // keep the game clear of status bar / navigation bar (Android 15 edge-to-edge)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }

        web.loadUrl("file:///android_asset/index.html")
        initAds()
    }

    // ------------------------------------------------------------------ ads
    private fun initAds() {
        val request = LevelPlayInitRequest.Builder(APP_KEY).build()
        LevelPlay.init(this, request, object : LevelPlayInitListener {
            override fun onInitSuccess(configuration: LevelPlayConfiguration) {
                runOnUiThread {
                    sdkReady = true
                    createAds()
                }
            }

            override fun onInitFailed(error: LevelPlayInitError) {
                Log.e(TAG, "LevelPlay init failed: $error")
                handler.postDelayed({ initAds() }, 15_000)
            }
        })
    }

    private fun createAds() {
        // Rewarded
        rewarded = LevelPlayRewardedAd(REWARDED_ID).also { ad ->
            ad.setListener(object : LevelPlayRewardedAdListener {
                override fun onAdLoaded(adInfo: LevelPlayAdInfo) { rewardedReady = true }
                override fun onAdLoadFailed(error: LevelPlayAdError) {
                    rewardedReady = false
                    handler.postDelayed({ rewarded?.loadAd() }, 20_000)
                }
                override fun onAdInfoChanged(adInfo: LevelPlayAdInfo) {}
                override fun onAdDisplayed(adInfo: LevelPlayAdInfo) {}
                override fun onAdDisplayFailed(error: LevelPlayAdError, adInfo: LevelPlayAdInfo) {
                    rewardedReady = false
                    js("window.onAdFailed&&window.onAdFailed()")
                    rewarded?.loadAd()
                }
                override fun onAdClicked(adInfo: LevelPlayAdInfo) {}
                override fun onAdClosed(adInfo: LevelPlayAdInfo) {
                    rewardedReady = false
                    rewarded?.loadAd()
                }
                override fun onAdRewarded(reward: LevelPlayReward, adInfo: LevelPlayAdInfo) {
                    // user watched the full ad -> tell the game to give the reward
                    js("window.onAdRewarded&&window.onAdRewarded()")
                }
            })
            ad.loadAd()
        }

        // Interstitial
        interstitial = LevelPlayInterstitialAd(INTERSTITIAL_ID).also { ad ->
            ad.setListener(object : LevelPlayInterstitialAdListener {
                override fun onAdLoaded(adInfo: LevelPlayAdInfo) { interstitialReady = true }
                override fun onAdLoadFailed(error: LevelPlayAdError) {
                    interstitialReady = false
                    handler.postDelayed({ interstitial?.loadAd() }, 20_000)
                }
                override fun onAdInfoChanged(adInfo: LevelPlayAdInfo) {}
                override fun onAdDisplayed(adInfo: LevelPlayAdInfo) {}
                override fun onAdDisplayFailed(error: LevelPlayAdError, adInfo: LevelPlayAdInfo) {
                    interstitialReady = false
                    interstitial?.loadAd()
                }
                override fun onAdClicked(adInfo: LevelPlayAdInfo) {}
                override fun onAdClosed(adInfo: LevelPlayAdInfo) {
                    interstitialReady = false
                    interstitial?.loadAd()
                }
            })
            ad.loadAd()
        }

        if (bannerWanted) createBanner()
    }

    private fun createBanner() {
        if (banner != null) return
        val config = LevelPlayBannerAdView.Config.Builder()
            .setAdSize(LevelPlayAdSize.BANNER)
            .build()
        val view = LevelPlayBannerAdView(this, BANNER_ID, config)
        view.setBannerListener(object : LevelPlayBannerAdViewListener {
            override fun onAdLoaded(adInfo: LevelPlayAdInfo) {}
            override fun onAdLoadFailed(error: LevelPlayAdError) {
                Log.w(TAG, "Banner load failed: $error")
                handler.postDelayed({ banner?.loadAd() }, 30_000)
            }
            override fun onAdDisplayed(adInfo: LevelPlayAdInfo) {}
            override fun onAdDisplayFailed(adInfo: LevelPlayAdInfo, error: LevelPlayAdError) {}
            override fun onAdClicked(adInfo: LevelPlayAdInfo) {}
            override fun onAdExpanded(adInfo: LevelPlayAdInfo) {}
            override fun onAdCollapsed(adInfo: LevelPlayAdInfo) {}
            override fun onAdLeftApplication(adInfo: LevelPlayAdInfo) {}
        })
        bannerBox.addView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )
        banner = view
        view.loadAd()
    }

    private fun js(code: String) {
        runOnUiThread { web.evaluateJavascript(code, null) }
    }

    /** Methods the game (HTML) calls as window.PBAds.xxx() */
    inner class Bridge {
        @JavascriptInterface fun isRewardedReady(): Boolean = rewardedReady
        @JavascriptInterface fun isInterstitialReady(): Boolean = interstitialReady

        @JavascriptInterface fun loadRewarded() {
            runOnUiThread { if (sdkReady && !rewardedReady) rewarded?.loadAd() }
        }

        @JavascriptInterface fun showRewarded() {
            runOnUiThread {
                val ad = rewarded
                if (ad != null && ad.isAdReady()) ad.showAd(this@MainActivity)
                else js("window.onAdFailed&&window.onAdFailed()")
            }
        }

        @JavascriptInterface fun showInterstitial() {
            runOnUiThread {
                val ad = interstitial
                if (ad != null && ad.isAdReady()) ad.showAd(this@MainActivity)
            }
        }

        @JavascriptInterface fun setBanner(visible: Boolean) {
            runOnUiThread {
                bannerWanted = visible
                bannerBox.visibility = if (visible) View.VISIBLE else View.GONE
                if (visible && sdkReady && banner == null) createBanner()
                if (visible) banner?.resumeAutoRefresh() else banner?.pauseAutoRefresh()
            }
        }
    }

    override fun onResume() { super.onResume(); web.onResume() }
    override fun onPause() { web.onPause(); super.onPause() }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        banner?.destroy()
        web.destroy()
        super.onDestroy()
    }
}

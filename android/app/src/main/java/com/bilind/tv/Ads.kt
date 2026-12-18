package com.bilind.tv

import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.view.ViewGroup
import android.view.View
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

/**
 * ڕیکلامێت AdMob – تنێ ل سەر موبایل و تابلێتێ.
 * Google Mobile Ads SDK ب فەرمی پشتگیریا Android TV ناکەت، لەوما ل سەر تیڤی چ ڕیکلام نینن.
 * ناسنامەیێت ڕیکلامێ د app/build.gradle.kts دا نە (ADMOB_*).
 */
object Ads {
    private var started = false
    private var interstitial: InterstitialAd? = null
    private var opens = 0
    private var lastShown = 0L

    // هەر ٣ جاران دەمێ کەنالەک ڤەدبیت، و ب کێمی ٣ خولەک د ناڤبەرێ دا
    private const val EVERY = 3
    private const val MIN_GAP_MS = 3 * 60 * 1000L

    private val enabled get() = BuildConfig.ADS_ENABLED

    fun isTv(ctx: Context): Boolean {
        val ui = ctx.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
        return ui.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }

    fun init(activity: Activity) {
        if (!enabled || started || isTv(activity)) return
        started = true
        MobileAds.initialize(activity) { loadInterstitial(activity) }
    }

    /** بانەرا خوارێ شاشەیێ */
    fun showBanner(activity: Activity, container: ViewGroup) {
        if (!enabled || isTv(activity)) { container.visibility = View.GONE; return }
        val dm = activity.resources.displayMetrics
        val widthDp = (dm.widthPixels / dm.density).toInt()
        val banner = AdView(activity).apply {
            adUnitId = BuildConfig.ADMOB_BANNER
            setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, widthDp))
            adListener = object : AdListener() {
                override fun onAdLoaded() { container.visibility = View.VISIBLE }
                override fun onAdFailedToLoad(e: LoadAdError) { container.visibility = View.GONE }
            }
        }
        container.removeAllViews()
        container.addView(banner)
        banner.loadAd(AdRequest.Builder().build())
    }

    private fun loadInterstitial(ctx: Context) {
        InterstitialAd.load(ctx, BuildConfig.ADMOB_INTERSTITIAL, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { interstitial = ad }
                override fun onAdFailedToLoad(e: LoadAdError) { interstitial = null }
            })
    }

    /** بەری ڤەکرنا کەنالەکی: جاران ڕیکلامەکا تەمام-شاشە، پاشان [then] */
    fun beforeChannel(activity: Activity, then: () -> Unit) {
        val ad = interstitial
        opens++
        val due = opens % EVERY == 0 && System.currentTimeMillis() - lastShown > MIN_GAP_MS
        if (!enabled || isTv(activity) || ad == null || !due) { then(); return }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitial = null; loadInterstitial(activity); then()
            }
            override fun onAdFailedToShowFullScreenContent(e: com.google.android.gms.ads.AdError) {
                interstitial = null; loadInterstitial(activity); then()
            }
        }
        lastShown = System.currentTimeMillis()
        ad.show(activity)
    }
}

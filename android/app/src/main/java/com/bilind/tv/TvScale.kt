package com.bilind.tv

import android.content.Context
import android.content.res.Configuration

/** ل سەر TV یێ شاشێ وەک 1280 خالی دهژمێریت (وەک نموونێ ل لاپتوپی)، دا هەمی تشت ب قەبارێ دروست دیار ببن. */
object TvScale {
    fun wrap(base: Context): Context {
        if (!Ads.isTv(base)) return base
        val dm = base.resources.displayMetrics
        val w = maxOf(dm.widthPixels, dm.heightPixels)
        val h = minOf(dm.widthPixels, dm.heightPixels)
        val dpi = (w * 160 / 1280).coerceAtLeast(80)
        val cfg = Configuration(base.resources.configuration).apply {
            densityDpi = dpi
            screenWidthDp = w * 160 / dpi
            screenHeightDp = h * 160 / dpi
            smallestScreenWidthDp = screenHeightDp
        }
        return base.createConfigurationContext(cfg)
    }
}

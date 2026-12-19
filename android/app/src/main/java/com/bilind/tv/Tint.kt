package com.bilind.tv

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.view.View
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult

/** ڕەنگێ لۆگۆیێ کەنالی، بۆ ڕەنگکرنا پاشبنەمایێ */
object Tint {
    private val cache = HashMap<String, Int>()
    private val COLORS = intArrayOf(
        0xFFFF3D5A.toInt(), 0xFF2F6BFF.toInt(), 0xFF12A36B.toInt(), 0xFFFF8A00.toInt(),
        0xFF8B5CF6.toInt(), 0xFF0EA5B7.toInt(), 0xFFE11D74.toInt(), 0xFF64748B.toInt()
    )

    fun fallback(c: Channel) = COLORS[c.name.sumOf { it.code } % COLORS.size]

    suspend fun of(ctx: Context, c: Channel): Int {
        cache[c.id]?.let { return it }
        var color = fallback(c)
        if (c.logo.isNotBlank()) {
            runCatching {
                val req = ImageRequest.Builder(ctx).data(Media.url(ctx, c.logo)).allowHardware(false).size(64).build()
                val res = ctx.imageLoader.execute(req)
                val bmp = ((res as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
                if (bmp != null) {
                    val pal = Palette.from(bmp).maximumColorCount(12).generate()
                    color = pal.getVibrantColor(pal.getLightVibrantColor(pal.getDominantColor(color)))
                }
            }
        }
        cache[c.id] = color
        return color
    }

    private var current = 0xFFFF3D5A.toInt()
    private var anim: ValueAnimator? = null

    /** پاشبنەمایێ ڕادیال ب ڕەنگەکێ نوی ب نەرمی دگوهۆڕیت */
    fun apply(view: View, to: Int) {
        val bg = (view.background as? GradientDrawable) ?: GradientDrawable().apply {
            gradientType = GradientDrawable.RADIAL_GRADIENT
            setGradientCenter(0.3f, 0.1f)
            view.background = this
        }
        bg.gradientRadius = view.width.coerceAtLeast(800) * 0.75f
        anim?.cancel()
        anim = ValueAnimator.ofObject(ArgbEvaluator(), current, to).apply {
            duration = 600
            addUpdateListener {
                val c = it.animatedValue as Int
                current = c
                bg.colors = intArrayOf((c and 0x00FFFFFF) or 0x73000000, 0x00000000)
            }
            start()
        }
    }
}

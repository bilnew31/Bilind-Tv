package com.bilind.admin

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Base64
import android.view.TextureView
import android.view.View
import android.view.WindowManager
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * لیستەکا فیلمان ئێک ل دووڤ ئێک تاقی دکەت: کا ڤەدبیت، چەند خولەکە، ۆ وێنەیەکی ژ ناڤ فیلمی دگریت.
 * ئەنجام د فایلەکی دا دهێنە نڤیسین (بۆ Intentی مەزنن)، ۆ پشتی هەر فیلمەکی دهێنە پاراستن.
 */
@OptIn(UnstableApi::class)
class BatchActivity : AppCompatActivity() {
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var items: JSONArray
    private lateinit var view: PlayerView
    private var player: ExoPlayer? = null
    private var at = -1
    private var phase = 0          // 0: ڤەکرن، 1: چوون بۆ ناڤ فیلمی، 2: تمام
    private var tries = 0
    private var minutes = 0
    private var okCount = 0
    private var awayAt = 0L
    private var awayLong = false
    private val file by lazy { File(filesDir, FILE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_batch)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { v, i ->
            val b = i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(b.left, b.top, b.right, b.bottom); WindowInsetsCompat.CONSUMED
        }
        view = findViewById(R.id.player)
        items = runCatching { JSONArray(file.readText()) }.getOrDefault(JSONArray())
        findViewById<ProgressBar>(R.id.bar).max = items.length()
        findViewById<View>(R.id.stop).setOnClickListener { done() }
        for (i in 0 until items.length()) if (items.getJSONObject(i).optBoolean("ok")) okCount++
    }

    override fun onStart() {
        super.onStart()
        if (awayAt > 0 && SystemClock.elapsedRealtime() - awayAt > 3 * 60_000) awayLong = true
        awayAt = 0
        at--                        // یێ نیڤەکری ژ نوی دەست پێ دکەت
        if (at < -1) at = -1
        next()
    }

    override fun onStop() {
        super.onStop()
        awayAt = SystemClock.elapsedRealtime()
        ui.removeCallbacksAndMessages(null)
        player?.release(); player = null
    }

    private fun next() {
        ui.removeCallbacksAndMessages(null)
        player?.release(); player = null
        do at++ while (at < items.length() && items.getJSONObject(at).has("ok"))
        if (at >= items.length()) return done()
        phase = 0; tries = 0; minutes = 0
        val o = items.getJSONObject(at)
        findViewById<TextView>(R.id.name).text = o.optString("name")
        findViewById<TextView>(R.id.count).text = getString(R.string.b_count, at + 1, items.length(), okCount)
        findViewById<ProgressBar>(R.id.bar).progress = at
        val http = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000).setReadTimeoutMs(15000).setUserAgent(TestActivity.UA)
        player = ExoPlayer.Builder(this).build().also { p ->
            view.player = p
            p.volume = 0f
            p.addListener(object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    if (p !== player) return
                    if (phase == 0) opened(p) else if (phase == 1) ui.postDelayed({ if (p === player) grab(p) }, 450)
                }
                override fun onPlayerError(e: PlaybackException) {
                    if (p !== player) return
                    // ڤەبوو بەلێ نەشیا بچیتە ناڤێ: هێشتا فیلمەکێ درستە
                    if (phase == 1) finishItem(true, "", null) else finishItem(false, TestActivity.reason(e), null)
                }
            })
            p.setMediaSource(DefaultMediaSourceFactory(http).createMediaSource(MediaItem.fromUri(o.optString("url"))))
            p.prepare()
        }
        ui.postDelayed({ finishItem(false, "پشتی 25 چرکەیان چ وێنە نەهات", null) }, 25_000)
    }

    private fun opened(p: ExoPlayer) {
        ui.removeCallbacksAndMessages(null)
        if (p.isCurrentMediaItemLive || p.duration == C.TIME_UNSET) return finishItem(false, "ئەڤە پەخشێ ڕاستەوخۆ یە، نە فیلم", null)
        minutes = ((p.duration + 30_000) / 60_000).toInt().coerceAtLeast(1)
        phase = 1
        seek(p)
    }

    private fun seek(p: ExoPlayer) {
        ui.removeCallbacksAndMessages(null)
        ui.postDelayed({ if (p === player) grab(p, last = true) }, 15_000)
        p.seekTo((p.duration * AT[tries]).toLong())
    }

    private fun grab(p: ExoPlayer, last: Boolean = false) {
        val t = view.videoSurfaceView as? TextureView
        val s = p.videoSize
        val b = if (t != null && s.width > 0 && s.height > 0) runCatching {
            val k = maxOf(480f / s.width, 270f / s.height)
            val w = Math.round(s.width * k).coerceAtLeast(480); val h = Math.round(s.height * k).coerceAtLeast(270)
            t.getBitmap(w, h)?.let { Bitmap.createBitmap(it, (w - 480) / 2, (h - 270) / 2, 480, 270) }
        }.getOrNull() else null
        // وێنەیێ ڕەش: جهەکێ دی تاقی بکە
        if (!last && (b == null || dark(b)) && tries < AT.size - 1) { tries++; return seek(p) }
        finishItem(true, "", b)
    }

    private fun dark(b: Bitmap): Boolean {
        var sum = 0L; var n = 0; var min = 255; var max = 0
        for (y in 5 until 270 step 18) for (x in 5 until 480 step 24) {
            val c = b.getPixel(x, y); val l = ((c shr 16 and 255) * 3 + (c shr 8 and 255) * 6 + (c and 255)) / 10
            sum += l; n++; if (l < min) min = l; if (l > max) max = l
        }
        return sum / n < 22 || max - min < 24
    }

    private fun finishItem(ok: Boolean, err: String, poster: Bitmap?) {
        val o = items.getJSONObject(at).put("ok", ok).put("err", err).put("minutes", minutes)
        if (poster != null) o.put("poster", ByteArrayOutputStream().use { poster.compress(Bitmap.CompressFormat.JPEG, 84, it); Base64.encodeToString(it.toByteArray(), Base64.NO_WRAP) })
        if (ok) okCount++
        phase = 2
        save()
        next()
    }

    private fun save() = runCatching { val t = File(filesDir, "$FILE.tmp"); t.writeText(items.toString()); t.renameTo(file) }

    private fun done() { setResult(RESULT_OK, Intent().putExtra("long", awayLong)); finish() }

    companion object {
        const val FILE = "batch.json"
        private val AT = floatArrayOf(.3f, .45f, .6f)
    }
}

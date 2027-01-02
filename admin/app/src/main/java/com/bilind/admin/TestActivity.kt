package com.bilind.admin

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView

/** تاقیکرنا لینکی ب هەمان پلەیەرێ Bilind TV: ئەگەر ل ڤێرە کار بکەت، د ئەپی ژی دا کار دکەت */
@OptIn(UnstableApi::class)
class TestActivity : AppCompatActivity() {
    private var player: ExoPlayer? = null
    private val ui = Handler(Looper.getMainLooper())
    private var ok = false
    private var err = ""
    private var minutes = 0
    private val url by lazy { intent.getStringExtra("url").orEmpty() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_test)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { v, i ->
            val b = i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(b.left, b.top, b.right, b.bottom); WindowInsetsCompat.CONSUMED
        }
        findViewById<TextView>(R.id.name).text = intent.getStringExtra("name")
        findViewById<View>(R.id.close).setOnClickListener { finish() }
    }

    override fun onStart() {
        super.onStart()
        val status = findViewById<TextView>(R.id.status)
        val loading = findViewById<View>(R.id.loading)
        status.setText(R.string.t_loading)
        loading.visibility = View.VISIBLE
        val referer = intent.getStringExtra("referer").orEmpty()
        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(15000).setReadTimeoutMs(15000)
            .setUserAgent(intent.getStringExtra("agent").orEmpty().ifBlank { UA })
            .setDefaultRequestProperties(if (referer.isBlank()) emptyMap() else mapOf("Referer" to referer, "Origin" to referer.trimEnd('/')))
        fun fail(text: String) {
            err = text; ok = false; result()
            loading.visibility = View.GONE
            status.text = getString(R.string.t_bad) + "\n" + text
        }
        val late = Runnable { if (!ok && err.isEmpty()) fail("پشتی 25 چرکەیان چ وێنە نەهات") }
        player = ExoPlayer.Builder(this).build().also { p ->
            findViewById<PlayerView>(R.id.player).player = p
            p.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY && p.duration != C.TIME_UNSET) minutes = ((p.duration + 30_000) / 60_000).toInt().coerceAtLeast(1)
                }
                override fun onRenderedFirstFrame() {
                    ui.removeCallbacks(late)
                    ok = true; err = ""; loading.visibility = View.GONE
                    val v = p.videoSize
                    status.text = getString(R.string.t_ok) + (if (v.height > 0) "  ·  ${v.width}×${v.height}" else "")
                    if (p.duration != C.TIME_UNSET) minutes = ((p.duration + 30_000) / 60_000).toInt().coerceAtLeast(1)
                    result()
                }
                override fun onPlayerError(e: PlaybackException) {
                    ui.removeCallbacks(late)
                    fail(reason(e) + "\n" + e.errorCodeName)
                }
            })
            val item = MediaItem.Builder().setUri(url)
                .setMimeType(if (url.contains(".m3u8")) MimeTypes.APPLICATION_M3U8 else null).build()
            if (intent.getBooleanExtra("film", false)) p.setMediaSource(DefaultMediaSourceFactory(http).createMediaSource(MediaItem.fromUri(url)))
            else p.setMediaSource(HlsMediaSource.Factory(http).setAllowChunklessPreparation(true).createMediaSource(item))
            p.prepare()
            p.playWhenReady = true
        }
        ui.postDelayed(late, 25_000)
    }

    private fun result() = setResult(RESULT_OK, Intent().putExtra("ok", ok).putExtra("err", err).putExtra("minutes", minutes).putExtra("url", url))

    override fun onStop() {
        super.onStop()
        ui.removeCallbacksAndMessages(null)
        player?.release(); player = null
    }

    companion object {
        /** خەلەتیا پلەیەری ب کوردی */
        fun reason(e: PlaybackException): String = when (e.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "سێرڤەر بەرسڤێ نادەت، یان ئینتەرنێت نینە"
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "سێرڤەری لینک ڕەتکر (گرتی یان ژێبری یە)"
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "ل ڤی لینکی چ نینە"
            in 3000..3999 -> "ئەڤ لینکە نە یێ پەخشێ یە (m3u8)"
            in 4000..4999 -> "مۆبایل نەشێت ڤی جۆرێ ڤیدیۆیێ ڤەکەت"
            in 6000..6999 -> "پەخش ب DRM هاتیە قفلکرن"
            else -> "خەلەتیەک چێبوو"
        }

        /** هەمان User-Agent یێ Bilind TV */
        const val UA = "Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"
    }
}

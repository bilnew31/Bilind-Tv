package com.bilind.tv

import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.util.UnstableApi
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.PlayerView

@OptIn(UnstableApi::class)
class PlayerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_NAMES = "names"
        const val EXTRA_URLS = "urls"
        const val EXTRA_INDEX = "index"
        const val EXTRA_IDS = "ids"
        const val EXTRA_REFERERS = "referers"
        const val EXTRA_AGENTS = "agents"
        // هندەک سێرڤەر تنێ ب براوزەرێ بەرسڤێ ددەن
        const val DEFAULT_UA = "Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"
    }

    private var player: ExoPlayer? = null
    private lateinit var view: PlayerView
    private lateinit var title: TextView
    private lateinit var error: TextView
    private lateinit var loading: ProgressBar
    private lateinit var names: Array<String>
    private lateinit var urls: Array<String>
    private var referers: Array<String> = emptyArray()
    private var agents: Array<String> = emptyArray()
    private var index = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        view = findViewById(R.id.playerView)
        title = findViewById(R.id.title)
        error = findViewById(R.id.error)
        loading = findViewById(R.id.loading)
        names = intent.getStringArrayExtra(EXTRA_NAMES) ?: emptyArray()
        urls = intent.getStringArrayExtra(EXTRA_URLS) ?: emptyArray()
        referers = intent.getStringArrayExtra(EXTRA_REFERERS) ?: emptyArray()
        agents = intent.getStringArrayExtra(EXTRA_AGENTS) ?: emptyArray()
        index = savedInstanceState?.getInt(EXTRA_INDEX) ?: intent.getIntExtra(EXTRA_INDEX, 0)
        if (urls.isEmpty()) { finish(); return }

        findViewById<View>(R.id.prev).setOnClickListener { change(-1) }
        findViewById<View>(R.id.next).setOnClickListener { change(+1) }
        view.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { v ->
            findViewById<View>(R.id.top).visibility = v
        })
    }

    override fun onStart() {
        super.onStart()
        player = ExoPlayer.Builder(this).build().also { p ->
            // کوالیتی ژ ڕێکخستنێ
            getSharedPreferences("bilind", MODE_PRIVATE).getString("quality", "auto")?.toIntOrNull()?.let { h ->
                p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setMaxVideoSize(Int.MAX_VALUE, h).build()
            }
            view.player = p
            p.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    loading.visibility = if (state == Player.STATE_BUFFERING) View.VISIBLE else View.GONE
                    if (state == Player.STATE_READY) error.visibility = View.GONE
                }
                override fun onPlayerError(e: PlaybackException) {
                    loading.visibility = View.GONE
                    // پەخشا ڕاستەوخۆ پاش کەفت: ئێکسەر دزڤڕیتە دەمێ نوکە
                    if (e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                        player?.seekToDefaultPosition(); player?.prepare(); return
                    }
                    var cause: Throwable? = e.cause
                    var http = 0
                    while (cause != null) {
                        if (cause is HttpDataSource.InvalidResponseCodeException) { http = cause.responseCode; break }
                        cause = cause.cause
                    }
                    val offline = http == 404 || http == 403 || http == 410 ||
                        e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                        e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                    error.text = if (offline) getString(R.string.stream_offline)
                        else getString(R.string.stream_error) + "\n\n(" + e.errorCodeName + (if (http > 0) " · HTTP $http" else "") + ")"
                    error.visibility = View.VISIBLE
                    // پشتی ١٥ چرکەیان ب خۆ دیسا تاقی دکەت
                    scheduleRetry()
                }
            })
        }
        playCurrent()
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacks(retry)
        player?.release()
        player = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(EXTRA_INDEX, index)
    }

    private fun playCurrent() {
        val p = player ?: return
        if (urls.isEmpty()) return
        handler.removeCallbacks(retry)
        title.text = names.getOrElse(index) { "" }
        error.visibility = View.GONE
        val headers = mutableMapOf<String, String>()
        referers.getOrNull(index)?.takeIf { it.isNotBlank() }?.let { headers["Referer"] = it; headers["Origin"] = it.trimEnd('/') }
        val source = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(15000)
            .setUserAgent(agents.getOrNull(index)?.takeIf { it.isNotBlank() } ?: DEFAULT_UA)
            .setDefaultRequestProperties(headers)
        val item = MediaItem.Builder()
            .setUri(urls[index])
            .setMimeType(if (urls[index].contains(".m3u8")) MimeTypes.APPLICATION_M3U8 else null)
            .build()
        p.setMediaSource(HlsMediaSource.Factory(source).setAllowChunklessPreparation(true).createMediaSource(item))
        p.prepare()
        p.playWhenReady = true
        view.showController()
    }

    // تاقیکرنا ب خۆ: هەر ١٥ چرکەیان، دەمێ کەنال ڤەمری بیت
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val retry = Runnable { playCurrent() }
    private fun scheduleRetry() {
        handler.removeCallbacks(retry)
        handler.postDelayed(retry, 15_000)
    }

    private fun saveLast() {
        intent.getStringArrayExtra(EXTRA_IDS)?.getOrNull(index)?.let {
            getSharedPreferences("bilind", MODE_PRIVATE).edit().putString("lastId", it).apply()
        }
    }

    private fun change(step: Int) {
        index = (index + step + urls.size) % urls.size
        saveLast()
        playCurrent()
    }

    // ڕیمۆتا تیڤی: ▲ ▼ و Channel +/- بۆ گوهۆڕینا کەنالی
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val controlsOpen = view.isControllerFullyVisible
            when (event.keyCode) {
                KeyEvent.KEYCODE_CHANNEL_UP -> { change(-1); return true }
                KeyEvent.KEYCODE_CHANNEL_DOWN -> { change(+1); return true }
                KeyEvent.KEYCODE_DPAD_UP -> if (!controlsOpen) { change(-1); return true }
                KeyEvent.KEYCODE_DPAD_DOWN -> if (!controlsOpen) { change(+1); return true }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

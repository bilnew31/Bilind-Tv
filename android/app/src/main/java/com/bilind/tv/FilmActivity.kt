package com.bilind.tv

import android.content.Context
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView

/**
 * پلەیەرێ فیلمان: ڕاوەستان، پێشڤەبرن، پاشڤەبرن، و بەردەوامبوون ژ جهێ تو لێ ماینە.
 * ڕیمۆت: OK = ڕاوەستان/لێدان · ◀ ▶ = 10 چرکە (ب گرتنێ زویتر) · Back = زڤڕین
 */
@OptIn(UnstableApi::class)
class FilmActivity : AppCompatActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(TvScale.wrap(newBase))
    }

    companion object {
        const val EXTRA_ID = "id"
        const val EXTRA_NAME = "name"
        const val EXTRA_URL = "url"
        const val EXTRA_INFO = "info"
        const val EXTRA_EXTRA = "extra"
    }

    private var player: ExoPlayer? = null
    private lateinit var view: PlayerView
    private lateinit var error: TextView
    private lateinit var loading: ProgressBar
    private val prefs by lazy { getSharedPreferences("bilind", MODE_PRIVATE) }
    private val key by lazy { "film_" + intent.getStringExtra(EXTRA_ID) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Config.paint(this)
        setContentView(R.layout.activity_film)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        view = findViewById(R.id.filmView)
        error = findViewById(R.id.error)
        loading = findViewById(R.id.loading)
        findViewById<TextView>(R.id.filmName).text = intent.getStringExtra(EXTRA_NAME)
        findViewById<TextView>(R.id.filmInfo).text =
            listOfNotNull(intent.getStringExtra(EXTRA_INFO), intent.getStringExtra(EXTRA_EXTRA)).joinToString("\n") { "\u200F$it" }
        findViewById<View>(R.id.closeBtn).setOnClickListener { finish() }
        val head = findViewById<View>(R.id.filmHead)
        view.setShowNextButton(false)
        view.setShowPreviousButton(false)
        view.controllerShowTimeoutMs = 4000
        view.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { head.visibility = it })
    }

    override fun onStart() {
        super.onStart()
        val url = intent.getStringExtra(EXTRA_URL) ?: run { finish(); return }
        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20000)
            .setReadTimeoutMs(20000)
            .setUserAgent(PlayerActivity.DEFAULT_UA)
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(http))
            // فیلم ژ سێرڤەرەکێ دوور دهێت: پتر ل پێشیێ بار دکەت
            .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(30_000, 120_000, 2_500, 5_000).build())
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build().also { p ->
                view.player = p
                p.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        loading.visibility = if (state == Player.STATE_BUFFERING) View.VISIBLE else View.GONE
                        if (state == Player.STATE_READY) error.visibility = View.GONE
                        if (state == Player.STATE_ENDED) { prefs.edit().remove(key).apply(); finish() }
                    }
                    override fun onPlayerError(e: PlaybackException) {
                        savePos()
                        loading.visibility = View.GONE
                        error.text = getString(R.string.film_error) + "\n(" + e.errorCodeName + ")"
                        error.visibility = View.VISIBLE
                    }
                })
                val from = prefs.getLong(key, 0L)
                p.setMediaItem(MediaItem.fromUri(url), if (from > 0) from else C.TIME_UNSET)
                p.prepare()
                p.playWhenReady = true
            }
        view.showController()
    }

    private fun savePos() {
        val p = player ?: return
        val pos = p.currentPosition
        val dur = p.duration
        // د دەستپێکێ یان دوماهیێ دا: جارا بهێت ژ سەری دەست پێ دکەت
        if (pos < 30_000 || (dur != C.TIME_UNSET && pos > dur - 60_000)) prefs.edit().remove(key).apply()
        else prefs.edit().putLong(key, pos).apply()
    }

    override fun onStop() {
        super.onStop()
        savePos()
        view.player = null
        player?.release()
        player = null
    }

    private fun seekBy(ms: Long) {
        val p = player ?: return
        val end = if (p.duration == C.TIME_UNSET) Long.MAX_VALUE else (p.duration - 2_000).coerceAtLeast(0)
        p.seekTo((p.currentPosition + ms).coerceIn(0, end))
        view.showController()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val step = if (event.repeatCount > 6) 30_000L else 10_000L
        val down = event.action == KeyEvent.ACTION_DOWN
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> { if (down) seekBy(-step); return true }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { if (down) seekBy(step); return true }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                if (down && event.repeatCount == 0) toggle()
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> { if (down) view.showController(); return true }
            KeyEvent.KEYCODE_PROG_RED -> { if (down) finish(); return true }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun toggle() {
        val p = player ?: return
        if (p.playerError != null) { error.visibility = View.GONE; p.prepare(); p.play() }
        else if (p.playWhenReady) p.pause() else p.play()
        view.showController()
    }
}

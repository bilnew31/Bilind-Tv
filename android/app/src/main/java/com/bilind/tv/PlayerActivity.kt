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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

@OptIn(UnstableApi::class)
class PlayerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_NAMES = "names"
        const val EXTRA_URLS = "urls"
        const val EXTRA_INDEX = "index"
    }

    private var player: ExoPlayer? = null
    private lateinit var view: PlayerView
    private lateinit var title: TextView
    private lateinit var error: TextView
    private lateinit var loading: ProgressBar
    private lateinit var names: Array<String>
    private lateinit var urls: Array<String>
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
            view.player = p
            p.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    loading.visibility = if (state == Player.STATE_BUFFERING) View.VISIBLE else View.GONE
                    if (state == Player.STATE_READY) error.visibility = View.GONE
                }
                override fun onPlayerError(e: PlaybackException) {
                    loading.visibility = View.GONE
                    error.visibility = View.VISIBLE
                }
            })
        }
        playCurrent()
    }

    override fun onStop() {
        super.onStop()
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
        title.text = names.getOrElse(index) { "" }
        error.visibility = View.GONE
        val item = MediaItem.Builder()
            .setUri(urls[index])
            .setMimeType(if (urls[index].contains(".m3u8")) MimeTypes.APPLICATION_M3U8 else null)
            .build()
        p.setMediaItem(item)
        p.prepare()
        p.playWhenReady = true
        view.showController()
    }

    private fun change(step: Int) {
        index = (index + step + urls.size) % urls.size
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

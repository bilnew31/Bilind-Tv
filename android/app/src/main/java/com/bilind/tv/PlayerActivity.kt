package com.bilind.tv

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.PlayerView
import coil.load
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(UnstableApi::class)
class PlayerActivity : AppCompatActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(TvScale.wrap(newBase))
    }

    companion object {
        const val EXTRA_IDS = "ids"
        const val EXTRA_NAMES = "names"
        const val EXTRA_URLS = "urls"
        const val EXTRA_LOGOS = "logos"
        const val EXTRA_GROUPS = "groups"
        const val EXTRA_INDEX = "index"
        const val EXTRA_ORDER = "order"
        const val EXTRA_REFERERS = "referers"
        const val EXTRA_AGENTS = "agents"
        // هندەک سێرڤەر تنێ ب براوزەرێ بەرسڤێ ددەن
        const val DEFAULT_UA = "Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"
    }

    private var player: ExoPlayer? = null
    private lateinit var view: PlayerView
    private lateinit var error: TextView
    private lateinit var loading: ProgressBar
    private lateinit var infobar: View
    private lateinit var top: View
    private lateinit var numEntry: TextView
    private var ids: Array<String> = emptyArray()
    private var names: Array<String> = emptyArray()
    private var urls: Array<String> = emptyArray()
    private var logos: Array<String> = emptyArray()
    private var groups: Array<String> = emptyArray()
    private var referers: Array<String> = emptyArray()
    private var agents: Array<String> = emptyArray()
    private var index = 0
    /** ئەو کەنالێت ▲▼ تێدا دگەڕن (ژمارێت جهێ وان د لیستا تمام دا) */
    private var order = IntArray(0)
    private var quality = ""
    private val ui = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Config.paint(this)
        setContentView(R.layout.activity_player)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        view = findViewById(R.id.playerView)
        error = findViewById(R.id.error)
        loading = findViewById(R.id.loading)
        infobar = findViewById(R.id.infobar)
        top = findViewById(R.id.top)
        numEntry = findViewById(R.id.numEntry)
        ids = intent.getStringArrayExtra(EXTRA_IDS) ?: emptyArray()
        names = intent.getStringArrayExtra(EXTRA_NAMES) ?: emptyArray()
        urls = intent.getStringArrayExtra(EXTRA_URLS) ?: emptyArray()
        logos = intent.getStringArrayExtra(EXTRA_LOGOS) ?: emptyArray()
        groups = intent.getStringArrayExtra(EXTRA_GROUPS) ?: emptyArray()
        referers = intent.getStringArrayExtra(EXTRA_REFERERS) ?: emptyArray()
        agents = intent.getStringArrayExtra(EXTRA_AGENTS) ?: emptyArray()
        index = savedInstanceState?.getInt(EXTRA_INDEX) ?: intent.getIntExtra(EXTRA_INDEX, 0)
        if (urls.isEmpty()) { finish(); return }
        order = savedInstanceState?.getIntArray(EXTRA_ORDER) ?: intent.getIntArrayExtra(EXTRA_ORDER) ?: IntArray(urls.size) { it }

        findViewById<TextView>(R.id.ibBrandText).text = SpannableString("Bilind TV").apply {
            setSpan(ForegroundColorSpan(0xFFFFB020.toInt()), 7, 9, 0)
        }
        findViewById<View>(R.id.prev).setOnClickListener { change(+1) }   // ▲
        findViewById<View>(R.id.next).setOnClickListener { change(-1) }   // ▼
        findViewById<View>(R.id.closeBtn).setOnClickListener { finish() }
        findViewById<View>(R.id.proot).setOnClickListener { showInfo() }
        infobar.alpha = 0f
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
                override fun onVideoSizeChanged(size: VideoSize) {
                    quality = when {
                        size.height >= 1000 -> "FHD"
                        size.height >= 700 -> "HD"
                        size.height > 0 -> "SD"
                        else -> ""
                    }
                    fillInfo(false)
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
                    scheduleRetry()
                }
            })
        }
        playCurrent()
    }

    override fun onStop() {
        super.onStop()
        ui.removeCallbacksAndMessages(null)
        player?.release()
        player = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(EXTRA_INDEX, index)
        outState.putIntArray(EXTRA_ORDER, order)
    }

    private fun playCurrent() {
        val p = player ?: return
        if (urls.isEmpty()) return
        ui.removeCallbacks(retry)
        error.visibility = View.GONE
        quality = ""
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
        ids.getOrNull(index)?.let { UserPrefs.pushRecent(this, it) }
        fillInfo(true)
        showInfo()
    }

    // ================= شریتێ زانیاریێ =================
    private fun fillInfo(loadLogo: Boolean) {
        val ib = infobar
        ib.findViewById<TextView>(R.id.ibNum).text = (index + 1).toString()
        ib.findViewById<TextView>(R.id.ibName).text = names.getOrElse(index) { "" }
        ib.findViewById<TextView>(R.id.ibGroup).text = groups.getOrElse(index) { "" }
        ib.findViewById<TextView>(R.id.ibQuality).apply { text = quality; visibility = if (quality.isEmpty()) View.GONE else View.VISIBLE }
        val fav = ChannelRepo.favorites(this).contains(ids.getOrNull(index))
        ib.findViewById<TextView>(R.id.ibStar).setTextColor(if (fav) 0xFFFFB020.toInt() else 0x40FFFFFF)
        ib.findViewById<TextView>(R.id.ibClock).text = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        if (loadLogo) {
            val logo = ib.findViewById<ImageView>(R.id.ibLogo)
            val path = logos.getOrElse(index) { "" }
            if (path.isNotBlank()) logo.load(Media.url(this, path)) else logo.setImageDrawable(null)
            // ڕەنگێ شریتی ب ڕەنگێ کەنالی
            val ch = Channel(ids.getOrElse(index) { "" }, names.getOrElse(index) { "" }, "", path, "", false)
            lifecycleScope.launch {
                val c = Tint.of(this@PlayerActivity, ch)
                ib.findViewById<View>(R.id.ibBox).background = android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.RIGHT_LEFT,
                    intArrayOf((c and 0x00FFFFFF) or 0x66000000, 0xF20A0F24.toInt())
                ).apply {
                    cornerRadius = 22 * resources.displayMetrics.density
                    setStroke(1, 0x33FFFFFF)
                }
                // ڕەخێ نیشانا Bilind TV ب ڕەنگێ کەنالی
                ib.findViewById<View>(R.id.ibBrand).background = android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(0xFF0E1430.toInt(), 0xFF1C2547.toInt())
                ).apply {
                    cornerRadius = 999f
                    setStroke((2 * resources.displayMetrics.density).toInt(), (c and 0x00FFFFFF) or 0xFF000000.toInt())
                }
            }
        }
    }

    private val hideInfo = Runnable {
        infobar.animate().alpha(0f).translationY(60f).setDuration(300).start()
        top.animate().alpha(0f).setDuration(300).start()
    }

    private fun showInfo() {
        infobar.animate().alpha(1f).translationY(0f).setDuration(300).start()
        top.animate().alpha(1f).setDuration(200).start()
        ui.removeCallbacks(hideInfo)
        ui.postDelayed(hideInfo, 4000)
    }

    // تاقیکرنا ب خۆ: هەر ١٥ چرکەیان، دەمێ کەنال ڤەمری بیت
    private val retry = Runnable { playCurrent() }
    private fun scheduleRetry() {
        ui.removeCallbacks(retry)
        ui.postDelayed(retry, 15_000)
    }

    /** +1 = کەنالا پاشتر (ژمارا مەزنتر) · −1 = کەنالا بەری — تنێ د ناڤ وێ لیستێ دا */
    private fun change(step: Int) {
        if (order.isEmpty()) order = IntArray(urls.size) { it }
        val pos = order.indexOf(index)
        index = if (pos < 0) {
            // ئەگەر کەنال نە د لیستێ دا بیت: نێزیکترین کەنال ب وێ ئاراستێ
            (if (step > 0) order.firstOrNull { it > index } ?: order.first() else order.lastOrNull { it < index } ?: order.last())
        } else order[(pos + step + order.size) % order.size]
        playCurrent()
    }

    private fun toggleFav() {
        val id = ids.getOrNull(index) ?: return
        val f = ChannelRepo.favorites(this)
        if (!f.add(id)) f.remove(id)
        ChannelRepo.saveFavorites(this, f)
        fillInfo(false); showInfo()
    }

    // ================= ڕیمۆت =================
    private var numBuf = ""
    private val numGo = Runnable {
        val n = numBuf.toIntOrNull(); numBuf = ""
        numEntry.visibility = View.GONE
        if (n != null && n in 1..urls.size) { index = n - 1; order = IntArray(urls.size) { it }; playCurrent() }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val k = event.keyCode
            val digit = when (k) {
                in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> k - KeyEvent.KEYCODE_0
                in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> k - KeyEvent.KEYCODE_NUMPAD_0
                else -> -1
            }
            if (digit >= 0) {
                if (numBuf.length < 4) numBuf += digit
                numEntry.text = numBuf; numEntry.visibility = View.VISIBLE
                ui.removeCallbacks(numGo); ui.postDelayed(numGo, 1500)
                return true
            }
            when (k) {
                KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_DPAD_UP -> { change(+1); return true }
                KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_DPAD_DOWN -> { change(-1); return true }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_PROG_BLUE, KeyEvent.KEYCODE_INFO -> { showInfo(); return true }
                KeyEvent.KEYCODE_PROG_GREEN -> { toggleFav(); return true }
                KeyEvent.KEYCODE_PROG_RED -> { finish(); return true }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

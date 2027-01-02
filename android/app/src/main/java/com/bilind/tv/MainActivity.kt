package com.bilind.tv

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.SpannableString
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(UnstableApi::class)
class MainActivity : AppCompatActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(TvScale.wrap(newBase))
    }

    private enum class Tab { HOME, CATS, GROUP, FILMS, QURAN, KIDS, SEARCH, FAV, SETTINGS }
    private var tab = Tab.HOME

    private lateinit var rows: RecyclerView
    private lateinit var rowsAdapter: RowsAdapter
    private lateinit var tiles: RecyclerView
    private lateinit var grid: RecyclerView
    private lateinit var gridAdapter: CardAdapter
    private lateinit var filmAdapter: CardAdapter
    private var films = FilmData()
    private var filmSub = "all"
    private lateinit var search: EditText
    private lateinit var progress: ProgressBar
    private lateinit var numEntry: TextView
    private lateinit var toast: TextView

    private var original: List<Channel> = emptyList()      // ڕێزا سێرڤەری
    private var channels: List<Channel> = emptyList()      // ڕێزا بکارئینەری (ژمارە ژ ڤێرێ)
    private var promos: List<Promo> = emptyList()
    private var numbers = mapOf<String, Int>()
    private var favs = mutableSetOf<String>()
    private var shown: List<Channel> = emptyList()
    private var group: Group = Groups.ku
    private var sub = "all"
    private var editMode = false
    private var picked: String? = null

    private val tv by lazy { Ads.isTv(this) }
    private val prefs by lazy { getSharedPreferences("bilind", Context.MODE_PRIVATE) }
    private val ui = Handler(Looper.getMainLooper())

    private lateinit var cb: Callbacks
    private lateinit var hero: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Config.paint(this)
        setContentView(R.layout.activity_main)
        rows = findViewById(R.id.rows)
        tiles = findViewById(R.id.tiles)
        grid = findViewById(R.id.grid)
        search = findViewById(R.id.search)
        progress = findViewById(R.id.progress)
        numEntry = findViewById(R.id.numEntry)
        toast = findViewById(R.id.toast)
        favs = ChannelRepo.favorites(this)

        findViewById<TextView>(R.id.brand).text = SpannableString("Bilind TV").apply {
            setSpan(ForegroundColorSpan(0xFFFFB020.toInt()), 7, 9, 0)
        }

        cb = Callbacks(
            numberOf = { numbers[it.id] ?: 0 },
            isFav = { favs.contains(it.id) },
            onFocus = { onChannelFocus(it) },
            onPlay = { c, list -> onCardClick(c, list) },
            onLong = { if (!FilmRepo.isFilm(it)) toggleFav(it) },
            isPicked = { it.id == picked },
            showNumbers = { editMode && tab == Tab.GROUP }
        )
        // پێشانگەه و ڕیکلام دبنە پارچەک ژ لیستێ، دا دگەل دوگمەیا خوارێ بچنە سەری
        hero = findViewById(R.id.hero)
        (hero.parent as ViewGroup).removeView(hero)
        rowsAdapter = RowsAdapter(cb, hero)
        rows.layoutManager = LinearLayoutManager(this)
        rows.adapter = rowsAdapter
        rows.itemAnimator = null

        val widthDp = resources.displayMetrics.widthPixels / resources.displayMetrics.density
        val usable = if (tv) widthDp - 120 else widthDp - 30
        gridAdapter = CardAdapter(emptyList(), CardKind.WIDE, cb, fill = true)
        grid.layoutManager = GridLayoutManager(this, if (tv) 5 else (usable / 215).toInt().coerceIn(2, 4))
        filmAdapter = CardAdapter(emptyList(), CardKind.FILM, cb, fill = true)
        grid.adapter = gridAdapter
        grid.itemAnimator = null

        tiles.layoutManager = GridLayoutManager(this, if (tv) 4 else 2)
        tiles.adapter = TilesAdapter({ g -> channels.filter(g.match) }) { g -> openGroup(g) }

        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { if (tab == Tab.SEARCH) applyList() }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        findViewById<View>(R.id.back).setOnClickListener { leaveEdit(); showTab(Tab.CATS) }
        findViewById<View>(R.id.edit).setOnClickListener { toggleEdit() }
        findViewById<View>(R.id.reset).setOnClickListener {
            UserPrefs.resetOrder(this); applyOrder(); picked = null; applyList(); buildRows(); flash(getString(R.string.order_reset))
        }
        setupWeather()

        buildMenu()
        applyLogo()
        startClock()
        // شاشەیا دەستپێکێ: ~2 چرکە
        val splash = findViewById<View>(R.id.splash)
        if (savedInstanceState == null) {
            findViewById<View>(R.id.splashLogo).apply { scaleX = 0.7f; scaleY = 0.7f; alpha = 0f; animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(600).start() }
            ui.postDelayed({ splash.animate().alpha(0f).setDuration(500).withEndAction { splash.visibility = View.GONE }.start() }, 1800)
        } else splash.visibility = View.GONE

        lifecycleScope.launch {
            progress.visibility = View.VISIBLE
            val filmsJob = async { FilmRepo.load(this@MainActivity) }
            val data = ChannelRepo.load(this@MainActivity)
            films = filmsJob.await()
            applyConfig()
            progress.visibility = View.GONE
            original = data.channels
            promos = data.promos
            applyOrder()
            buildRows()
            tiles.adapter?.notifyDataSetChanged()
            startPromos()
            val hello = Config.welcome(this@MainActivity, channels.size, channels.count { Groups.isKurdish(it) })
            hero.findViewById<TextView>(R.id.welcomeText).text = hello
            findViewById<TextView>(R.id.topWelcome).text = hello
            showTab(Tab.HOME)
            if (savedInstanceState == null && prefs.getBoolean("startLast", false)) {
                prefs.getString("lastId", null)?.let { id -> channels.firstOrNull { it.id == id }?.let { openPlayer(it) } }
            }
        }

        Ads.init(this)
        Ads.showBanner(this, findViewById(R.id.adContainer))
        findViewById<TextView>(R.id.version).text = "v${BuildConfig.VERSION_NAME} · ${BuildConfig.VERSION_CODE}"
        lifecycleScope.launch {
            val latest = UpdateChecker.latestBuild()
            if (latest > BuildConfig.VERSION_CODE) {
                findViewById<TextView>(R.id.update).apply {
                    text = getString(R.string.update_available)
                    visibility = View.VISIBLE
                    isFocusable = true; isClickable = true
                    setOnClickListener { v -> lifecycleScope.launch { Updater.downloadAndInstall(this@MainActivity, v as TextView) } }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        favs = ChannelRepo.favorites(this)
        if (channels.isNotEmpty() && tab == Tab.HOME) buildRows()
    }

    // ================= ڕێزکرن و ژمارە =================
    private fun applyOrder() {
        channels = UserPrefs.applyOrder(this, original)
        numbers = channels.mapIndexed { i, c -> c.id to i + 1 }.toMap()
    }

    // ================= مێنیو =================
    private data class MenuItem(val tab: Tab, val icon: String, val label: Int)
    private val menuItems = listOf(
        MenuItem(Tab.HOME, "🏠", R.string.tab_home), MenuItem(Tab.CATS, "🗂", R.string.tab_cats),
        MenuItem(Tab.FILMS, "🍿", R.string.tab_films),
        MenuItem(Tab.QURAN, "📖", R.string.tab_quran), MenuItem(Tab.KIDS, "🧒", R.string.tab_kids),
        MenuItem(Tab.SEARCH, "🔍", R.string.tab_search), MenuItem(Tab.FAV, "★", R.string.tab_fav),
        MenuItem(Tab.SETTINGS, "⚙", R.string.tab_settings)
    )

    private val textKeys = mapOf(Tab.HOME to "tab_home", Tab.CATS to "tab_cats", Tab.FILMS to "tab_films", Tab.QURAN to "tab_quran",
        Tab.KIDS to "tab_kids", Tab.SEARCH to "tab_search", Tab.FAV to "tab_fav", Tab.SETTINGS to "tab_settings")

    /** موبایل: ناڤێ کورت بۆ قورئانێ، دا نەهێتە بڕین */
    private fun menuLabel(m: MenuItem) = Config.text(this, textKeys.getValue(m.tab), if (!tv && m.tab == Tab.QURAN) R.string.tab_quran_short else m.label)

    /** ڕێکخستنێن ژ Bilind Admin، پشتی هاتنا لیستێ */
    private fun applyConfig() {
        for (id in listOf(R.id.menu, R.id.bottomBar)) {
            val box = findViewById<LinearLayout>(id)
            for (i in 0 until box.childCount) menuItems.firstOrNull { it.tab == box.getChildAt(i).tag }
                ?.let { box.getChildAt(i).findViewById<TextView>(R.id.mlabel).text = menuLabel(it) }
        }
        if (tv) findViewById<LinearLayout>(R.id.side).let { s -> s.post { fitMenu(s, findViewById(R.id.menu)) } }
        group = Groups.ku
        applyLogo()
        loadWeather()
        findViewById<TextView>(R.id.message).apply {
            val m = Config.message?.takeIf { it.active(Config.today()) }
            text = m?.text.orEmpty()
            visibility = if (m != null) View.VISIBLE else View.GONE
        }
    }

    private fun applyLogo() {
        if (Config.logo.isBlank()) return
        val side = findViewById<LinearLayout>(R.id.side).getChildAt(0) as? ImageView
        for (v in listOfNotNull(side, findViewById(R.id.splashLogo))) v.load(Media.url(this, Config.logo)) { error(R.drawable.ic_launcher) }
    }

    private fun buildMenu() {
        val side = findViewById<LinearLayout>(R.id.side)
        val menu = findViewById<LinearLayout>(R.id.menu)
        val bottom = findViewById<LinearLayout>(R.id.bottomBar)
        val d = resources.displayMetrics.density
        if (tv) {
            for (m in menuItems) {
                val v = layoutInflater.inflate(R.layout.item_menu, menu, false)
                v.findViewById<TextView>(R.id.micon).text = m.icon
                v.findViewById<TextView>(R.id.mlabel).text = menuLabel(m)
                v.tag = m.tab
                v.setOnClickListener { showTab(m.tab) }
                menu.addView(v)
            }
            // TV: مێنیو ل سەری
            val frame = findViewById<LinearLayout>(R.id.frame)
            frame.orientation = LinearLayout.VERTICAL
            side.orientation = LinearLayout.HORIZONTAL
            side.gravity = android.view.Gravity.CENTER_VERTICAL
            side.background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xF50A0F24.toInt(), 0x000A0F24))
            side.setPadding((22 * d).toInt(), 0, (22 * d).toInt(), 0)
            side.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (84 * d).toInt())
            (side.getChildAt(0).layoutParams as LinearLayout.LayoutParams).apply {
                width = (54 * d).toInt(); height = (54 * d).toInt(); bottomMargin = 0; marginStart = 0
            }
            side.addView(TextView(this).apply {
                text = SpannableString("Bilind TV").apply { setSpan(ForegroundColorSpan(0xFFFFB020.toInt()), 7, 9, 0) }
                setTextColor(0xFFFFFFFF.toInt()); textSize = 24f; setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginStart = (10 * d).toInt(); marginEnd = (14 * d).toInt()
                }
            }, 1)
            menu.orientation = LinearLayout.HORIZONTAL
            menu.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            side.post { fitMenu(side, menu) }
            for (i in 0 until menu.childCount) {
                val v = menu.getChildAt(i) as LinearLayout
                v.background = getDrawable(R.drawable.menu_top)
                v.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (54 * d).toInt()).apply { marginEnd = (6 * d).toInt() }
                v.setPadding((15 * d).toInt(), 0, (15 * d).toInt(), 0)
                v.findViewById<TextView>(R.id.micon).apply { textSize = 22f; layoutParams.width = ViewGroup.LayoutParams.WRAP_CONTENT }
                v.findViewById<TextView>(R.id.mlabel).apply {
                    visibility = View.VISIBLE; textSize = 18f; setTextColor(0xFFE6EBFF.toInt())
                    (layoutParams as LinearLayout.LayoutParams).marginStart = (8 * d).toInt()
                }
                // دوگمەیا ل سەر: پچەکێ مەزنتر
                v.setOnFocusChangeListener { x, f -> val k = if (f) 1.08f else 1f; x.animate().scaleX(k).scaleY(k).setDuration(130).start() }
            }
            // کاتژمێر دچیتە د مێنیوێ دا · شریتێ ناڤی یێ کەڤن نامینیت
            val brand = findViewById<View>(R.id.brand)
            val clockBox = findViewById<View>(R.id.clock).parent as View
            (clockBox.parent as ViewGroup).removeView(clockBox)
            side.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))   // جهـ د ناڤبەرا مێنیوێ و کاتژمێرێ دا
            side.addView(clockBox)
            findViewById<TextView>(R.id.clock).textSize = 28f
            findViewById<TextView>(R.id.date).textSize = 14f
            // ناڤەڕۆک: هەمی پانی + هەمی بلندیا مای ل بن مێنیوێ
            findViewById<View>(R.id.content).layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            (brand.parent as View).visibility = View.GONE
            (findViewById<View>(R.id.content)).setPadding((20 * d).toInt(), (4 * d).toInt(), (20 * d).toInt(), 0)
        } else {
            side.visibility = View.GONE
            bottom.visibility = View.VISIBLE
            (findViewById<View>(R.id.adContainer).parent as View).setPadding(
                (12 * d).toInt(), (10 * d).toInt(), (12 * d).toInt(), (62 * d).toInt())
            for (m in menuItems) {
                val v = layoutInflater.inflate(R.layout.item_menu, bottom, false) as LinearLayout
                v.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                v.orientation = LinearLayout.VERTICAL
                v.gravity = android.view.Gravity.CENTER
                v.setPadding(0, 0, 0, 0)
                v.findViewById<TextView>(R.id.micon).text = m.icon
                v.findViewById<TextView>(R.id.mlabel).apply {
                    text = menuLabel(m); maxLines = 1
                    visibility = View.VISIBLE; textSize = 9f
                    (layoutParams as LinearLayout.LayoutParams).marginStart = 0
                }
                v.tag = m.tab
                v.setOnClickListener { showTab(m.tab) }
                bottom.addView(v)
            }
        }
    }

    /** ئەگەر دوگمەیێت مێنیوێ د پانیا TVیێ دا جهـ نەبن، بچووکتر دبن هەتا جهـ دبن */
    private fun fitMenu(side: LinearLayout, menu: LinearLayout) {
        val d = resources.displayMetrics.density
        val any = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        fun need(): Int = (0 until side.childCount).map { side.getChildAt(it) }.sumOf { v ->
            val lp = v.layoutParams as LinearLayout.LayoutParams
            val w = if (lp.weight > 0f) 0 else if (lp.width > 0) lp.width else { v.measure(any, any); v.measuredWidth }
            w + lp.leftMargin + lp.rightMargin
        }
        val room = side.width - side.paddingLeft - side.paddingRight - (8 * d).toInt()
        var pad = 15f; var size = 18f
        while (side.width > 0 && need() > room && size > 13f) {
            size -= 0.5f; pad = (pad - 1.5f).coerceAtLeast(7f)
            for (i in 0 until menu.childCount) {
                val v = menu.getChildAt(i)
                v.setPadding((pad * d).toInt(), 0, (pad * d).toInt(), 0)
                v.findViewById<TextView>(R.id.mlabel).textSize = size
            }
        }
        side.requestLayout()
    }

    private fun isChild(parent: View, v: View): Boolean {
        var p: View? = v
        while (p != null) { if (p === parent) return true; p = p.parent as? View }
        return false
    }

    private fun showTab(t: Tab) {
        tab = t
        val sel = if (t == Tab.GROUP) Tab.CATS else t
        listOf(R.id.menu, R.id.bottomBar).forEach { id ->
            val m = findViewById<LinearLayout>(id)
            for (i in 0 until m.childCount) m.getChildAt(i).isSelected = m.getChildAt(i).tag == sel
        }
        findViewById<View>(R.id.homeView).visibility = if (t == Tab.HOME) View.VISIBLE else View.GONE
        tiles.visibility = if (t == Tab.CATS) View.VISIBLE else View.GONE
        findViewById<View>(R.id.settingsView).visibility = if (t == Tab.SETTINGS) View.VISIBLE else View.GONE
        findViewById<View>(R.id.listView).visibility = if (t in listOf(Tab.GROUP, Tab.FILMS, Tab.QURAN, Tab.KIDS, Tab.SEARCH, Tab.FAV)) View.VISIBLE else View.GONE
        findViewById<View>(R.id.ghead).visibility = if (t == Tab.GROUP) View.VISIBLE else View.GONE
        search.visibility = if (t == Tab.SEARCH) View.VISIBLE else View.GONE
        val wanted = if (t == Tab.FILMS) filmAdapter else gridAdapter
        if (grid.adapter !== wanted) grid.adapter = wanted
        when (t) {
            Tab.HOME -> { buildRows(); rows.post { focusFirstInRows() } }
            Tab.CATS -> { tiles.adapter?.notifyDataSetChanged(); tiles.post { tiles.getChildAt(0)?.requestFocus() } }
            Tab.SETTINGS -> buildSettings()
            Tab.SEARCH -> { applyList(); search.requestFocus() }
            else -> { applyList(); grid.post { grid.getChildAt(0)?.requestFocus() } }
        }
    }

    private fun focusFirstInRows() {
        rows.scrollToPosition(0)
        val first = rows.findViewHolderForAdapterPosition(1)?.itemView?.findViewById<RecyclerView>(R.id.rowList)
        first?.getChildAt(0)?.requestFocus()
    }

    // ================= شاشەیا سەرەکی =================
    /** کەنالێت کوردی ل دەستپێکێ (یێن Config.pinned ئێکەم)، پاشی یێت دی ب ڕێزا ژمارێ */
    private fun kurdishFirst(list: List<Channel>): List<Channel> {
        val pin = Config.pinned
        val ku = list.filter { Groups.isKurdish(it) }
        return pin.mapNotNull { id -> ku.firstOrNull { it.id == id } } + ku.filter { it.id !in pin } + list.filter { !Groups.isKurdish(it) }
    }

    private fun buildRows() {
        if (channels.isEmpty()) return
        val list = mutableListOf<Row>()
        val recent = UserPrefs.recent(this).mapNotNull { id -> channels.firstOrNull { it.id == id } }
        if (recent.isNotEmpty()) list += Row(Config.text(this, "row_recent", R.string.row_recent), recent, CardKind.RECENT)
        list += Row("${Groups.ku.icon} " + Config.text(this, "row_kurdish", R.string.row_kurdish), kurdishFirst(channels.filter { Groups.isKurdish(it) }), CardKind.ROUND)
        val filmRow = Row("🍿 " + Config.text(this, "tab_films", R.string.tab_films), films.films, CardKind.FILM)
        for (g in Groups.all.filter { it.id != "ku" }) {
            list += Row("${g.icon} ${g.name}", kurdishFirst(channels.filter(g.match)))
            if (g.id == "doc") list += filmRow
        }
        if (filmRow !in list) list += filmRow
        rowsAdapter.rows = list.filter { it.channels.isNotEmpty() }
        if (!focusedOnce) onChannelFocus(recent.firstOrNull() ?: channels.first())
    }

    // ---- کەش و هەوا (ل جهێ پێشانگەها ڤیدیۆیێ) ----
    private var focusedOnce = false
    private var wxJob: Job? = null

    private fun onChannelFocus(c: Channel) {
        focusedOnce = true
        lifecycleScope.launch { Tint.apply(findViewById(R.id.tint), Tint.of(this@MainActivity, c)) }
    }

    private fun setupWeather() {
        val box = hero.findViewById<View>(R.id.preview)
        val d = resources.displayMetrics.density
        if (!tv) {
            // موبایل: شریتەکێ بچووک ل سەر جهێ ڕیکلامێ
            (hero as LinearLayout).orientation = LinearLayout.VERTICAL
            box.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (10 * d).toInt()
            }
            box.minimumHeight = 0
            ((hero as LinearLayout).getChildAt(1).layoutParams as LinearLayout.LayoutParams).apply { width = ViewGroup.LayoutParams.MATCH_PARENT; weight = 0f }
            listOf(R.id.wxMeta, R.id.wxDays).forEach { hero.findViewById<View>(it).visibility = View.GONE }
            hero.findViewById<TextView>(R.id.wxIcon).textSize = 32f
            hero.findViewById<TextView>(R.id.wxTemp).textSize = 30f
            hero.findViewById<TextView>(R.id.wxChg).setText(R.string.wx_change_phone)
            hero.findViewById<View>(R.id.wxBox).setPadding((12 * d).toInt(), (8 * d).toInt(), (12 * d).toInt(), (8 * d).toInt())
        }
        findViewById<View>(R.id.topWelcome).visibility = View.GONE
        if (tv) {
            // TV («ناڤبەر»): کەش و هەوا 38% ، ڕیکلام + بخێرهاتن 62% ، ڕۆژ ل بن پلەیێ
            val h = hero as LinearLayout
            box.minimumHeight = 0
            (box.layoutParams as LinearLayout.LayoutParams).apply { width = 0; weight = 0.38f }
            (h.getChildAt(1).layoutParams as LinearLayout.LayoutParams).apply { width = 0; weight = 0.62f }
            val body = hero.findViewById<LinearLayout>(R.id.wxBody)
            body.orientation = LinearLayout.VERTICAL
            (body.getChildAt(0).layoutParams as LinearLayout.LayoutParams).apply { width = ViewGroup.LayoutParams.MATCH_PARENT; height = ViewGroup.LayoutParams.WRAP_CONTENT; weight = 0f }
            (hero.findViewById<View>(R.id.wxDays).layoutParams as LinearLayout.LayoutParams).apply {
                width = ViewGroup.LayoutParams.MATCH_PARENT; height = 0; weight = 1f; marginStart = 0; topMargin = (8 * d).toInt()
            }
            hero.findViewById<TextView>(R.id.wxIcon).textSize = 44f
            hero.findViewById<TextView>(R.id.wxTemp).textSize = 42f
            // جهێ ڕیکلامێ: 712 × 200
            hero.findViewById<View>(R.id.promoBox).layoutParams.height = (200 * d).toInt()
            hero.findViewById<ImageView>(R.id.promo).apply {
                layoutParams.height = (200 * d).toInt()
                adjustViewBounds = false
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
        }
        box.setOnClickListener { pickCity() }
        loadWeather()
    }

    private fun pickCity() {
        val names = Weather.cities.map { it.name }.toTypedArray()
        android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(R.string.wx_pick)
            .setSingleChoiceItems(names, Weather.cityIndex(this)) { dlg, i ->
                Weather.saveCity(this, i); dlg.dismiss(); loadWeather()
            }
            .show()
    }

    private fun loadWeather() {
        val city = Weather.cities[Weather.cityIndex(this)]
        hero.findViewById<TextView>(R.id.wxCity).text = "📍 ${city.name}"
        val cond = hero.findViewById<TextView>(R.id.wxCond)
        if (hero.findViewById<TextView>(R.id.wxTemp).text.isNullOrEmpty()) cond.setText(R.string.wx_loading)
        wxJob?.cancel()
        wxJob = lifecycleScope.launch {
            while (true) {
                val w = Weather.load(city)
                if (w == null) { cond.setText(R.string.wx_error) } else showWeather(w)
                delay(if (w == null) 60_000 else 15 * 60_000)
            }
        }
    }

    private fun showWeather(w: Weather.Now) {
        val (ic, tx) = Weather.icon(w.code)
        hero.findViewById<TextView>(R.id.wxIcon).text = ic
        hero.findViewById<TextView>(R.id.wxTemp).text = "${w.temp}°"
        hero.findViewById<TextView>(R.id.wxCond).text = "$tx  ·  ${w.max}° / ${w.min}°"
        hero.findViewById<TextView>(R.id.wxMeta).text = "💧 شێدار ${w.humidity}%     🌬 با ${w.wind} km/h"
        val days = hero.findViewById<LinearLayout>(R.id.wxDays)
        days.removeAllViews()
        val d = resources.displayMetrics.density
        for (day in w.days.take(4)) {
            days.addView(TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                    marginStart = (3 * d).toInt(); marginEnd = (3 * d).toInt()
                }
                background = getDrawable(R.drawable.wx_day)
                gravity = android.view.Gravity.CENTER
                setPadding(0, (4 * d).toInt(), 0, (4 * d).toInt())
                setTextColor(0xFFDFE6FF.toInt())
                textSize = 11f
                text = "${Weather.weekday(day.weekday)}\n${Weather.icon(day.code).first}\n${day.max}°  ${day.min}°"
            })
        }
    }

    // ================= پۆلێن =================
    private fun openGroup(g: Group) {
        group = g; sub = "all"; editMode = false; picked = null
        showTab(Tab.GROUP)
    }

    /** پشکا فیلمان: چیپێت جۆران + کارتێت فیلمان */
    private fun applyFilms(focusChip: Boolean = false) {
        filmAdapter.items = films.films.filter { filmSub == "all" || it.category == filmSub }
        filmAdapter.notifyDataSetChanged()
        grid.scrollToPosition(0)
        findViewById<TextView>(R.id.empty).apply {
            setText(R.string.films_empty)
            visibility = if (filmAdapter.items.isEmpty()) View.VISIBLE else View.GONE
        }
        findViewById<View>(R.id.ehint).visibility = View.GONE
        findViewById<View>(R.id.subsScroll).visibility = View.VISIBLE
        val box = findViewById<LinearLayout>(R.id.subs)
        box.removeAllViews()
        for (c in listOf(Category("all", getString(R.string.all))) + films.categories) {
            val n = if (c.id == "all") films.films.size else films.films.count { it.category == c.id }
            if (n == 0) continue
            val b = layoutInflater.inflate(R.layout.item_category, box, false) as TextView
            b.text = "${c.name}  $n"
            b.isSelected = c.id == filmSub
            b.setOnClickListener { filmSub = c.id; applyFilms(true) }
            box.addView(b)
            if (focusChip && b.isSelected) b.post { b.requestFocus() }
        }
    }

    private fun openFilm(c: Channel) {
        startActivity(Intent(this, FilmActivity::class.java).apply {
            putExtra(FilmActivity.EXTRA_ID, c.id)
            putExtra(FilmActivity.EXTRA_NAME, c.name)
            putExtra(FilmActivity.EXTRA_URL, c.url)
            putExtra(FilmActivity.EXTRA_INFO, c.info)
            putExtra(FilmActivity.EXTRA_EXTRA, c.extra)
        })
    }

    private fun applyList() {
        if (tab == Tab.FILMS) { applyFilms(); return }
        val q = search.text.toString().trim().lowercase()
        shown = when (tab) {
            // ل دەمێ ڕێزکرنێ: ب ڕێزا ژمارێ، دا گوهاستن ڕوون بیت
            Tab.GROUP -> channels.filter { group.match(it) && (sub == "all" || it.category == sub) }.let { if (editMode) it else kurdishFirst(it) }
            Tab.QURAN -> kurdishFirst(channels.filter { Groups.isQuran(it) })
            Tab.KIDS -> kurdishFirst(channels.filter { Groups.isKids(it) })
            Tab.FAV -> channels.filter { favs.contains(it.id) }
            Tab.SEARCH -> if (q.isEmpty()) emptyList() else channels.filter { it.name.lowercase().contains(q) || numbers[it.id].toString() == q }
            else -> channels
        }
        gridAdapter.items = shown
        gridAdapter.notifyDataSetChanged()
        findViewById<TextView>(R.id.empty).apply {
            text = getString(if (tab == Tab.FAV) R.string.empty_fav else if (tab == Tab.SEARCH && q.isEmpty()) R.string.search_start else R.string.empty)
            visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
        }
        if (tab == Tab.GROUP) {
            val all = channels.filter(group.match)
            findViewById<TextView>(R.id.gtitle).text = "${group.icon} ${group.name}   ·   ${all.size} ${getString(R.string.channels_word)}"
            findViewById<TextView>(R.id.edit).apply { setText(if (editMode) R.string.edit_done else R.string.edit_order); isSelected = editMode }
            findViewById<View>(R.id.reset).visibility = if (editMode) View.VISIBLE else View.GONE
            findViewById<View>(R.id.ehint).visibility = if (editMode) View.VISIBLE else View.GONE
            val subsBox = findViewById<LinearLayout>(R.id.subs)
            subsBox.removeAllViews()
            findViewById<View>(R.id.subsScroll).visibility = if (group.subs.isEmpty()) View.GONE else View.VISIBLE
            for ((id, name) in listOf("all" to getString(R.string.all)) + group.subs) {
                val n = if (id == "all") all.size else all.count { it.category == id }
                if (n == 0) continue
                val b = layoutInflater.inflate(R.layout.item_category, subsBox, false) as TextView
                b.text = "$name  $n"
                b.isSelected = id == sub
                b.setOnClickListener { sub = id; applyList() }
                subsBox.addView(b)
            }
        } else {
            findViewById<View>(R.id.ehint).visibility = View.GONE
            findViewById<View>(R.id.subsScroll).visibility = View.GONE
        }
    }

    private fun onCardClick(c: Channel, list: List<Channel> = emptyList()) {
        if (FilmRepo.isFilm(c)) { openFilm(c); return }
        if (editMode && tab == Tab.GROUP) { togglePick(c); return }
        openPlayer(c, list)
    }

    private fun toggleFav(c: Channel) {
        if (!favs.add(c.id)) favs.remove(c.id)
        ChannelRepo.saveFavorites(this, favs)
        flash(getString(if (favs.contains(c.id)) R.string.fav_added else R.string.fav_removed))
        if (tab == Tab.FAV) applyList()
    }

    // ================= ڕێزکرنا کەنالان =================
    private fun toggleEdit() {
        editMode = !editMode; picked = null
        applyList()
        findViewById<View>(R.id.edit).requestFocus()
    }

    private fun leaveEdit() { editMode = false; picked = null }

    private fun togglePick(c: Channel) {
        if (picked == null) {
            picked = c.id
            gridAdapter.notifyDataSetChanged()
            focusInGrid(c.id)
            flash(getString(R.string.edit_picked))
        } else {
            val id = picked!!
            picked = null
            UserPrefs.saveOrder(this, channels.map { it.id })
            gridAdapter.notifyDataSetChanged()
            focusInGrid(id)
            flash(getString(R.string.edit_saved))
        }
    }

    /** کەنالێ هەلبژارتی دبەتە جهێ ژمارا [globalIndex] */
    private fun moveTo(globalIndex: Int) {
        val id = picked ?: return
        val list = channels.toMutableList()
        val from = list.indexOfFirst { it.id == id }
        if (from < 0) return
        val c = list.removeAt(from)
        list.add(globalIndex.coerceIn(0, list.size), c)
        channels = list
        numbers = channels.mapIndexed { i, ch -> ch.id to i + 1 }.toMap()
        applyList()
        focusInGrid(id)
    }

    private fun moveDir(keyCode: Int) {
        val id = picked ?: return
        val i = shown.indexOfFirst { it.id == id }
        if (i < 0) return
        val cols = (grid.layoutManager as GridLayoutManager).spanCount
        val j = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> i + 1    // RTL: چەپ = پاشتر
            KeyEvent.KEYCODE_DPAD_RIGHT -> i - 1
            KeyEvent.KEYCODE_DPAD_DOWN -> i + cols
            KeyEvent.KEYCODE_DPAD_UP -> i - cols
            else -> return
        }
        if (j !in shown.indices) return
        moveTo(channels.indexOfFirst { it.id == shown[j].id })
    }

    private fun focusInGrid(id: String) {
        val pos = shown.indexOfFirst { it.id == id }
        if (pos < 0) return
        grid.scrollToPosition(pos)
        grid.post { grid.layoutManager?.findViewByPosition(pos)?.requestFocus() }
    }

    // ================= ڕێکخستن =================
    private fun buildSettings() {
        val box = findViewById<LinearLayout>(R.id.settingsList)
        box.removeAllViews()
        fun section(title: Int, desc: Int, options: List<Pair<String, String>>, key: String, def: String, onPick: (String) -> Unit = {}) {
            val v = layoutInflater.inflate(R.layout.item_setting, box, false)
            v.findViewById<TextView>(R.id.setTitle).setText(title)
            v.findViewById<TextView>(R.id.setDesc).setText(desc)
            val opts = v.findViewById<LinearLayout>(R.id.setOptions)
            val cur = prefs.getString(key, def)
            for ((value, label) in options) {
                val b = layoutInflater.inflate(R.layout.item_category, opts, false) as TextView
                b.text = label
                b.isSelected = value == cur
                b.setOnClickListener {
                    prefs.edit().putString(key, value).apply()
                    onPick(value)
                    for (i in 0 until opts.childCount) opts.getChildAt(i).isSelected = false
                    b.isSelected = true
                }
                opts.addView(b)
            }
            box.addView(v)
        }
        section(R.string.set_start, R.string.set_start_desc,
            listOf("home" to getString(R.string.set_start_home), "last" to getString(R.string.set_start_last)), "startMode", "home") {
            prefs.edit().putBoolean("startLast", it == "last").apply()
        }
        section(R.string.set_quality, R.string.set_quality_desc,
            listOf("auto" to getString(R.string.auto), "480" to "480p", "720" to "720p", "1080" to "1080p"), "quality", "auto")
        section(R.string.set_order, R.string.set_order_desc,
            listOf("x" to getString(R.string.reset_order)), "_order", "") {
            UserPrefs.resetOrder(this); applyOrder(); flash(getString(R.string.order_reset))
        }
        section(R.string.set_about, R.string.set_about_desc,
            listOf("v" to "Bilind TV v${BuildConfig.VERSION_NAME} · ${channels.size} ${getString(R.string.channels_word)}"), "_about", "v")
        box.post { box.getChildAt(0)?.findViewById<LinearLayout>(R.id.setOptions)?.getChildAt(0)?.requestFocus() }
    }

    // ================= دەمژمێر =================
    private val months by lazy { resources.getStringArray(R.array.months) }
    private fun startClock() {
        val clock = findViewById<TextView>(R.id.clock)
        val date = findViewById<TextView>(R.id.date)
        val fmt = SimpleDateFormat("HH:mm", Locale.US)
        val tick = object : Runnable {
            override fun run() {
                clock.text = fmt.format(Date())
                val c = Calendar.getInstance()
                date.text = "${c.get(Calendar.DAY_OF_MONTH)} ${months[c.get(Calendar.MONTH)]}"
                ui.postDelayed(this, 20_000)
            }
        }
        tick.run()
    }

    private val hideToast = Runnable { toast.visibility = View.GONE }
    private fun flash(t: String) {
        toast.text = t
        toast.visibility = View.VISIBLE
        ui.removeCallbacks(hideToast)
        ui.postDelayed(hideToast, 1800)
    }

    // ================= ڕیمۆت =================
    private var numBuf = ""
    private val numGo = Runnable {
        val n = numBuf.toIntOrNull(); numBuf = ""
        numEntry.visibility = View.GONE
        if (n != null) {
            if (editMode && picked != null) { moveTo(n - 1); flash(getString(R.string.edit_moved, n)) }
            else if (n in 1..channels.size) openPlayer(channels[n - 1])
        }
    }

    private fun focusMenu(): Boolean {
        if (!tv) return false
        val menu = findViewById<LinearLayout>(R.id.menu)
        val sel = (0 until menu.childCount).map { menu.getChildAt(it) }.firstOrNull { it.isSelected } ?: menu.getChildAt(0)
        return sel?.requestFocus() == true
    }

    private fun inSide(v: View?) = v != null && isChild(findViewById(R.id.side), v)

    /** ▲▼ د ناڤبەرا ڕێزان دا: هەردەم بچە کەنالێ ئێکێ یێ ڕێزێ */
    private fun moveRow(dir: Int): Boolean {
        if (tab != Tab.HOME) return false
        val cur = currentFocus ?: return false
        if (!isChild(rows, cur)) return false
        var v: View = cur
        while (v.parent !== rows) v = (v.parent as? View) ?: return false
        val p = rows.getChildAdapterPosition(v)
        if (p == RecyclerView.NO_POSITION) return false
        val t = p + dir
        if (t < 1 || t >= rowsAdapter.itemCount) return false   // 0 = سەر (ڕیکلام و کەش و هەوا)
        // ڕێزا تو ژێ دەردکەڤی دزڤڕیتە دەستپێکێ
        val from = v.findViewById<RecyclerView>(R.id.rowList)
        if (from != null) from.post { resetRow(from) }
        val focusFirst = {
            val inner = rows.findViewHolderForAdapterPosition(t)?.itemView?.findViewById<RecyclerView>(R.id.rowList)
            if (inner != null) {
                (inner.layoutManager as? LinearLayoutManager)?.scrollToPositionWithOffset(0, 0) ?: inner.scrollToPosition(0)
                inner.post {
                    val first = inner.layoutManager?.findViewByPosition(0)
                    (first ?: inner.getChildAt(0))?.requestFocus()
                }
            }
        }
        if (rows.findViewHolderForAdapterPosition(t) == null) {
            rows.scrollToPosition(t)
            rows.post { focusFirst() }
        } else focusFirst()
        return true
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && !editMode &&
            (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN || event.keyCode == KeyEvent.KEYCODE_DPAD_UP)) {
            if (moveRow(if (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) 1 else -1)) return true
        }
        // تیرا ڕاستێ: ئەگەر ل لایێ ڕاستێ چ نەمابیت، ڕاستەوخۆ بچە مێنیوێ
        if (false && tv && event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT &&
            !(editMode && picked != null)) {
            val cur = currentFocus
            if (cur != null && !inSide(cur)) {
                val content = findViewById<ViewGroup>(R.id.content)
                val next = android.view.FocusFinder.getInstance().findNextFocus(content, cur, View.FOCUS_RIGHT)
                if (next == null || next === cur) { if (focusMenu()) return true }
            }
        }
        if (event.action == KeyEvent.ACTION_DOWN && editMode && tab == Tab.GROUP && picked != null) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                    moveDir(event.keyCode); return true
                }
                KeyEvent.KEYCODE_BACK -> {
                    val id = picked!!
                    picked = null; applyOrder(); applyList(); focusInGrid(id); return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val digit = when (keyCode) {
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> keyCode - KeyEvent.KEYCODE_0
            in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> keyCode - KeyEvent.KEYCODE_NUMPAD_0
            else -> -1
        }
        if (digit >= 0 && currentFocus !is EditText) {
            if (numBuf.length < 4) numBuf += digit
            numEntry.text = numBuf
            numEntry.visibility = View.VISIBLE
            ui.removeCallbacks(numGo)
            ui.postDelayed(numGo, 1500)
            return true
        }
        when (keyCode) {
            KeyEvent.KEYCODE_PROG_RED -> { showTab(Tab.CATS); return true }
            KeyEvent.KEYCODE_PROG_GREEN -> { showTab(Tab.FAV); return true }
            KeyEvent.KEYCODE_PROG_YELLOW -> { showTab(Tab.SEARCH); return true }
            KeyEvent.KEYCODE_PROG_BLUE -> { showTab(Tab.SETTINGS); return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    @Deprecated("Back")
    override fun onBackPressed() {
        if (tab == Tab.GROUP) { leaveEdit(); showTab(Tab.CATS); return }
        if (tab != Tab.HOME) { showTab(Tab.HOME); return }
        // Back یا ئێکێ: مێنیو ڤەدبیت. Back یا دووێ (ل سەر مێنیوێ): دەرکەفتن
        if (tv && !inSide(currentFocus)) { focusMenu(); flash(getString(R.string.back_again)); return }
        @Suppress("DEPRECATION") super.onBackPressed()
    }

    // ================= جهێ ڕیکلامێ =================
    private var promoIndex = 0
    private val nextPromo = object : Runnable {
        override fun run() {
            if (promos.isEmpty()) return
            promoIndex = (promoIndex + 1) % promos.size
            showPromo()
            ui.postDelayed(this, promoTime())
        }
    }

    private fun startPromos() {
        val box = hero.findViewById<View>(R.id.promoBox)
        if (promos.isEmpty()) { box.visibility = View.GONE; return }
        box.visibility = View.VISIBLE
        val dots = hero.findViewById<LinearLayout>(R.id.dots)
        dots.removeAllViews()
        val d = resources.displayMetrics.density
        repeat(promos.size) {
            dots.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams((8 * d).toInt(), (8 * d).toInt()).apply { marginStart = (4 * d).toInt(); marginEnd = (4 * d).toInt() }
                background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(0x88FFFFFF.toInt()) }
            })
        }
        promoIndex = 0
        showPromo()
        ui.removeCallbacks(nextPromo)
        if (promos.size > 1) ui.postDelayed(nextPromo, promoTime())
    }

    private fun promoTime(): Long = ((promos.getOrNull(promoIndex)?.seconds?.takeIf { it > 0 } ?: Config.promoSeconds).coerceAtLeast(3)) * 1000L

    private fun showPromo() {
        val p = promos.getOrNull(promoIndex) ?: return
        hero.findViewById<ImageView>(R.id.promo).load(Media.url(this, p.image)) {
            crossfade(600)
            transformations(coil.transform.RoundedCornersTransformation(16 * resources.displayMetrics.density))
        }
        val dots = hero.findViewById<LinearLayout>(R.id.dots)
        for (i in 0 until dots.childCount) {
            (dots.getChildAt(i).background as? android.graphics.drawable.GradientDrawable)
                ?.setColor(if (i == promoIndex) 0xFFFFB020.toInt() else 0x88FFFFFF.toInt())
        }
    }

    override fun onDestroy() {
        ui.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    // ================= پلەیەر =================
    /** [list]: ئەو لیستا ▲▼ د پلەیەری دا تێدا دگەڕن (ڤالا = هەمی کەنال ب ڕێزا ژمارێ) */
    private fun openPlayer(c: Channel, list: List<Channel> = emptyList()) {
        val index = channels.indexOfFirst { it.id == c.id }
        if (index < 0) return
        val pos = channels.mapIndexed { i, ch -> ch.id to i }.toMap()
        val order = list.mapNotNull { pos[it.id] }.sortedBy { it }.toIntArray()
        Ads.beforeChannel(this) {
            startActivity(Intent(this, PlayerActivity::class.java).apply {
                putExtra(PlayerActivity.EXTRA_IDS, channels.map { it.id }.toTypedArray())
                putExtra(PlayerActivity.EXTRA_NAMES, channels.map { it.name }.toTypedArray())
                putExtra(PlayerActivity.EXTRA_URLS, channels.map { it.url }.toTypedArray())
                putExtra(PlayerActivity.EXTRA_LOGOS, channels.map { it.logo }.toTypedArray())
                putExtra(PlayerActivity.EXTRA_GROUPS, channels.map {
                    val g = Groups.of(it)
                    (if (Groups.isKurdish(it) && g.id != "ku") "☀ کوردی  ·  " else "") + "${g.icon} ${g.name}"
                }.toTypedArray())
                putExtra(PlayerActivity.EXTRA_REFERERS, channels.map { it.referer }.toTypedArray())
                putExtra(PlayerActivity.EXTRA_AGENTS, channels.map { it.userAgent }.toTypedArray())
                putExtra(PlayerActivity.EXTRA_INDEX, index)
                if (order.size > 1 && index in order) putExtra(PlayerActivity.EXTRA_ORDER, order)
            })
        }
    }
}

package com.bilind.tv

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    // ---- بەش (Tabs) ----
    private enum class Tab { HOME, CHANNELS, QURAN, KIDS, SEARCH, FAV, SETTINGS }
    private var tab = Tab.HOME

    private lateinit var rows: RecyclerView
    private lateinit var rowsAdapter: RowsAdapter
    private lateinit var grid: RecyclerView
    private lateinit var gridAdapter: ChannelAdapter
    private lateinit var cats: LinearLayout
    private lateinit var search: EditText
    private lateinit var progress: ProgressBar
    private lateinit var numEntry: TextView

    private var data = ChannelData(emptyList(), emptyList())
    private var favs = mutableSetOf<String>()
    private var currentCat = "all"
    private var shown: List<Channel> = emptyList()
    private var numbers = mapOf<String, Int>()
    private var featured: Channel? = null
    private val tv by lazy { Ads.isTv(this) }
    private val prefs by lazy { getSharedPreferences("bilind", Context.MODE_PRIVATE) }
    private val ui = Handler(Looper.getMainLooper())

    private val quranRx = Regex("quran|qur'an|قرآن|قران|قورئان|sunnah|iqraa|makkah|eman|farmoda|amozhgary|ئیمان|فەرموودە|ئامۆژگاری", RegexOption.IGNORE_CASE)
    private val kidsRx = Regex("baraem|majid|minika|cocuk|çocuk|zarok|afarin|atfal|junior|kids|spacetoon|mawaheb|koogi|زارۆک|ئافەرین", RegexOption.IGNORE_CASE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        rows = findViewById(R.id.rows)
        grid = findViewById(R.id.grid)
        cats = findViewById(R.id.cats)
        search = findViewById(R.id.search)
        progress = findViewById(R.id.progress)
        numEntry = findViewById(R.id.numEntry)
        favs = ChannelRepo.favorites(this)

        // ڕیزێت سەرەکی
        rowsAdapter = RowsAdapter(numberOf = { numbers[it.id] ?: 0 }, onFocus = { showFeatured(it) }, onPlay = { list, i -> openPlayer(list, i) })
        rows.layoutManager = LinearLayoutManager(this)
        rows.adapter = rowsAdapter
        rows.itemAnimator = null

        // لیستا کەنالان
        gridAdapter = ChannelAdapter(
            onPlay = { i -> openPlayer(shown, i) },
            onFav = { ch -> toggleFav(ch) },
            isFav = { favs.contains(it.id) },
            numberOf = { numbers[it.id] ?: 0 }
        )
        val widthDp = resources.displayMetrics.widthPixels / resources.displayMetrics.density
        grid.layoutManager = GridLayoutManager(this, (widthDp / 175).toInt().coerceAtLeast(2))
        grid.adapter = gridAdapter

        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = applyFilter()
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        findViewById<View>(R.id.featured).apply {
            visibility = if (tv) View.VISIBLE else View.GONE
            setOnClickListener { featured?.let { f -> openPlayer(data.channels, data.channels.indexOf(f)) } }
        }

        buildTabs()
        startClock()

        lifecycleScope.launch {
            progress.visibility = View.VISIBLE
            data = ChannelRepo.load(this@MainActivity)
            progress.visibility = View.GONE
            numbers = data.channels.mapIndexed { i, c -> c.id to i + 1 }.toMap()
            buildRows()
            buildCategories()
            startPromos()
            showTab(Tab.HOME)
            // دەستپێکرن ب دوماهیک کەنالی (ئەگەر د ڕێکخستنێ دا هاتبیتە هەلبژارتن)
            if (savedInstanceState == null && prefs.getBoolean("startLast", false)) {
                val last = prefs.getString("lastId", null)
                val i = data.channels.indexOfFirst { it.id == last }
                if (i >= 0) openPlayer(data.channels, i)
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
                    isFocusable = true
                    isClickable = true
                    setOnClickListener { v ->
                        lifecycleScope.launch { Updater.downloadAndInstall(this@MainActivity, v as TextView) }
                    }
                }
            }
        }
    }

    // ================= Tabs =================
    private fun buildTabs() {
        val tabs = findViewById<LinearLayout>(R.id.tabs)
        val items = listOf(
            Tab.HOME to R.string.tab_home, Tab.CHANNELS to R.string.tab_channels, Tab.QURAN to R.string.tab_quran,
            Tab.KIDS to R.string.tab_kids, Tab.SEARCH to R.string.tab_search, Tab.FAV to R.string.tab_fav, Tab.SETTINGS to R.string.tab_settings
        )
        tabs.removeAllViews()
        for ((t, label) in items) {
            val b = layoutInflater.inflate(R.layout.item_category, tabs, false) as TextView
            b.setText(label)
            b.tag = t
            b.setOnClickListener { showTab(t) }
            tabs.addView(b)
        }
    }

    private fun showTab(t: Tab) {
        tab = t
        val tabs = findViewById<LinearLayout>(R.id.tabs)
        for (i in 0 until tabs.childCount) tabs.getChildAt(i).isSelected = tabs.getChildAt(i).tag == t
        findViewById<View>(R.id.homeView).visibility = if (t == Tab.HOME) View.VISIBLE else View.GONE
        findViewById<View>(R.id.settingsView).visibility = if (t == Tab.SETTINGS) View.VISIBLE else View.GONE
        findViewById<View>(R.id.listView).visibility = if (t != Tab.HOME && t != Tab.SETTINGS) View.VISIBLE else View.GONE
        findViewById<View>(R.id.catsScroll).visibility = if (t == Tab.CHANNELS) View.VISIBLE else View.GONE
        search.visibility = if (t == Tab.SEARCH) View.VISIBLE else View.GONE
        when (t) {
            Tab.HOME -> rows.post { rows.findViewHolderForAdapterPosition(0)?.itemView?.findViewById<RecyclerView>(R.id.rowList)?.getChildAt(0)?.requestFocus() }
            Tab.SETTINGS -> buildSettings()
            Tab.SEARCH -> { applyFilter(); search.requestFocus() }
            else -> { applyFilter(); grid.post { grid.getChildAt(0)?.requestFocus() } }
        }
    }

    // ================= ڕیزێت سەرەکی =================
    private fun buildRows() {
        val ch = data.channels
        val catName = data.categories.associate { it.id to it.name }
        val list = mutableListOf<Row>()
        list += Row(getString(R.string.kurdish), ch.filter { !it.id.startsWith("w-") })
        list += Row(catName["badinan"] ?: "", ch.filter { it.category == "badinan" })
        for (id in listOf("sport", "world", "ar_iq", "ar_gulf", "ar_eg", "ar_lb", "tr", "fa")) {
            list += Row(catName[id] ?: id, ch.filter { it.category == id })
        }
        list += Row(getString(R.string.tab_quran), ch.filter { isQuran(it) })
        list += Row(getString(R.string.tab_kids), ch.filter { isKids(it) })
        rowsAdapter.rows = list.filter { it.channels.isNotEmpty() && it.title.isNotBlank() }
        rowsAdapter.rows.firstOrNull()?.channels?.firstOrNull()?.let { showFeatured(it) }
    }

    private fun isQuran(c: Channel) = c.category == "religion" || quranRx.containsMatchIn(c.name)
    private fun isKids(c: Channel) = c.category == "kids" || kidsRx.containsMatchIn(c.name)

    private fun showFeatured(c: Channel) {
        if (!tv || featured == c) return
        featured = c
        val box = findViewById<View>(R.id.featured)
        bindLogo(box.findViewById<View>(R.id.featLogo).parent as View, box.findViewById(R.id.featLogo), box.findViewById(R.id.featLetter), c)
        box.findViewById<TextView>(R.id.featName).text = c.name
        val cat = data.categories.firstOrNull { it.id == c.category }?.name ?: ""
        box.findViewById<TextView>(R.id.featMeta).text = "${numbers[c.id] ?: ""}  ·  $cat"
    }

    // ================= لیست =================
    private fun buildCategories() {
        cats.removeAllViews()
        val all = listOf(Category("all", getString(R.string.all)), Category("ku", getString(R.string.kurdish))) + data.categories
        for (c in all) {
            val count = data.channels.count { matchCat(it, c.id) }
            if (count == 0) continue
            val b = layoutInflater.inflate(R.layout.item_category, cats, false) as TextView
            b.text = "${c.name}  $count"
            b.isSelected = c.id == currentCat
            b.setOnClickListener {
                currentCat = c.id
                for (i in 0 until cats.childCount) cats.getChildAt(i).isSelected = false
                b.isSelected = true
                applyFilter()
            }
            cats.addView(b)
        }
    }

    private fun matchCat(c: Channel, cat: String) = when (cat) {
        "all" -> true
        "ku" -> !c.id.startsWith("w-")
        else -> c.category == cat
    }

    private fun applyFilter() {
        val q = search.text.toString().trim().lowercase()
        shown = data.channels.filter {
            when (tab) {
                Tab.CHANNELS -> matchCat(it, currentCat)
                Tab.QURAN -> isQuran(it)
                Tab.KIDS -> isKids(it)
                Tab.FAV -> favs.contains(it.id)
                Tab.SEARCH -> q.isNotEmpty() && (it.name.lowercase().contains(q) || numbers[it.id].toString() == q)
                else -> true
            }
        }
        gridAdapter.items = shown
        findViewById<TextView>(R.id.empty).apply {
            text = getString(if (tab == Tab.FAV) R.string.empty_fav else if (tab == Tab.SEARCH && q.isEmpty()) R.string.search_start else R.string.empty)
            visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun toggleFav(ch: Channel) {
        if (!favs.add(ch.id)) favs.remove(ch.id)
        ChannelRepo.saveFavorites(this, favs)
        if (tab == Tab.FAV) applyFilter()
    }

    // ================= ڕێکخستن =================
    private fun buildSettings() {
        val box = findViewById<LinearLayout>(R.id.settingsList)
        box.removeAllViews()
        fun section(title: Int, desc: Int, options: List<Pair<String, String>>, key: String, def: String) {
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
                    if (key == "startMode") prefs.edit().putBoolean("startLast", value == "last").apply()
                    for (i in 0 until opts.childCount) opts.getChildAt(i).isSelected = false
                    b.isSelected = true
                }
                opts.addView(b)
            }
            box.addView(v)
        }
        section(R.string.set_start, R.string.set_start_desc,
            listOf("home" to getString(R.string.set_start_home), "last" to getString(R.string.set_start_last)), "startMode", "home")
        section(R.string.set_quality, R.string.set_quality_desc,
            listOf("auto" to getString(R.string.auto), "480" to "480p", "720" to "720p", "1080" to "1080p"), "quality", "auto")
        section(R.string.set_about, R.string.set_about_desc, listOf("v" to "Bilind TV v${BuildConfig.VERSION_NAME} · ${data.channels.size} ${getString(R.string.channels_word)}"), "_about", "v")
        box.post { box.getChildAt(0)?.findViewById<LinearLayout>(R.id.setOptions)?.getChildAt(0)?.requestFocus() }
    }

    // ================= دەمژمێر =================
    private fun startClock() {
        val clock = findViewById<TextView>(R.id.clock)
        val fmt = SimpleDateFormat("HH:mm", Locale.US)
        val tick = object : Runnable {
            override fun run() { clock.text = fmt.format(Date()); ui.postDelayed(this, 20_000) }
        }
        tick.run()
    }

    // ================= ژمارا کەنالی ب ڕیمۆتێ =================
    private var numBuf = ""
    private val numGo = Runnable {
        val n = numBuf.toIntOrNull()
        numBuf = ""
        numEntry.visibility = View.GONE
        if (n != null && n in 1..data.channels.size) openPlayer(data.channels, n - 1)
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
        // 🔴 پۆل · 🟢 دلخواز · 🟡 گەڕیان · 🔵 ڕێکخستن
        when (keyCode) {
            KeyEvent.KEYCODE_PROG_RED -> { showTab(Tab.CHANNELS); return true }
            KeyEvent.KEYCODE_PROG_GREEN -> { showTab(Tab.FAV); return true }
            KeyEvent.KEYCODE_PROG_YELLOW -> { showTab(Tab.SEARCH); return true }
            KeyEvent.KEYCODE_PROG_BLUE -> { showTab(Tab.SETTINGS); return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    @Deprecated("Back")
    override fun onBackPressed() {
        if (tab != Tab.HOME) { showTab(Tab.HOME); return }
        @Suppress("DEPRECATION") super.onBackPressed()
    }

    // ================= جهێ ڕیکلامێ =================
    private var promoIndex = 0
    private val nextPromo = object : Runnable {
        override fun run() {
            val list = data.promos
            if (list.isEmpty()) return
            promoIndex = (promoIndex + 1) % list.size
            showPromo()
            ui.postDelayed(this, 8000)
        }
    }

    private fun startPromos() {
        val box = findViewById<View>(R.id.promoBox)
        if (data.promos.isEmpty()) { box.visibility = View.GONE; return }
        box.visibility = View.VISIBLE
        val dots = findViewById<LinearLayout>(R.id.dots)
        dots.removeAllViews()
        val d = resources.displayMetrics.density
        repeat(data.promos.size) {
            dots.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams((8 * d).toInt(), (8 * d).toInt()).apply { marginStart = (4 * d).toInt(); marginEnd = (4 * d).toInt() }
                background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(0x88FFFFFF.toInt()) }
            })
        }
        promoIndex = 0
        showPromo()
        ui.removeCallbacks(nextPromo)
        if (data.promos.size > 1) ui.postDelayed(nextPromo, 8000)
    }

    private fun showPromo() {
        val p = data.promos.getOrNull(promoIndex) ?: return
        findViewById<ImageView>(R.id.promo).load(Media.url(this, p.image)) {
            crossfade(600)
            transformations(coil.transform.RoundedCornersTransformation(16 * resources.displayMetrics.density))
        }
        val dots = findViewById<LinearLayout>(R.id.dots)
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
    private fun openPlayer(list: List<Channel>, index: Int) {
        if (index !in list.indices) return
        Ads.beforeChannel(this) { startPlayer(list, index) }
    }

    private fun startPlayer(list: List<Channel>, index: Int) {
        prefs.edit().putString("lastId", list[index].id).apply()
        startActivity(Intent(this, PlayerActivity::class.java).apply {
            putExtra(PlayerActivity.EXTRA_IDS, list.map { it.id }.toTypedArray())
            putExtra(PlayerActivity.EXTRA_NAMES, list.map { "${numbers[it.id] ?: ""}  ${it.name}" }.toTypedArray())
            putExtra(PlayerActivity.EXTRA_URLS, list.map { it.url }.toTypedArray())
            putExtra(PlayerActivity.EXTRA_REFERERS, list.map { it.referer }.toTypedArray())
            putExtra(PlayerActivity.EXTRA_AGENTS, list.map { it.userAgent }.toTypedArray())
            putExtra(PlayerActivity.EXTRA_INDEX, index)
        })
    }
}

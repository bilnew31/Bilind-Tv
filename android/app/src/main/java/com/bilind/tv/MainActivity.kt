package com.bilind.tv

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import coil.load
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var grid: RecyclerView
    private lateinit var cats: LinearLayout
    private lateinit var search: EditText
    private lateinit var note: TextView
    private lateinit var progress: ProgressBar
    private lateinit var adapter: ChannelAdapter

    private var data = ChannelData(emptyList(), emptyList())
    private var favs = mutableSetOf<String>()
    private var currentCat = "all"
    private var shown: List<Channel> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        grid = findViewById(R.id.grid)
        cats = findViewById(R.id.cats)
        search = findViewById(R.id.search)
        note = findViewById(R.id.note)
        progress = findViewById(R.id.progress)

        favs = ChannelRepo.favorites(this)
        adapter = ChannelAdapter(
            onPlay = { i -> openPlayer(i) },
            onFav = { ch ->
                if (!favs.add(ch.id)) favs.remove(ch.id)
                ChannelRepo.saveFavorites(this, favs)
                if (currentCat == "fav") applyFilter()
            },
            isFav = { favs.contains(it.id) }
        )
        val widthDp = resources.displayMetrics.widthPixels / resources.displayMetrics.density
        grid.layoutManager = GridLayoutManager(this, (widthDp / 170).toInt().coerceAtLeast(2))
        grid.adapter = adapter

        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = applyFilter()
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })

        lifecycleScope.launch {
            progress.visibility = View.VISIBLE
            data = ChannelRepo.load(this@MainActivity)
            progress.visibility = View.GONE
            buildCategories()
            applyFilter()
            startPromos()
            grid.post { grid.getChildAt(0)?.requestFocus() }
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
                }
            }
        }
    }

    // ---- جهێ ڕیکلامێ: هەر ٨ چرکەیان وێنەیەکێ دی ----
    private val promoHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var promoIndex = 0
    private val nextPromo = object : Runnable {
        override fun run() {
            val list = data.promos
            if (list.isEmpty()) return
            promoIndex = (promoIndex + 1) % list.size
            showPromo()
            promoHandler.postDelayed(this, 8000)
        }
    }

    private fun startPromos() {
        val box = findViewById<View>(R.id.promoBox)
        if (data.promos.isEmpty()) { box.visibility = View.GONE; return }
        box.visibility = View.VISIBLE
        // ل سەر تیڤی: نیڤا پانیێ، دا کەنال ژی دیار بن
        val w = resources.displayMetrics.widthPixels
        if (Ads.isTv(this)) {
            box.layoutParams = box.layoutParams.apply { width = (w * 0.62).toInt() }
        }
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
        promoHandler.removeCallbacks(nextPromo)
        if (data.promos.size > 1) promoHandler.postDelayed(nextPromo, 8000)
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
        promoHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun buildCategories() {
        cats.removeAllViews()
        val all = listOf(Category("all", getString(R.string.all)), Category("fav", getString(R.string.favorites)), Category("ku", getString(R.string.kurdish))) + data.categories
        for (c in all) {
            val b = layoutInflater.inflate(R.layout.item_category, cats, false) as TextView
            b.text = c.name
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

    private fun applyFilter() {
        val q = search.text.toString().trim().lowercase()
        shown = data.channels.filter {
            (currentCat == "all" || when (currentCat) {
                "fav" -> favs.contains(it.id)
                "ku" -> !it.id.startsWith("w-")
                else -> it.category == currentCat
            }) &&
                (q.isEmpty() || it.name.lowercase().contains(q))
        }
        adapter.items = shown
        note.visibility = if (data.channels.any { it.test }) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.empty).visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun openPlayer(index: Int) {
        if (index !in shown.indices) return
        Ads.beforeChannel(this) { startPlayer(index) }
    }

    private fun startPlayer(index: Int) {
        startActivity(Intent(this, PlayerActivity::class.java).apply {
            putExtra(PlayerActivity.EXTRA_NAMES, shown.map { it.name }.toTypedArray())
            putExtra(PlayerActivity.EXTRA_URLS, shown.map { it.url }.toTypedArray())
            putExtra(PlayerActivity.EXTRA_REFERERS, shown.map { it.referer }.toTypedArray())
            putExtra(PlayerActivity.EXTRA_AGENTS, shown.map { it.userAgent }.toTypedArray())
            putExtra(PlayerActivity.EXTRA_INDEX, index)
        })
    }
}

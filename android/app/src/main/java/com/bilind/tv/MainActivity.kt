package com.bilind.tv

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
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

    private fun buildCategories() {
        cats.removeAllViews()
        val all = listOf(Category("all", getString(R.string.all)), Category("fav", getString(R.string.favorites))) + data.categories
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
            (currentCat == "all" || (if (currentCat == "fav") favs.contains(it.id) else it.category == currentCat)) &&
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

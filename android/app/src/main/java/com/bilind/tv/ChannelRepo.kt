package com.bilind.tv

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Category(val id: String, val name: String)

data class Channel(
    val id: String,
    val name: String,
    val category: String,
    val logo: String,
    val url: String,
    val test: Boolean,
    val referer: String = "",
    val userAgent: String = "",
    val info: String = "",      // تنێ بۆ فیلمان: ساڵ و درێژی
    val extra: String = ""      // تنێ بۆ فیلمان: ناڤێ ئەسڵی و مۆلەت
)

data class Promo(val id: String, val image: String, val title: String)

data class ChannelData(
    val categories: List<Category>,
    val channels: List<Channel>,
    val promos: List<Promo> = emptyList()
)

/** وێنە و لۆگۆ: https ← وەک خۆ؛ ئەگەر د ناڤ ئەپی دا هەبیت ← ژ ئەپی؛ ئەگەر نە ← ژ سێرڤەری */
object Media {
    private val base = BuildConfig.CHANNELS_URL.substringBeforeLast('/') + "/"
    private val inAssets = mutableMapOf<String, Boolean>()
    fun url(ctx: Context, path: String): String {
        if (path.startsWith("https://")) return path
        val clean = path.trimStart('/')
        val has = inAssets.getOrPut(clean) { runCatching { ctx.assets.open(clean).close(); true }.getOrDefault(false) }
        return if (has) "file:///android_asset/$clean" else base + clean
    }
}

/**
 * لیستا کەنالان ژ channels.json (هەمان فایلێ ماڵپەڕی) وەردگریت.
 * ڕێز: ئینتەرنێت ← کاشا دوماهیێ ← فایلێ assets ناڤ ئەپی.
 */
object ChannelRepo {
    private const val PREFS = "bilind"
    private const val CACHE_KEY = "channels_json"

    suspend fun load(ctx: Context): ChannelData = withContext(Dispatchers.IO) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val fromNet = runCatching { download(BuildConfig.CHANNELS_URL) }.getOrNull()
        val parsedNet = fromNet?.let { runCatching { parse(it) }.getOrNull() }
        if (parsedNet != null && parsedNet.channels.isNotEmpty()) {
            prefs.edit().putString(CACHE_KEY, fromNet).apply()
            return@withContext parsedNet
        }
        prefs.getString(CACHE_KEY, null)?.let { cached ->
            runCatching { parse(cached) }.getOrNull()?.let { return@withContext it }
        }
        val bundled = ctx.assets.open("channels.json").bufferedReader().use { it.readText() }
        parse(bundled)
    }

    private fun download(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        c.setRequestProperty("Cache-Control", "no-cache")
        try {
            if (c.responseCode != 200) error("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun parse(json: String): ChannelData {
        val root = JSONObject(json)
        val cats = root.optJSONArray("categories")
        val chs = root.getJSONArray("channels")
        val categories = (0 until (cats?.length() ?: 0)).map {
            val o = cats!!.getJSONObject(it)
            Category(o.getString("id"), o.getString("name"))
        }
        val channels = (0 until chs.length()).map {
            val o = chs.getJSONObject(it)
            Channel(
                id = o.getString("id"),
                name = o.getString("name"),
                category = o.optString("category", ""),
                logo = o.optString("logo", ""),
                url = o.getString("url"),
                test = o.optBoolean("test", false),
                referer = o.optString("referer", ""),
                userAgent = o.optString("userAgent", "")
            )
        }.filter { it.url.startsWith("http") }
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        val pr = root.optJSONArray("promos")
        val promos = (0 until (pr?.length() ?: 0)).map {
            val o = pr!!.getJSONObject(it)
            Triple(Promo(o.optString("id"), o.optString("image"), o.optString("title")), o.optString("until", ""), 0)
        }.filter { (p, until, _) -> p.image.isNotBlank() && (until.isBlank() || until >= today) }.map { it.first }
        return ChannelData(categories, channels, promos)
    }

    // ---- کەنالێت دلخواز ----
    fun favorites(ctx: Context): MutableSet<String> =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet("favs", emptySet())!!.toMutableSet()

    fun saveFavorites(ctx: Context, favs: Set<String>) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet("favs", favs).apply()
    }
}

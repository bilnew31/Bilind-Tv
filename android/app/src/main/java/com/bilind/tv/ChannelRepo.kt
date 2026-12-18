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
    val userAgent: String = ""
)

data class ChannelData(val categories: List<Category>, val channels: List<Channel>)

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
        return ChannelData(categories, channels)
    }

    // ---- کەنالێت دلخواز ----
    fun favorites(ctx: Context): MutableSet<String> =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet("favs", emptySet())!!.toMutableSet()

    fun saveFavorites(ctx: Context, favs: Set<String>) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet("favs", favs).apply()
    }
}

package com.bilind.tv

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class FilmData(val categories: List<Category> = emptyList(), val films: List<Channel> = emptyList())

/**
 * پشکا فیلمان: ژ films.json (ل تەنشت channels.json).
 * تنێ فیلمێت مۆلەتا وان ئازاد (Public Domain / CC BY). هەر فیلمەک وەک [Channel] دهێتە نیشادان، ناسنامە ب "f-" دەست پێ دکەت.
 */
object FilmRepo {
    private const val KEY = "films_json"
    private val url = BuildConfig.CHANNELS_URL.substringBeforeLast('/') + "/films.json"

    fun isFilm(c: Channel) = c.id.startsWith("f-")

    suspend fun load(ctx: Context): FilmData = withContext(Dispatchers.IO) {
        val prefs = ctx.getSharedPreferences("bilind", Context.MODE_PRIVATE)
        runCatching {
            val s = download()
            parse(s).also { if (it.films.isEmpty()) error("empty"); prefs.edit().putString(KEY, s).apply() }
        }.getOrNull()
            ?: prefs.getString(KEY, null)?.let { runCatching { parse(it) }.getOrNull() }
            ?: runCatching { parse(ctx.assets.open("films.json").bufferedReader().use { it.readText() }) }.getOrDefault(FilmData())
    }

    private fun download(): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 6000
        c.readTimeout = 6000
        try {
            if (c.responseCode != 200) error("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun parse(json: String): FilmData {
        val root = JSONObject(json)
        val cats = root.getJSONArray("categories")
        val arr = root.getJSONArray("films")
        return FilmData(
            (0 until cats.length()).map { cats.getJSONObject(it).let { o -> Category(o.getString("id"), o.getString("name")) } },
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Channel(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    category = o.optString("category"),
                    logo = o.optString("poster"),
                    url = o.getString("url"),
                    test = false,
                    info = "${o.optInt("year")}  ·  ${o.optInt("minutes")} خولەک" + (if (o.optBoolean("silent")) "  ·  بێ دەنگ" else ""),
                    extra = "${o.optString("original")}  ·  ${o.optString("credit")}"
                )
            }.filter { it.url.startsWith("https://") }
        )
    }
}

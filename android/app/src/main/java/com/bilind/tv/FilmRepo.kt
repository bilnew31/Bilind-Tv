package com.bilind.tv

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class FilmData(val categories: List<Category> = emptyList(), val films: List<Channel> = emptyList())

/**
 * پشکا فیلمان: ژ films.json (ل تەنشت channels.json).
 * تنێ فیلمێت مۆلەتا وان ئازاد (Public Domain / CC BY). هەر فیلمەک وەک [Channel] دهێتە نیشادان، ناسنامە ب "f-" دەست پێ دکەت.
 */
object FilmRepo {
    private const val KEY = "films_json"

    fun isFilm(c: Channel) = c.id.startsWith("f-")

    suspend fun load(ctx: Context): FilmData = withContext(Dispatchers.IO) {
        val prefs = ctx.getSharedPreferences("bilind", Context.MODE_PRIVATE)
        Servers.fetch("films.json") { s ->
            parse(s).also { if (it.films.isEmpty()) error("empty"); prefs.edit().putString(KEY, s).apply() }
        }
            ?: prefs.getString(KEY, null)?.let { runCatching { parse(it) }.getOrNull() }
            ?: runCatching { parse(ctx.assets.open("films.json").bufferedReader().use { it.readText() }) }.getOrDefault(FilmData())
    }

    private fun parse(json: String): FilmData {
        val root = JSONObject(json)
        val cats = root.getJSONArray("categories")
        val arr = root.getJSONArray("films")
        return FilmData(
            (0 until cats.length()).map { cats.getJSONObject(it).let { o -> Category(o.getString("id"), o.getString("name")) } },
            (0 until arr.length()).map { arr.getJSONObject(it) }.filter { !it.optBoolean("hidden") }.map { o ->
                Channel(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    category = o.optString("category"),
                    logo = o.optString("poster"),
                    url = o.getString("url"),
                    test = false,
                    info = listOfNotNull(
                        o.optInt("year").takeIf { it > 0 }?.toString(), o.optInt("minutes").takeIf { it > 0 }?.let { "$it خولەک" },
                        "بێ دەنگ".takeIf { o.optBoolean("silent") }).joinToString("  ·  "),
                    extra = listOf(o.optString("original"), o.optString("credit")).filter { it.isNotBlank() }.joinToString("  ·  ")
                )
            }.filter { it.url.startsWith("https://") }
        )
    }
}

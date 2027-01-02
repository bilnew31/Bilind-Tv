package com.bilind.tv

import android.app.Activity
import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * ڕێکخستنێن ئەپی ژ «config» د channels.json دا (ژ Bilind Admin دهێنە گوهۆڕین).
 * هەر بەشەک ب تنێ دهێتە خواندن: ئەگەر ئێک خەلەت بیت، یێ ئەسلی دمینیت ۆ ئەپ ناکەڤیت.
 */
object Config {
    data class Message(val text: String, val from: String, val until: String) {
        fun active(today: String) = text.isNotBlank() && (from.isBlank() || from <= today) && (until.isBlank() || until >= today)
    }

    var groups: List<Group> = Groups.defaults; private set
    var pinned: List<String> = listOf("rudaw", "k24", "ava"); private set
    var message: Message? = null; private set
    var promoSeconds = 8; private set
    var cities: List<Weather.City> = Weather.defaults; private set
    var theme = ""; private set
    var logo = ""; private set
    var servers: List<String> = emptyList(); private set
    private var texts: Map<String, String> = emptyMap()
    private var raw: String? = null

    private const val KEY = "config_json"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("bilind", Context.MODE_PRIVATE)

    /** ڕێکخستنێن جارا دوماهیێ (بەری کو ئینتەرنێت بهێت)، یان یێن د ناڤ ئەپی دا */
    fun load(ctx: Context) {
        if (raw != null) return
        apply(prefs(ctx).getString(KEY, null) ?: runCatching {
            JSONObject(ctx.assets.open("channels.json").bufferedReader().use { it.readText() }).optJSONObject("config")?.toString()
        }.getOrNull() ?: "{}")
    }

    /** ڕێکخستنێن نوی ژ لیستێ. ڕاست ڤەدگێڕیت ئەگەر تشتەک هاتبیتە گوهۆڕین */
    fun update(ctx: Context, root: JSONObject): Boolean {
        val s = root.optJSONObject("config")?.toString() ?: "{}"
        if (s == raw) return false
        prefs(ctx).edit().putString(KEY, s).apply()
        apply(s)
        return true
    }

    private fun apply(s: String) {
        raw = s
        val o = runCatching { JSONObject(s) }.getOrDefault(JSONObject())
        groups = runCatching { parseGroups(o.optJSONArray("groups")) }.getOrNull() ?: Groups.defaults
        pinned = strings(o.optJSONArray("pinned")) ?: listOf("rudaw", "k24", "ava")
        message = o.optJSONObject("message")?.let { Message(it.optString("text").trim(), it.optString("from"), it.optString("until")) }
        promoSeconds = o.optInt("promoSeconds", 8).coerceIn(3, 120)
        theme = o.optString("theme")
        logo = o.optString("logo")
        servers = (strings(o.optJSONArray("servers")) ?: emptyList()).filter { it.startsWith("https://") }.map { it.trimEnd('/') + "/" }
        texts = o.optJSONObject("texts")?.let { t -> t.keys().asSequence().associateWith { k -> t.optString(k).trim() }.filterValues { it.isNotEmpty() } } ?: emptyMap()
        cities = runCatching {
            val a = o.getJSONArray("cities")
            (0 until a.length()).map { a.getJSONObject(it) }.map { Weather.City(it.getString("name"), it.getDouble("lat"), it.getDouble("lon")) }
                .filter { it.name.isNotBlank() && it.lat in -90.0..90.0 && it.lon in -180.0..180.0 }
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: Weather.defaults
    }

    private fun strings(a: JSONArray?): List<String>? = a?.let { (0 until it.length()).map { i -> it.optString(i) }.filter { s -> s.isNotBlank() } }

    /** پۆلێن ئەسلی یاسایا خۆ دپارێزن (ناڤ/ڕەنگ/ئایکۆن/ڕێز دهێنە گوهۆڕین)؛ یێن نوی ب پۆلا کەنالی دهێنە نیاسین */
    private fun parseGroups(a: JSONArray?): List<Group>? {
        if (a == null) return null
        val seen = mutableSetOf<String>()
        val out = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
            val id = o.optString("id"); if (id.isBlank() || !seen.add(id)) return@mapNotNull null
            val d = Groups.defaults.firstOrNull { it.id == id }
            val name = o.optString("name").trim().ifEmpty { d?.name ?: return@mapNotNull null }
            val color = runCatching { Color.parseColor(o.getString("color")) }.getOrNull() ?: d?.color ?: 0xFF64748B.toInt()
            val subs = o.optJSONArray("subs")?.let { s -> (0 until s.length()).mapNotNull { s.optJSONObject(it) }.map { it.optString("id") to it.optString("name") } } ?: d?.subs ?: emptyList()
            Group(id, o.optString("icon").ifBlank { d?.icon ?: "📺" }, name, color, subs, o.optBoolean("hidden") && id != "ku", d == null, d?.match ?: { c -> c.category == id })
        }
        if (out.isEmpty()) return null
        return out + Groups.defaults.filter { it.id !in seen }      // پۆلەکا نوی یا ئەپی کو هێشتا د لیستێ دا نینە
    }

    fun text(ctx: Context, key: String, res: Int): String = texts[key] ?: ctx.getString(res)

    /** «{n}» ژمارا کەنالان، «{k}» یێن کوردی */
    fun welcome(ctx: Context, n: Int, k: Int): String =
        texts["welcome"]?.replace("{n}", "$n")?.replace("{k}", "$k") ?: ctx.getString(R.string.welcome, n, k)

    fun today(): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

    /** ڕەنگێ سەرەکی: بەری setContentView */
    fun paint(a: Activity) {
        load(a)
        val style = when (theme) {
            "blue" -> R.style.Accent_Blue
            "green" -> R.style.Accent_Green
            "purple" -> R.style.Accent_Purple
            "orange" -> R.style.Accent_Orange
            "cyan" -> R.style.Accent_Cyan
            "pink" -> R.style.Accent_Pink
            else -> return
        }
        a.theme.applyStyle(style, true)
    }
}

/** سێرڤەرێ سەرەکی (GitHub) ۆ یێن یەدەگ: یێ ئێکێ یێ بەرسڤێ ددەت بۆ لیستێ ۆ وێنەیان دهێتە بکارئینان */
object Servers {
    val primary = BuildConfig.CHANNELS_URL.substringBeforeLast('/') + "/"
    @Volatile var active = primary; private set

    /** [use] دڤێت خەلەتیێ بهاڤێت ئەگەر ناڤەرۆک نە یا درست بیت، دا سێرڤەرێ دی بهێتە تاقیکرن */
    fun <T> fetch(file: String, use: (String) -> T): T? {
        for (base in (listOf(primary) + Config.servers).distinct()) {
            runCatching { use(get(base + file)) }.getOrNull()?.let { active = base; return it }
        }
        return null
    }

    private fun get(url: String): String {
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
}

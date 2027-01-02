package com.bilind.tv

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

/** کەش و هەوا ژ Open-Meteo (بێ پارە، بێ کلیل) */
object Weather {
    data class City(val name: String, val lat: Double, val lon: Double)
    data class Day(val weekday: Int, val code: Int, val max: Int, val min: Int)
    data class Now(val temp: Int, val code: Int, val humidity: Int, val wind: Int, val max: Int, val min: Int, val days: List<Day>)

    val defaults = listOf(
        City("دهۆک", 36.867, 42.988), City("زاخۆ", 37.144, 42.687), City("ئامێدی", 37.092, 43.487),
        City("ئاکرێ", 36.741, 43.893), City("سێمێل", 36.858, 42.851), City("هەولێر", 36.191, 44.009),
        City("سلێمانی", 35.557, 45.435), City("کەرکووک", 35.468, 44.392), City("هەڵەبجە", 35.178, 45.986),
        City("سۆران", 36.653, 44.544), City("ڕانیە", 36.255, 44.883), City("دەربەندیخان", 35.113, 45.693)
    )

    private val weekdays = listOf("ئێکشەمب", "دووشەمب", "سێشەمب", "چارشەمب", "پێنجشەمب", "ئەینی", "شەمبی")
    fun weekday(d: Int) = weekdays[(d - 1).coerceIn(0, 6)]   // Calendar.SUNDAY = 1

    fun icon(c: Int): Pair<String, String> = when {
        c == 0 -> "☀️" to "ئاسمان ساییە"
        c <= 2 -> "🌤️" to "کێم ئەور"
        c == 3 -> "☁️" to "ئەورە"
        c <= 48 -> "🌫️" to "مژ"
        c <= 57 -> "🌦️" to "نمنمک"
        c <= 67 -> "🌧️" to "باران"
        c <= 77 -> "❄️" to "بەفر"
        c <= 82 -> "🌧️" to "باران"
        c <= 86 -> "🌨️" to "بەفر"
        else -> "⛈️" to "بروسک و باران"
    }

    val cities: List<City> get() = Config.cities

    /** ب ناڤی: دا ئەگەر لیستا باژێران بهێتە گوهۆڕین، باژێرێ بکارئینەری وەک خۆ بمینیت */
    fun cityIndex(ctx: Context): Int {
        val p = ctx.getSharedPreferences("bilind", Context.MODE_PRIVATE)
        val name = p.getString("cityName", null) ?: if (p.contains("city")) defaults.getOrNull(p.getInt("city", 0))?.name else null   // بینەرێ نوی: باژێرێ ئێکێ
        return cities.indexOfFirst { it.name == name }.coerceAtLeast(0)
    }
    fun saveCity(ctx: Context, i: Int) = ctx.getSharedPreferences("bilind", Context.MODE_PRIVATE).edit().putInt("city", i).putString("cityName", cities[i].name).apply()

    suspend fun load(city: City): Now? = withContext(Dispatchers.IO) {
        try {
            val url = URL("https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}" +
                "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min&timezone=Asia%2FBaghdad&forecast_days=5")
            val con = url.openConnection() as HttpURLConnection
            con.connectTimeout = 10000; con.readTimeout = 10000
            val j = JSONObject(con.inputStream.bufferedReader().use { it.readText() })
            val cu = j.getJSONObject("current")
            val d = j.getJSONObject("daily")
            val times = d.getJSONArray("time"); val codes = d.getJSONArray("weather_code")
            val mx = d.getJSONArray("temperature_2m_max"); val mn = d.getJSONArray("temperature_2m_min")
            val days = (1 until times.length()).map { i ->
                val p = times.getString(i).split("-")
                val cal = Calendar.getInstance().apply { set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt()) }
                Day(cal.get(Calendar.DAY_OF_WEEK), codes.getInt(i), Math.round(mx.getDouble(i)).toInt(), Math.round(mn.getDouble(i)).toInt())
            }
            Now(Math.round(cu.getDouble("temperature_2m")).toInt(), cu.getInt("weather_code"), cu.getInt("relative_humidity_2m"),
                Math.round(cu.getDouble("wind_speed_10m")).toInt(), Math.round(mx.getDouble(0)).toInt(), Math.round(mn.getDouble(0)).toInt(), days)
        } catch (e: Exception) { null }
    }
}

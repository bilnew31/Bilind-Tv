package com.bilind.tv

import android.content.Context

/** پۆلێن (Groups): کوردی، بادینی، عەرەبی، وەرزش ... */
data class Group(
    val id: String,
    val icon: String,
    val name: String,
    val color: Int,
    val subs: List<Pair<String, String>> = emptyList(),
    val hidden: Boolean = false,
    val custom: Boolean = false,      // ژ Bilind Admin هاتیە زێدەکرن
    val match: (Channel) -> Boolean
)

object Groups {
    private val quranRx = Regex("quran|qur'an|قرآن|قران|قورئان|sunnah|iqraa|makkah|eman|farmoda|amozhgary|ئیمان|فەرموودە|ئامۆژگاری", RegexOption.IGNORE_CASE)
    private val kidsRx = Regex("baraem|majid|minika|cocuk|çocuk|zarok|afarin|atfal|junior|kids|spacetoon|mawaheb|koogi|kidco|زارۆک|ئافەرین", RegexOption.IGNORE_CASE)
    private val musicRx = Regex("music|muzik|müzik|clip|rotana|mazzika|number1|power|kral|aghani|tarab|fairuz|mix|4kurd|navahang|4 music|avang|pmc|tempo", RegexOption.IGNORE_CASE)

    /** کەنالێت دۆکیومێنتاری یێن د پۆلێن دی ژی دا */
    private val docIds = setOf("w-asharqdocumentary-sa", "w-asharqdiscovery-sa", "w-ch4teendocumentary-kw")

    fun isKurdish(c: Channel) = !c.id.startsWith("w-")
    fun isQuran(c: Channel) = c.category == "religion" || quranRx.containsMatchIn(c.name)
    fun isKids(c: Channel) = c.category == "kids" || kidsRx.containsMatchIn(c.name)

    /** پۆلێن ئەسلی یێن ئەپی */
    val defaults = listOf(
        Group("ku", "☀", "کوردی", 0xFFFF3D5A.toInt()) { isKurdish(it) },
        Group("badinan", "🏔", "بادینی", 0xFF12A36B.toInt()) { it.category == "badinan" },
        Group("news", "📰", "دەنگوباس", 0xFF2F6BFF.toInt()) { it.category == "news" || it.category == "world" },
        Group("ar", "🌙", "عەرەبی", 0xFF0EA5B7.toInt(),
            listOf("ar_iq" to "عیراقی", "ar_gulf" to "خەلیجی", "ar_eg" to "میسری", "ar_lb" to "لوبنانی")) { it.category.startsWith("ar_") },
        Group("sport", "⚽", "وەرزش", 0xFFFF8A00.toInt()) { it.category == "sport" },
        Group("doc", "🎬", "دۆکیومێنتاری", 0xFF0D9488.toInt()) { it.category == "documentary" || it.id in docIds },
        Group("rel", "📖", "ئایینی و قورئان", 0xFF8B5CF6.toInt()) { isQuran(it) },
        Group("kids", "🧒", "زارۆک", 0xFFE11D74.toInt()) { isKids(it) },
        Group("music", "🎵", "مۆسیقا و هونەر", 0xFFF59E0B.toInt()) { it.category == "art" || musicRx.containsMatchIn(it.name) },
        Group("tr", "🌷", "تورکی", 0xFFDC2626.toInt()) { it.category == "tr" },
        Group("fa", "🌹", "فارسی", 0xFF059669.toInt()) { it.category == "fa" },
        Group("world", "🌍", "نووچەیێت جیهانی", 0xFF64748B.toInt()) { it.category == "world" },
    )

    /** پۆلێن دیار، ب ڕێزا Bilind Admin */
    val all: List<Group> get() = Config.groups.filter { !it.hidden }
    val ku: Group get() = Config.groups.firstOrNull { it.id == "ku" } ?: defaults[0]

    /** پۆلا سەرەکی یا کەنالی (بۆ شریتێ زانیاریێ) */
    fun of(c: Channel): Group = all.firstOrNull { it.custom && it.match(c) } ?: all.firstOrNull { it.id != "ku" && it.match(c) } ?: ku

    fun byId(id: String?) = all.firstOrNull { it.id == id }
}

/** ڕێزکرنا کەنالان، دوماهیک کەنال و یێت دیتین (ل سەر ئامیری) */
object UserPrefs {
    private fun p(ctx: Context) = ctx.getSharedPreferences("bilind", Context.MODE_PRIVATE)

    fun order(ctx: Context): List<String> =
        p(ctx).getString("order", null)?.split(',')?.filter { it.isNotBlank() } ?: emptyList()

    fun saveOrder(ctx: Context, ids: List<String>) = p(ctx).edit().putString("order", ids.joinToString(",")).apply()
    fun resetOrder(ctx: Context) = p(ctx).edit().remove("order").apply()

    /** ڕێزا بکارئینەری ب کار دئینیت؛ کەنالێت نوی ل دوماهیێ */
    fun applyOrder(ctx: Context, list: List<Channel>): List<Channel> {
        val o = order(ctx)
        if (o.isEmpty()) return list
        val pos = o.withIndex().associate { it.value to it.index }
        return list.withIndex().sortedBy { pos[it.value.id] ?: (1_000_000 + it.index) }.map { it.value }
    }

    fun recent(ctx: Context): List<String> =
        p(ctx).getString("recent", null)?.split(',')?.filter { it.isNotBlank() } ?: emptyList()

    fun pushRecent(ctx: Context, id: String) {
        val l = (listOf(id) + recent(ctx).filter { it != id }).take(8)
        p(ctx).edit().putString("recent", l.joinToString(",")).putString("lastId", id).apply()
    }

    fun previewOn(ctx: Context) = p(ctx).getString("preview", "on") == "on"
}

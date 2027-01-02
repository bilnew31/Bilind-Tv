package com.bilind.tv

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load

enum class CardKind { WIDE, ROUND, RECENT, FILM }

/** ڕیزەک ل شاشەیا سەرەکی */
data class Row(val title: String, val channels: List<Channel>, val kind: CardKind = CardKind.WIDE)

/** لۆگۆ یان پیتا ئێکێ یا کەنالی */
fun bindLogo(logo: ImageView, letter: TextView, ch: Channel) {
    if (ch.logo.isNotBlank()) {
        logo.visibility = View.VISIBLE
        letter.visibility = View.GONE
        logo.load(Media.url(logo.context, ch.logo)) { crossfade(true) }
    } else {
        logo.visibility = View.GONE
        letter.visibility = View.VISIBLE
        letter.text = ch.name.trim().take(1)
        letter.setTextColor(Tint.fallback(ch))
    }
}

/** ڕێزا ئاسۆیی: ب ئاراستەیا LTR + ڕێزکرنا بەروڤاژی، دا کەنالێ ئێکێ هەردەم ل لایێ ڕاستێ بیت
 *  (ڕێزێت RTL ل سەر هندەک TV پشتی ڤەبوونێ ب خۆ دچوونە دوماهیێ) */
class RowLayoutManager(ctx: android.content.Context) : LinearLayoutManager(ctx, HORIZONTAL, true) {
    var wantStart = true
    override fun onLayoutCompleted(state: RecyclerView.State) {
        super.onLayoutCompleted(state)
        if (wantStart && state.itemCount > 0 && childCount > 0) {
            wantStart = false
            if (findFirstCompletelyVisibleItemPosition() != 0) scrollToPositionWithOffset(0, 0)
        }
    }
}

/** ڕێزەکێ بزڤڕینە دەستپێکێ (ئەگەر نە ل سەر وێ بیت) */
fun resetRow(rv: RecyclerView) {
    if (rv.hasFocus()) return
    (rv.layoutManager as? RowLayoutManager)?.let { it.wantStart = true; it.scrollToPositionWithOffset(0, 0) }
        ?: rv.scrollToPosition(0)
}

class Callbacks(
    val numberOf: (Channel) -> Int,
    val isFav: (Channel) -> Boolean,
    val onFocus: (Channel) -> Unit,
    val onPlay: (Channel, List<Channel>) -> Unit,   // کەنال + ئەو لیستا ▲▼ تێدا دگەڕن (ڤالا = هەمی)
    val onLong: (Channel) -> Unit,
    val isPicked: (Channel) -> Boolean = { false },
    val showNumbers: () -> Boolean = { false }      // ژمارێن زەر: تنێ دەمێ ڕێزکرنا کەنالان
)

/** ڕیزێن شاشەیا سەرەکی. [header] (پێشانگەه + ڕیکلام) دبیتە ئێکەم ئایتم و دگەل لیستێ دچیتە سەری. */
class RowsAdapter(private val cb: Callbacks, private val header: View? = null) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    var rows: List<Row> = emptyList()
        set(v) { field = v; notifyDataSetChanged() }

    private val pool = RecyclerView.RecycledViewPool()
    private val off get() = if (header != null) 1 else 0

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val title: TextView = v.findViewById(R.id.rowTitle)
        val list: RecyclerView = v.findViewById(R.id.rowList)
    }

    class HeaderVH(v: View) : RecyclerView.ViewHolder(v)

    override fun getItemViewType(position: Int) = if (position < off) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        if (viewType == 1) {
            val box = android.widget.FrameLayout(parent.context)
            box.layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            val hv = header!!
            (hv.parent as? ViewGroup)?.removeView(hv)
            box.addView(hv)
            val holder = HeaderVH(box)
            holder.setIsRecyclable(false)
            return holder
        }
        val h = VH(LayoutInflater.from(parent.context).inflate(R.layout.item_row, parent, false))
        h.list.layoutDirection = View.LAYOUT_DIRECTION_LTR
        h.list.layoutManager = RowLayoutManager(parent.context)
        h.list.itemAnimator = null
        return h
    }

    override fun getItemCount() = rows.size + off

    override fun onViewAttachedToWindow(holder: RecyclerView.ViewHolder) {
        super.onViewAttachedToWindow(holder)
        if (holder is VH) { resetRow(holder.list); holder.list.post { resetRow(holder.list) } }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder !is VH) return
        val h = holder
        val row = rows[position - off]
        h.title.text = "${row.title}  ·  ${row.channels.size}"
        if (row.kind == CardKind.WIDE) h.list.setRecycledViewPool(pool)
        // ڕێزا کوردی: هەمی کەنال · ڕێزێت دی: 40
        h.list.adapter = CardAdapter(if (row.kind == CardKind.ROUND) row.channels else row.channels.take(40), row.kind, cb)
        resetRow(h.list)   // هەردەم ژ دەستپێکێ
        // ل سەر TV (RTL) جارنان ڕێز پشتی ئێکەمین layout دچیتە دوماهیێ: دیسان بزڤڕینە دەستپێکێ
        h.list.post { resetRow(h.list) }
    }
}

class CardAdapter(
    var items: List<Channel>,
    private val kind: CardKind,
    private val cb: Callbacks,
    private val fill: Boolean = false
) : RecyclerView.Adapter<CardAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val logo: ImageView = v.findViewById(R.id.logo)
        val letter: TextView = v.findViewById(R.id.letter)
        val name: TextView = v.findViewById(R.id.name)
        val num: TextView? = v.findViewById(R.id.num)
        val star: View? = v.findViewById(R.id.star)
        val bar: View? = v.findViewById(R.id.bar)
        val info: TextView? = v.findViewById(R.id.info)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(when (kind) {
            CardKind.ROUND -> R.layout.item_round
            CardKind.FILM -> R.layout.item_film
            else -> R.layout.item_card
        }, parent, false)
        v.layoutDirection = View.LAYOUT_DIRECTION_RTL   // ناڤەڕۆکا کارتێ وەک خۆ ب کوردی
        val d = parent.resources.displayMetrics.density
        if (kind == CardKind.ROUND && Ads.isTv(parent.context)) {
            // TV: بازنە 105 × 105 · ناڤ پیت 14
            v.layoutParams = v.layoutParams.apply { width = (122 * d).toInt() }
            v.findViewById<View>(R.id.ringBox).layoutParams.apply { width = (105 * d).toInt(); height = (105 * d).toInt() }
            v.findViewById<TextView>(R.id.name).textSize = 14f
        }
        if (kind == CardKind.RECENT) v.layoutParams = v.layoutParams.apply { width = (225 * d).toInt(); height = (127 * d).toInt() }
        if (fill) {
            // ل سەر TV یێ 5 ستون: کارت ب پانیا ستونێ و ڕێژا 16:9
            val span = ((parent as? RecyclerView)?.layoutManager as? androidx.recyclerview.widget.GridLayoutManager)?.spanCount ?: 2
            val lp = v.layoutParams as ViewGroup.MarginLayoutParams
            val colW = (parent.width - parent.paddingLeft - parent.paddingRight) / span - lp.leftMargin - lp.rightMargin
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT
            if (colW > 0) lp.height = colW * 9 / 16
            v.layoutParams = lp
            if (span >= 5) {
                v.findViewById<TextView>(R.id.name).textSize = 11f
                v.findViewById<TextView>(R.id.num)?.textSize = 10f
            }
        }
        return VH(v)
    }

    override fun getItemCount() = items.size

    // هەر جۆرەکێ کارتێ جودا، دا کارتا بازنەیی نەکەڤیتە د ڕێزێن دی دا
    override fun getItemViewType(position: Int) = kind.ordinal

    override fun onBindViewHolder(h: VH, position: Int) {
        val ch = items[position]
        bindLogo(h.logo, h.letter, ch)
        h.name.text = if (kind == CardKind.ROUND) ch.name.substringBefore(" – ") else ch.name
        h.info?.text = ch.info
        h.num?.text = cb.numberOf(ch).toString()
        h.num?.visibility = if (cb.showNumbers()) View.VISIBLE else View.GONE
        h.star?.visibility = if (cb.isFav(ch)) View.VISIBLE else View.GONE
        h.bar?.visibility = if (kind == CardKind.RECENT) View.VISIBLE else View.GONE
        h.itemView.tag = ch
        h.itemView.isSelected = cb.isPicked(ch)
        h.itemView.setOnClickListener { cb.onPlay(ch, if (kind == CardKind.RECENT) emptyList() else items) }
        h.itemView.setOnLongClickListener { cb.onLong(ch); notifyItemChanged(h.bindingAdapterPosition); true }
        h.itemView.setOnFocusChangeListener { v, f ->
            val s = if (f) 1.08f else 1f
            v.animate().scaleX(s).scaleY(s).setDuration(130).start()
            v.elevation = if (f) 14f else 0f
            if (f) cb.onFocus(ch)
        }
    }
}

/** کارتێت پۆلان */
class TilesAdapter(
    private val counts: (Group) -> List<Channel>,
    private val onOpen: (Group) -> Unit
) : RecyclerView.Adapter<TilesAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val bg: View = v.findViewById(R.id.tileBg)
        val icon: TextView = v.findViewById(R.id.icon)
        val name: TextView = v.findViewById(R.id.tname)
        val count: TextView = v.findViewById(R.id.count)
        val mini: LinearLayout = v.findViewById(R.id.mini)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_tile, parent, false))

    /** پۆلەکا نوی یا ڤالا دیار نابیت */
    private val shown get() = Groups.all.filter { !it.custom || counts(it).isNotEmpty() }
    override fun getItemCount() = shown.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val g = shown[position]
        val list = counts(g)
        val d = h.itemView.resources.displayMetrics.density
        val dark = (g.color and 0xFEFEFE shr 1) or 0xFF000000.toInt()
        h.bg.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(g.color, dark)).apply { cornerRadius = 20 * d }
        h.icon.text = g.icon
        h.name.text = g.name
        h.count.text = "${list.size} " + h.itemView.context.getString(R.string.channels_word)
        h.mini.removeAllViews()
        list.filter { it.logo.isNotBlank() && !it.logo.contains("/t-") }.take(3).forEach { c ->
            val iv = ImageView(h.itemView.context).apply {
                layoutParams = LinearLayout.LayoutParams((44 * d).toInt(), (30 * d).toInt()).apply { marginStart = (6 * d).toInt() }
                setBackgroundColor(0x66000000)
                setPadding((3 * d).toInt(), (3 * d).toInt(), (3 * d).toInt(), (3 * d).toInt())
                scaleType = ImageView.ScaleType.FIT_CENTER
                load(Media.url(context, c.logo))
            }
            h.mini.addView(iv)
        }
        h.itemView.setOnClickListener { onOpen(g) }
        h.itemView.setOnFocusChangeListener { v, f ->
            val s = if (f) 1.06f else 1f
            v.animate().scaleX(s).scaleY(s).setDuration(130).start()
            v.elevation = if (f) 16f else 0f
            v.foreground = if (f) android.graphics.drawable.GradientDrawable().apply {
                setStroke((3 * d).toInt(), 0xFFFFFFFF.toInt()); cornerRadius = 20 * d
            } else null
        }
    }
}

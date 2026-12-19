package com.bilind.tv

import android.text.SpannableString
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load

/** ڕیزەک: ناڤ + لیستا کەنالان */
data class Row(val title: String, val channels: List<Channel>)

private val COLORS = intArrayOf(
    0xFFFF3D5A.toInt(), 0xFF2F6BFF.toInt(), 0xFF12A36B.toInt(), 0xFFFF8A00.toInt(),
    0xFF8B5CF6.toInt(), 0xFF0EA5B7.toInt(), 0xFFE11D74.toInt(), 0xFF64748B.toInt()
)

/** لۆگۆ یان پیتا ئێکێ یا کەنالی */
fun bindLogo(box: View, logo: ImageView, letter: TextView, ch: Channel) {
    if (ch.logo.isNotBlank()) {
        box.setBackgroundResource(R.drawable.logo_box)
        logo.visibility = View.VISIBLE
        letter.visibility = View.GONE
        logo.load(Media.url(box.context, ch.logo)) { crossfade(true) }
    } else {
        box.background = android.graphics.drawable.GradientDrawable().apply {
            setColor(COLORS[ch.name.sumOf { it.code } % COLORS.size]); cornerRadius = 12 * box.resources.displayMetrics.density
        }
        logo.visibility = View.GONE
        letter.visibility = View.VISIBLE
        letter.text = ch.name.trim().take(1)
    }
}

class RowsAdapter(
    private val numberOf: (Channel) -> Int,
    private val onFocus: (Channel) -> Unit,
    private val onPlay: (List<Channel>, Int) -> Unit
) : RecyclerView.Adapter<RowsAdapter.VH>() {

    var rows: List<Row> = emptyList()
        set(v) { field = v; notifyDataSetChanged() }

    private val pool = RecyclerView.RecycledViewPool()

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val title: TextView = v.findViewById(R.id.rowTitle)
        val list: RecyclerView = v.findViewById(R.id.rowList)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val h = VH(LayoutInflater.from(parent.context).inflate(R.layout.item_row, parent, false))
        h.list.layoutManager = LinearLayoutManager(parent.context, LinearLayoutManager.HORIZONTAL, false)
        h.list.setRecycledViewPool(pool)
        h.list.itemAnimator = null
        return h
    }

    override fun getItemCount() = rows.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val row = rows[position]
        h.title.text = "${row.title}  ·  ${row.channels.size}"
        h.list.adapter = CardAdapter(row.channels, numberOf, onFocus) { i -> onPlay(row.channels, i) }
    }
}

class CardAdapter(
    private val items: List<Channel>,
    private val numberOf: (Channel) -> Int,
    private val onFocus: (Channel) -> Unit,
    private val onPlay: (Int) -> Unit
) : RecyclerView.Adapter<CardAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val box: View = v.findViewById(R.id.logoBox)
        val logo: ImageView = v.findViewById(R.id.logo)
        val letter: TextView = v.findViewById(R.id.letter)
        val num: TextView = v.findViewById(R.id.num)
        val name: TextView = v.findViewById(R.id.name)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_card, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val ch = items[position]
        bindLogo(h.box, h.logo, h.letter, ch)
        h.num.text = numberOf(ch).toString()
        h.name.text = ch.name
        h.itemView.setOnClickListener { onPlay(h.bindingAdapterPosition) }
        h.itemView.setOnFocusChangeListener { v, f ->
            val s = if (f) 1.1f else 1f
            v.animate().scaleX(s).scaleY(s).setDuration(120).start()
            v.elevation = if (f) 12f else 0f
            if (f) onFocus(ch)
        }
    }
}

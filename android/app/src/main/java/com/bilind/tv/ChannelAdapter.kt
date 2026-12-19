package com.bilind.tv

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load

class ChannelAdapter(
    private val onPlay: (Int) -> Unit,
    private val onFav: (Channel) -> Unit,
    private val isFav: (Channel) -> Boolean,
    private val numberOf: (Channel) -> Int = { 0 }
) : RecyclerView.Adapter<ChannelAdapter.VH>() {

    var items: List<Channel> = emptyList()
        set(value) { field = value; notifyDataSetChanged() }

    private val colors = intArrayOf(
        0xFFFF3D5A.toInt(), 0xFF2F6BFF.toInt(), 0xFF12A36B.toInt(), 0xFFFF8A00.toInt(),
        0xFF8B5CF6.toInt(), 0xFF0EA5B7.toInt(), 0xFFE11D74.toInt(), 0xFF64748B.toInt()
    )

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val logoBox: View = v.findViewById(R.id.logoBox)
        val logo: ImageView = v.findViewById(R.id.logo)
        val letter: TextView = v.findViewById(R.id.letter)
        val name: TextView = v.findViewById(R.id.name)
        val fav: TextView = v.findViewById(R.id.fav)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_channel, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val ch = items[position]
        val n = numberOf(ch)
        h.name.text = if (n > 0) android.text.SpannableString("$n  ${ch.name}").apply {
            setSpan(android.text.style.ForegroundColorSpan(0xFFFFB020.toInt()), 0, n.toString().length, 0)
        } else ch.name
        val hasLogo = ch.logo.isNotBlank()
        val color = if (hasLogo) 0xFF1C2547.toInt() else colors[ch.name.sumOf { it.code } % colors.size]
        h.logoBox.background = GradientDrawable().apply {
            setColor(color)
            cornerRadii = floatArrayOf(28f, 28f, 28f, 28f, 0f, 0f, 0f, 0f)
        }
        if (hasLogo) {
            h.logo.visibility = View.VISIBLE
            h.letter.visibility = View.GONE
            // لۆگۆ یان ژ ئینتەرنێتێ (https) یان ژ ناڤ ئەپی (logos/…)
            val src = Media.url(h.itemView.context, ch.logo)
            h.logo.load(src) { crossfade(true) }
        } else {
            h.logo.visibility = View.GONE
            h.letter.visibility = View.VISIBLE
            h.letter.text = ch.name.trim().take(1)
        }
        h.fav.setTextColor(if (isFav(ch)) 0xFFFFB020.toInt() else Color.WHITE)
        h.fav.setOnClickListener { onFav(ch); notifyItemChanged(h.bindingAdapterPosition) }

        h.itemView.setOnClickListener { onPlay(h.bindingAdapterPosition) }
        // ل سەر تیڤی: دەستێ درێژ ل سەر OK = دلخواز
        h.itemView.setOnLongClickListener { onFav(ch); notifyItemChanged(h.bindingAdapterPosition); true }
        h.itemView.setOnFocusChangeListener { v, focused ->
            val s = if (focused) 1.08f else 1f
            v.animate().scaleX(s).scaleY(s).setDuration(120).start()
            v.elevation = if (focused) 12f else 0f
        }
    }
}

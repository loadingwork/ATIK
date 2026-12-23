package com.kelompok7.atik

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

/** Sorotan acara dari katalog. Tidak menandai acara sebagai iklan berbayar. */
class HomeBannerAdapter(val events: List<Event>) : RecyclerView.Adapter<HomeBannerAdapter.Holder>() {
    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val image: ImageView = view.findViewById(R.id.homeBannerImage)
        val title: TextView = view.findViewById(R.id.homeBannerTitle)
        val schedule: TextView = view.findViewById(R.id.homeBannerSchedule)
        val counter: TextView = view.findViewById(R.id.homeBannerPosition)
        val open: View = view.findViewById(R.id.homeBannerOpen)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_home_banner, parent, false))

    override fun getItemCount(): Int = events.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val event = events[position]
        holder.image.setImageResource(
            if (event.gambar == R.drawable.poster_senja) R.drawable.atik_hero_senja
            else event.gambar
        )
        holder.itemView.findViewById<TextView>(R.id.homeBannerCategory).text = event.kategori
        holder.image.contentDescription = "Poster ${event.judul}"
        holder.title.text = event.judul
        holder.schedule.text = "${event.tanggal} · ${event.lokasi}"
        holder.counter.text = "${position + 1} / ${events.size}"
        holder.counter.contentDescription = "Acara ${position + 1} dari ${events.size}. Geser untuk acara lainnya."
        holder.open.setOnClickListener { EventAdapter.openDetail(it.context, event) }
    }
}

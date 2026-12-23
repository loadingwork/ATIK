package com.kelompok7.atik

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class EventAdapter(
    private var data: List<Event>,
    private val landscape: Boolean = false
) : RecyclerView.Adapter<EventAdapter.VH>() {

    class VH(view: View) : RecyclerView.ViewHolder(view)

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): VH {

        val layout = if (landscape) {
            R.layout.item_event_home
        } else {
            R.layout.item_event_near
        }

        val view = LayoutInflater.from(parent.context)
            .inflate(layout, parent, false)

        if (landscape) {
            val availableWidth = parent.width.takeIf {
                it > 0
            } ?: parent.resources.displayMetrics.widthPixels

            val density = parent.resources.displayMetrics.density
            val cardWidth = ((availableWidth - parent.paddingLeft - parent.paddingRight) * 0.56f)
                .toInt().coerceAtLeast((190 * density).toInt())

            view.layoutParams = (
                    view.layoutParams ?: ViewGroup.LayoutParams(
                        cardWidth,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    ).apply {
                    width = cardWidth
                    height = ViewGroup.LayoutParams.WRAP_CONTENT
                }
        }

        return VH(view)
    }

    override fun getItemCount(): Int = data.size

    fun submit(events: List<Event>) {
        data = events.toList()
        notifyDataSetChanged()
    }

    override fun onBindViewHolder(
        holder: VH,
        position: Int
    ) {

        val event = data[position]

        if (landscape) {
            bindHomeCard(holder, event)
        } else {
            bindNearbyCard(holder, event)
        }

        holder.itemView.setOnClickListener {
            openDetail(it.context, event)
        }

        holder.itemView.contentDescription =
            "${event.judul}, ${event.tanggal}, " +
                    "${event.lokasi}. Buka detail acara."
    }

    private fun bindHomeCard(
        holder: VH,
        event: Event
    ) {

        val view = holder.itemView

        val image = view.findViewById<ImageView>(
            R.id.imgHomeEvent
        )

        val category = view.findViewById<TextView>(
            R.id.tvHomeCategory
        )

        val categoryBadge = view.findViewById<View>(
            R.id.homeCategoryBadge
        )

        val title = view.findViewById<TextView>(
            R.id.tvHomeEventTitle
        )

        val date = view.findViewById<TextView>(
            R.id.tvHomeEventDate
        )

        val location = view.findViewById<TextView>(
            R.id.tvHomeEventLocation
        )

        val price = view.findViewById<TextView>(
            R.id.tvHomeEventPrice
        )

        val detailButton = view.findViewById<View>(
            R.id.btnHomeEventDetail
        )

        PosterImageLoader.load(
            imageView = image,
            posterUrl = event.posterUrl,
            fallbackRes = event.gambar,
            widthDp = if (landscape) 260 else 100,
            heightDp = if (landscape) 130 else 100
        )
        image.contentDescription = "Poster ${event.judul}"

        category.text = event.kategori

        categoryBadge.visibility =
            if (event.kategori.isBlank()) {
                View.GONE
            } else {
                View.VISIBLE
            }

        title.text = event.judul
        date.text = event.tanggal
        location.text = event.lokasi

        price.text = if (event.harga == 0) {
            "Gratis"
        } else {
            "${event.hargaRupiah()}"
        }

        detailButton.setOnClickListener {
            openDetail(it.context, event)
        }

        detailButton.contentDescription =
            "Lihat detail ${event.judul}"
    }

    private fun bindNearbyCard(
        holder: VH,
        event: Event
    ) {

        val view = holder.itemView

        val image = view.findViewById<ImageView>(
            R.id.imgEvent
        )

        val category = view.findViewById<TextView>(
            R.id.tvKategoriEvent
        )

        val title = view.findViewById<TextView>(
            R.id.tvJudul
        )

        val schedule = view.findViewById<TextView>(
            R.id.tvJadwal
        )

        val price = view.findViewById<TextView>(
            R.id.tvHarga
        )

        PosterImageLoader.load(
            imageView = image,
            posterUrl = event.posterUrl,
            fallbackRes = event.gambar,
            widthDp = if (landscape) 260 else 100,
            heightDp = if (landscape) 130 else 100
        )
        image.contentDescription = "Poster ${event.judul}"

        category.text = event.kategori
        title.text = event.judul

        schedule.text =
            "${event.tanggal} · ${event.lokasi}"

        price.text = if (event.harga == 0) {
            "Gratis"
        } else {
            "Mulai ${event.hargaRupiah()}"
        }
    }

    companion object {

        fun openDetail(
            context: Context,
            event: Event
        ) {

            val intent = Intent(
                context,
                DetailEventActivity::class.java
            ).apply {

                putExtra("event_id", event.id)

                putExtra("judul", event.judul)

                putExtra("kategori", event.kategori)

                putExtra("tanggal", event.tanggal)

                putExtra("lokasi", event.lokasi)

                putExtra(
                    "jadwal",
                    "${event.tanggal} · ${event.lokasi}"
                )

                putExtra("gambar", event.gambar)

                putExtra("poster_url", event.posterUrl)

                putExtra("deskripsi", event.deskripsi)

                putExtra("harga", event.hargaRupiah())

                putExtra("harga_nominal", event.harga)
            }

            context.startActivity(intent)
        }
    }
}
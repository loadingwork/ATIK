package com.kelompok7.atik

import android.os.Bundle
import android.view.View
import android.webkit.WebView
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.kelompok7.atik.data.events.TicketRepository
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.Executors

class DetailEventActivity : AppCompatActivity() {
    private val executor = Executors.newSingleThreadExecutor()
    private val repository = TicketRepository()
    private val rupiahFormatter = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID")).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }
    private var eventId = 0
    private var eventTitle = ""
    private var isLoadingTickets = false
    private lateinit var buyButton: Button
    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_detail_event)
        buyButton = findViewById(R.id.btnBeli)
        statusView = findViewById(R.id.tvTicketStatus)
        applyWindowInsets()
        displayEvent()
        findViewById<Button>(R.id.btnKembali).setOnClickListener { finish() }
        buyButton.setOnClickListener { loadTicketTypes() }
        setupFavoriteButton()
    }

    private fun setupFavoriteButton() {
        val container = buyButton.parent as? android.view.ViewGroup ?: return
        val favBtn = com.google.android.material.button.MaterialButton(
            this,
            null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle
        ).apply {
            isAllCaps = false
            fun refreshText() {
                val saved = FavoritesStore.isFavorite(this@DetailEventActivity, eventId)
                text = if (saved) "♥ Tersimpan di Favorit" else "♡ Simpan ke Favorit"
            }
            refreshText()
            setOnClickListener {
                val added = FavoritesStore.toggle(this@DetailEventActivity, eventId)
                refreshText()
                android.widget.Toast.makeText(
                    this@DetailEventActivity,
                    if (added) "Ditambahkan ke Favorit." else "Dihapus dari Favorit.",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
        val idx = container.indexOfChild(buyButton)
        container.addView(favBtn, idx.coerceAtLeast(0))
    }

    private fun displayEvent() {
        eventId = intent.getIntExtra("event_id", 0)
        eventTitle = intent.getStringExtra("judul").orEmpty()
        val category = intent.getStringExtra("kategori").orEmpty()
        val schedule = intent.getStringExtra("jadwal").orEmpty()
        val price = intent.getIntExtra("harga_nominal", -1)
        val image = intent.getIntExtra("gambar", 0)
        val posterUrl = intent.getStringExtra("poster_url").orEmpty()
        findViewById<TextView>(R.id.tvJudul).text = eventTitle.ifBlank { "Detail acara" }
        findViewById<TextView>(R.id.tvKategori).text = category.ifBlank { "Acara" }
        findViewById<TextView>(R.id.tvJadwal).text = schedule.ifBlank { "Jadwal belum tersedia." }
        findViewById<TextView>(R.id.tvHarga).text = when {
            price == 0 -> "Gratis"
            price > 0 -> "Mulai\n${rupiahFormatter.format(price)}"
            else -> "Lihat pilihan tiket"
        }
        findViewById<TextView>(R.id.tvDeskripsi).text = intent.getStringExtra("deskripsi")
            ?.takeIf { it.isNotBlank() } ?: "Deskripsi acara belum tersedia."
        findViewById<ImageView>(R.id.imgPoster).apply {
            PosterImageLoader.load(
                imageView = this,
                posterUrl = posterUrl,
                fallbackRes = if (image != 0) image else android.R.drawable.ic_menu_gallery,
                widthDp = 360,
                heightDp = 220
            )
            contentDescription = "Poster $eventTitle"
        }
        buyButton.text = "Pilih tiket"
        buyButton.isEnabled = eventId > 0
        if (eventId <= 0) showStatus("Identitas acara tidak tersedia. Kembali ke beranda dan buka acara ini lagi.")

        showEventMap()
    }

    /** Menampilkan peta Leaflet sesuai acara yang dibuka. */
    private fun showEventMap() {
        val webMap = findViewById<WebView>(R.id.webMap) ?: return
        val lat = intent.getDoubleExtra("latitude", -6.966667)
        val lng = intent.getDoubleExtra("longitude", 110.416667)
        LeafletMap.show(webMap, lat, lng, eventTitle.ifBlank { "Lokasi Acara" })
    }

    private fun loadTicketTypes() {
        if (isLoadingTickets || eventId <= 0) return
        isLoadingTickets = true
        buyButton.isEnabled = false
        buyButton.text = "Memuat tiket..."
        showStatus("Memuat pilihan tiket...", true)

        executor.execute {
            try {
                val tickets = repository.loadForEvent(eventId)
                runOnUiThread {
                    isLoadingTickets = false
                    buyButton.isEnabled = true
                    buyButton.text = "Pilih tiket"
                    statusView.visibility = View.GONE
                    if (tickets.isEmpty()) {
                        showStatus("Belum ada jenis tiket yang tersedia untuk acara ini.", false)
                    } else {
                        TicketSelectionSheet(
                            this,
                            eventTitle,
                            tickets,
                            intent.getIntExtra("gambar", 0),
                            intent.getStringExtra("jadwal").orEmpty()
                        ).show()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    isLoadingTickets = false
                    buyButton.isEnabled = true
                    buyButton.text = "Pilih tiket"
                    showStatus(e.message ?: "Gagal memuat tiket.", false)
                }
            }
        }
    }

    private fun showStatus(message: String, loading: Boolean = false) {
        statusView.text = message
        statusView.visibility = View.VISIBLE
    }

    private fun applyWindowInsets() {
        val root = findViewById<View>(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }
}

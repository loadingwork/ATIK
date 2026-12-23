package com.kelompok7.atik.eo

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.kelompok7.atik.R
import com.kelompok7.atik.auth.data.SessionCheckResult
import com.kelompok7.atik.auth.data.SessionCoordinator
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executors

/** Form EO menambah acara + jenis tiket. */
class EoEventFormActivity : AppCompatActivity() {

    private val categories = listOf("Musik", "Wisata", "Olahraga", "Workshop", "Pameran", "Talkshow")
    private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("id-ID"))
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("id-ID"))
    private var pickedDate: LocalDate? = null
    private var pickedTime: LocalTime? = LocalTime.of(19, 0)
    private var pickedLat: Double? = null
    private var pickedLon: Double? = null
    private var pickedPosterUri: Uri? = null

    private lateinit var llTiket: LinearLayout

    private val posterPickerLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            pickedPosterUri = uri
            findViewById<ImageView>(R.id.ivPosterPreview)?.apply {
                setImageURI(uri)
                visibility = View.VISIBLE
            }
            findViewById<TextView>(R.id.tvPosterStatus)?.text = "Poster dipilih dan siap diunggah."
            findViewById<com.google.android.material.button.MaterialButton>(R.id.btnPilihPoster)?.text =
                "Ganti Poster Acara"
        }
    }

    private val mapPickerLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val lat = result.data!!.getDoubleExtra(EoLocationPickerActivity.EXTRA_LATITUDE, Double.NaN)
            val lon = result.data!!.getDoubleExtra(EoLocationPickerActivity.EXTRA_LONGITUDE, Double.NaN)
            if (lat.isFinite() && lon.isFinite()) {
                pickedLat = lat
                pickedLon = lon
                findViewById<TextView>(R.id.tvLokasiPetaStatus)?.text =
                    "📍 Titik peta dipilih: %.5f, %.5f".format(lat, lon)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EoAccessGuard.checkAndGuard(this)
        enableEdgeToEdge()
        setContentView(R.layout.activity_eo_event_form)

        val root = findViewById<View>(R.id.eoFormRoot)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)

        llTiket = findViewById(R.id.llTiket)

        findViewById<View>(R.id.btnFormBack).setOnClickListener { finish() }

        findViewById<View>(R.id.btnPilihPoster)?.setOnClickListener {
            posterPickerLauncher.launch("image/*")
        }

        val acKategori = findViewById<MaterialAutoCompleteTextView>(R.id.acKategori)
        acKategori.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, categories)
        )
        acKategori.setOnItemClickListener { _, _, position, _ ->
            applyCategoryFormMode(categories[position] == "Wisata")
        }

        findViewById<TextInputEditText>(R.id.etTanggal).setOnClickListener { pickDate() }

        val etJamView = findViewById<TextInputEditText>(R.id.etJam)
        etJamView?.setText(pickedTime!!.format(timeFormat))
        etJamView?.setOnClickListener { pickTime() }

        findViewById<View>(R.id.btnPilihLokasiPeta)?.setOnClickListener {
            val intent = Intent(this, EoLocationPickerActivity::class.java).apply {
                pickedLat?.let { putExtra(EoLocationPickerActivity.EXTRA_LATITUDE, it) }
                pickedLon?.let { putExtra(EoLocationPickerActivity.EXTRA_LONGITUDE, it) }
            }
            mapPickerLauncher.launch(intent)
        }

        addTicketRow()
        findViewById<View>(R.id.btnTambahTiket).setOnClickListener { addTicketRow() }
        findViewById<View>(R.id.btnSimpanDraf).setOnClickListener { submit(publish = false) }
        findViewById<View>(R.id.btnTerbitkan).setOnClickListener { submit(publish = true) }
    }

    override fun onResume() {
        super.onResume()
        EoAccessGuard.checkAndGuard(this)
    }

    private fun applyCategoryFormMode(isWisata: Boolean) {
        findViewById<View>(R.id.llWisataExtra)?.visibility = if (isWisata) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tvInfoSectionTitle)?.text =
            if (isWisata) "Informasi destinasi wisata" else "Informasi acara"
        findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.tilJudul)?.hint =
            if (isWisata) "Nama tempat / destinasi wisata" else "Nama acara"
        findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.tilTanggal)?.hint =
            if (isWisata) "Berlaku mulai tanggal" else "Tanggal acara"
        findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.tilJam)?.hint =
            if (isWisata) "Jam buka" else getString(R.string.eo_form_event_time_hint)
        findViewById<TextView>(R.id.tvTicketSectionTitle)?.text =
            if (isWisata) "Tiket masuk / Paket wisata" else "Jenis tiket"
    }

    private fun pickDate() {
        val now = pickedDate ?: LocalDate.now()
        DatePickerDialog(this, { _, y, m, d ->
            pickedDate = LocalDate.of(y, m + 1, d)
            findViewById<TextInputEditText>(R.id.etTanggal).setText(pickedDate!!.format(dateFormat))
        }, now.year, now.monthValue - 1, now.dayOfMonth).show()
    }

    private fun pickTime() {
        val now = pickedTime ?: LocalTime.of(19, 0)
        TimePickerDialog(this, { _, h, m ->
            pickedTime = LocalTime.of(h, m)
            findViewById<TextInputEditText>(R.id.etJam)?.setText(pickedTime!!.format(timeFormat))
        }, now.hour, now.minute, true).show()
    }

    private fun addTicketRow() {
        val row = layoutInflater.inflate(R.layout.item_eo_ticket_input, llTiket, false)
        row.findViewById<View>(R.id.btnHapusTiket).setOnClickListener {
            if (llTiket.childCount > 1) llTiket.removeView(row)
            else Toast.makeText(this, "Minimal satu jenis tiket.", Toast.LENGTH_SHORT).show()
        }
        llTiket.addView(row)
    }

    private fun submit(publish: Boolean) {
        val judul = text(R.id.etJudul)
        val kategori = findViewById<MaterialAutoCompleteTextView>(R.id.acKategori).text.toString().trim()
        val kota = text(R.id.etKota)
        val venue = text(R.id.etVenue)
        val deskripsiRaw = text(R.id.etDeskripsi)
        val isWisata = kategori.equals("Wisata", ignoreCase = true)
        val deskripsi = if (isWisata) {
            val jamTutup = text(R.id.etWisataJamTutup)
            val fasilitas = text(R.id.etWisataFasilitas)
            val ketentuan = text(R.id.etWisataKetentuan)
            buildString {
                if (deskripsiRaw.isNotBlank()) append(deskripsiRaw).append("\n\n")
                if (jamTutup.isNotBlank()) append("Jam Tutup: ").append(jamTutup).append("\n")
                if (fasilitas.isNotBlank()) append("Fasilitas: ").append(fasilitas).append("\n")
                if (ketentuan.isNotBlank()) append("Ketentuan Kunjungan: ").append(ketentuan)
            }.trim()
        } else {
            deskripsiRaw
        }

        when {
            pickedPosterUri == null -> return toast("Wajib pilih dan unggah poster acara terlebih dahulu.")
            judul.length < 3 -> return fail(R.id.etJudul, "Isi nama acara minimal 3 karakter.")
            kategori.isEmpty() -> return toast("Pilih kategori acara.")
            pickedDate == null -> return toast("Pilih tanggal acara.")
            kota.isEmpty() -> return fail(R.id.etKota, "Isi kota acara.")
            venue.isEmpty() -> return fail(R.id.etVenue, "Isi nama tempat / alamat lokasi acara.")
        }

        val tickets = mutableListOf<Triple<String, Long, Int>>()
        for (i in 0 until llTiket.childCount) {
            val row = llTiket.getChildAt(i)
            val nama = row.findViewById<TextInputEditText>(R.id.etTiketNama).text.toString().trim()
            val harga = row.findViewById<TextInputEditText>(R.id.etTiketHarga).text.toString().toLongOrNull()
            val kuota = row.findViewById<TextInputEditText>(R.id.etTiketKuota).text.toString().toIntOrNull()
            if (nama.isEmpty() || harga == null || kuota == null || kuota <= 0) {
                return toast("Lengkapi nama, harga (boleh 0), dan kuota (minimal 1) di setiap jenis tiket.")
            }
            tickets += Triple(nama, harga, kuota)
        }

        val btnDraft = findViewById<View>(R.id.btnSimpanDraf)
        val btnPublish = findViewById<View>(R.id.btnTerbitkan)
        btnDraft.isEnabled = false
        btnPublish.isEnabled = false

        val eventTime = pickedTime ?: LocalTime.of(19, 0)
        val startsAtIso = pickedDate!!.atTime(eventTime).atZone(java.time.ZoneId.of("Asia/Jakarta")).toOffsetDateTime().toString()

        Executors.newSingleThreadExecutor().execute {
            try {
                if (SessionCoordinator.check(applicationContext) != SessionCheckResult.Ready) {
                    runOnUiThread {
                        btnDraft.isEnabled = true
                        btnPublish.isEnabled = true
                        toast("Sesi berakhir. Silakan login kembali.")
                    }
                    return@execute
                }

                val eoRepo = EoEventRepository()
                val uploadedPosterUrl = eoRepo.uploadEventPoster(applicationContext, pickedPosterUri!!)

                eoRepo.createEventWithTickets(
                    judul = judul,
                    kategori = kategori,
                    startsAtIso = startsAtIso,
                    kota = kota,
                    venue = venue,
                    deskripsi = if (deskripsi.isNotBlank()) deskripsi else if (judul.contains(" ")) judul else "Acara $judul di $kota",
                    publish = publish,
                    posterKey = uploadedPosterUrl,
                    tickets = tickets,
                    lat = pickedLat,
                    lon = pickedLon
                )

                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    val statusText = if (publish) "diterbitkan" else "disimpan sebagai draf"
                    toast("Acara \"$judul\" berhasil $statusText!")
                    finish()
                }
            } catch (e: Exception) {
                Log.e("ATIK_DEBUG", "[EoEventFormActivity] Gagal membuat acara / tiket", e)
                val errorMsg = e.message ?: "Gagal menyimpan acara."
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    btnDraft.isEnabled = true
                    btnPublish.isEnabled = true
                    toast(errorMsg)
                }
            }
        }
    }

    private fun text(id: Int) = findViewById<TextInputEditText>(id).text.toString().trim()
    private fun fail(id: Int, message: String) {
        findViewById<TextInputEditText>(id).apply { error = message; requestFocus() }
    }
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}

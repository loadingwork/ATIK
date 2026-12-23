package com.kelompok7.atik.eo

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.ImageViewCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.kelompok7.atik.R
import com.kelompok7.atik.auth.AccountActivity
import com.kelompok7.atik.auth.data.SessionCheckResult
import com.kelompok7.atik.auth.data.SessionCoordinator
import org.json.JSONObject
import java.util.concurrent.Executors

/** Panel EO: Dashboard, Acara, Check-in, Pesanan. */
class EoHomeActivity : AppCompatActivity() {

    private data class EoEvent(
        val title: String, val meta: String, val status: String,
        val sold: Int, val quota: Int, val poster: String
    )

    private var realEvents: List<EoEventModel>? = null
    private var dashStats: EoDashboardStats? = null
    private var realOrders: List<EoOrderModel>? = null
    private var isLoading = false
    private var loadError: String? = null

    private val eventRepository = EoEventRepository()
    private val eoOpsRepository = EoOpsRepository()
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private val qrLauncher = registerForActivityResult(ScanContract()) { result ->
        if (result.contents != null) {
            val scannedCode = result.contents.trim()
            val cleanCode = scannedCode.removePrefix("ATIK-QR:").trim()
            processCheckinTicket(cleanCode)
        }
    }

    private fun startQrScanner() {
        val options = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt("Arahkan kamera ke QR Code Tiket ATIK")
            setCameraId(0)
            setBeepEnabled(true)
            setBarcodeImageEnabled(false)
            setOrientationLocked(true)
        }
        qrLauncher.launch(options)
    }

    private lateinit var sections: List<View>
    private val titles = listOf("Dashboard", "Acara", "Check-in", "Pesanan")

    private lateinit var navIcons: List<ImageView>
    private lateinit var navLabels: List<TextView>

    private val activeColor by lazy { getColor(R.color.atik_blue) }
    private val inactiveColor by lazy { getColor(R.color.atik_gray) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EoAccessGuard.checkAndGuard(this)
        enableEdgeToEdge()
        setContentView(R.layout.activity_eo_home)
        applyInsets()

        sections = listOf(
            findViewById(R.id.secDashboard),
            findViewById(R.id.secAcara),
            findViewById(R.id.secCheckin),
            findViewById(R.id.secPesanan)
        )
        navIcons = listOf(
            findViewById(R.id.icoDashboard), findViewById(R.id.icoAcara),
            findViewById(R.id.icoCheckin), findViewById(R.id.icoPesanan),
            findViewById(R.id.icoProfil)
        )
        navLabels = listOf(
            findViewById(R.id.lblDashboard), findViewById(R.id.lblAcara),
            findViewById(R.id.lblCheckin), findViewById(R.id.lblPesanan),
            findViewById(R.id.lblProfil)
        )

        findViewById<View>(R.id.navDashboard).setOnClickListener { select(0) }
        findViewById<View>(R.id.navAcara).setOnClickListener { select(1) }
        findViewById<View>(R.id.navCheckin).setOnClickListener { select(2) }
        findViewById<View>(R.id.navPesanan).setOnClickListener { select(3) }
        findViewById<View>(R.id.navProfil).setOnClickListener {
            startActivity(Intent(this, AccountActivity::class.java))
        }

        bindDashboard()
        bindAcara()
        bindCheckin()
        bindPesanan()

        findViewById<View>(R.id.btnQuickBuatAcara)?.setOnClickListener {
            startActivity(Intent(this, EoEventFormActivity::class.java))
        }
        findViewById<View>(R.id.btnQuickScanQr)?.setOnClickListener {
            select(2)
            startQrScanner()
        }
        findViewById<View>(R.id.btnQuickPencairan)?.setOnClickListener {
            startActivity(Intent(this, EoPayoutActivity::class.java))
        }
        findViewById<View>(R.id.btnQuickVoucher)?.setOnClickListener {
            startActivity(Intent(this, EoVoucherActivity::class.java))
        }
        findViewById<View>(R.id.btnDashLihatAcara)?.setOnClickListener { select(1) }
        findViewById<View>(R.id.btnDashLihatPesanan)?.setOnClickListener { select(3) }

        select(intent.getIntExtra("tab", 0).coerceIn(0, 3))
    }

    override fun onResume() {
        super.onResume()
        EoAccessGuard.checkAndGuard(this) {
            if (!isLoading) {
                loadRealEvents()
            }
        }
    }

    override fun onDestroy() {
        ioExecutor.shutdown()
        super.onDestroy()
    }

    private fun loadRealEvents() {
        if (isLoading) return
        isLoading = true
        loadError = null

        bindDashboard()
        bindAcara()

        ioExecutor.execute {
            try {
                if (SessionCoordinator.check(applicationContext) != SessionCheckResult.Ready) {
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        isLoading = false
                        loadError = "Sesi tidak valid. Silakan masuk kembali."
                        bindDashboard()
                        bindAcara()
                    }
                    return@execute
                }

                val rows = eventRepository.listEvents()
                val stats = runCatching { eoOpsRepository.dashboardSummary() }.getOrNull()
                val orders = runCatching { eoOpsRepository.listEoOrders() }.getOrNull()

                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    isLoading = false
                    loadError = null
                    realEvents = rows
                    dashStats = stats
                    realOrders = orders
                    bindDashboard()
                    bindAcara()
                    bindPesanan()
                }
            } catch (e: Exception) {
                val msg = e.message ?: "Gagal memuat data acara."
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    isLoading = false
                    loadError = msg
                    bindDashboard()
                    bindAcara()
                }
            }
        }
    }

    private fun select(index: Int) {
        sections.forEachIndexed { i, v -> v.visibility = if (i == index) View.VISIBLE else View.GONE }
        findViewById<TextView>(R.id.tvEoTitle).text = titles[index]
        navIcons.forEachIndexed { i, icon ->
            val active = i == index
            val color = if (active) activeColor else inactiveColor
            icon.setColorFilter(if (i == 2) Color.WHITE else color)
            navLabels[i].setTextColor(color)
            navLabels[i].paint.isFakeBoldText = active
        }
    }

    // ---------------- Dashboard ----------------
    private fun bindDashboard() {
        val activeValue = when {
            isLoading || loadError != null -> "——"
            realEvents != null -> realEvents!!.count { it.status == "published" }.toString()
            dashStats != null -> dashStats!!.activeEventsCount.toString()
            else -> "——"
        }
        val soldValue = when {
            isLoading || loadError != null -> "——"
            dashStats != null -> dashStats!!.totalTicketsSold.toString()
            else -> "0"
        }
        val revValue = when {
            isLoading || loadError != null -> "——"
            dashStats != null -> dashStats!!.totalRevenueFormatted
            else -> "Rp0"
        }
        val checkinValue = when {
            isLoading || loadError != null -> "——"
            dashStats != null -> dashStats!!.todayCheckinsCount.toString()
            else -> "0"
        }

        setStat(R.id.statAcara, "Acara aktif", activeValue)
        setStat(R.id.statTiket, "Tiket terjual", soldValue)
        setStat(R.id.statPendapatan, "Pendapatan", revValue)
        setStat(R.id.statCheckin, "Check-in", checkinValue)

        bindSalesChart()

        val dashContainer = findViewById<LinearLayout>(R.id.llDashAcara)
        dashContainer.removeAllViews()

        when {
            isLoading -> {
                dashContainer.addView(TextView(this).apply {
                    text = "Memuat acara..."
                    textSize = 13f
                    setTextColor(inactiveColor)
                    setPadding(0, dp(8), 0, dp(8))
                })
            }
            loadError != null -> {
                dashContainer.addView(TextView(this).apply {
                    text = loadError
                    textSize = 13f
                    setTextColor(Color.RED)
                    setPadding(0, dp(4), 0, dp(4))
                })
                dashContainer.addView(MaterialButton(this).apply {
                    text = "Coba lagi"
                    isAllCaps = false
                    setOnClickListener { loadRealEvents() }
                })
            }
            realEvents != null -> {
                val list = realEvents!!.map {
                    EoEvent(
                        title = it.title,
                        meta = "${it.startsAt.take(10)} · ${it.city}",
                        status = if (it.status == "published") "Aktif" else "Draf",
                        sold = it.sold,
                        quota = it.quota,
                        poster = it.posterKey
                    )
                }
                if (list.isEmpty()) {
                    dashContainer.addView(TextView(this).apply {
                        text = "Belum ada acara."
                        textSize = 13f
                        setTextColor(inactiveColor)
                        setPadding(0, dp(8), 0, dp(8))
                    })
                } else {
                    fillEvents(dashContainer, list.take(2))
                }
            }
        }

        val dashOrders = findViewById<LinearLayout>(R.id.llDashPesanan)
        dashOrders.removeAllViews()
        val orders = realOrders
        when {
            isLoading -> dashOrders.addView(infoText("Memuat pesanan..."))
            orders.isNullOrEmpty() -> dashOrders.addView(infoText("Belum ada pesanan masuk."))
            else -> fillOrders(dashOrders, orders.take(3))
        }
    }

    private fun bindSalesChart() {
        val chart = findViewById<LinearLayout>(R.id.llDashChart) ?: return
        chart.removeAllViews()
        val orders = realOrders.orEmpty()
        if (orders.isEmpty()) {
            chart.addView(infoText("Diagram penjualan akan tampil otomatis setelah ada pesanan masuk."))
            return
        }

        val paidCount = orders.count { it.status == "Lunas" }
        val pendingCount = orders.count { it.status == "Menunggu" }
        val canceledCount = orders.count { it.status == "Dibatalkan" }
        val maxVal = maxOf(1, paidCount, pendingCount, canceledCount, orders.size)

        fun addBarRow(label: String, count: Int, barColor: Int) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(4), 0, dp(6))
            }
            val top = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            top.addView(TextView(this).apply {
                text = label
                textSize = 13f
                setTextColor(getColor(R.color.atik_navy))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            top.addView(TextView(this).apply {
                text = "$count pesanan"
                textSize = 13f
                setTextColor(barColor)
                setTypeface(null, android.graphics.Typeface.BOLD)
            })
            row.addView(top)

            val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = maxVal
                progress = count
                progressTintList = android.content.res.ColorStateList.valueOf(barColor)
                progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#EDF1F7"))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(10)
                ).apply { topMargin = dp(4) }
            }
            row.addView(bar)
            chart.addView(row)
        }

        addBarRow("Lunas (Terjual)", paidCount, Color.parseColor("#1B7F4B"))
        addBarRow("Menunggu Pembayaran", pendingCount, Color.parseColor("#B76E00"))
        addBarRow("Dibatalkan / Kedaluwarsa", canceledCount, Color.parseColor("#C0392B"))
    }

    private fun setStat(id: Int, label: String, value: String) {
        val v = findViewById<View>(id)
        v.findViewById<TextView>(R.id.tvStatLabel).text = label
        v.findViewById<TextView>(R.id.tvStatValue).text = value
    }

    // ---------------- Acara ----------------
    private fun bindAcara() {
        val container = findViewById<LinearLayout>(R.id.llAcara)
        container.removeAllViews()

        findViewById<View>(R.id.btnTambahAcara).setOnClickListener {
            startActivity(Intent(this, EoEventFormActivity::class.java))
        }

        when {
            isLoading -> {
                container.addView(TextView(this).apply {
                    text = "Memuat daftar acara..."
                    textSize = 13f
                    setTextColor(inactiveColor)
                    setPadding(0, dp(8), 0, dp(8))
                })
            }
            loadError != null -> {
                container.addView(TextView(this).apply {
                    text = loadError
                    textSize = 13f
                    setTextColor(Color.RED)
                    setPadding(0, dp(4), 0, dp(4))
                })
                container.addView(MaterialButton(this).apply {
                    text = "Coba lagi"
                    isAllCaps = false
                    setOnClickListener { loadRealEvents() }
                })
            }
            realEvents != null -> {
                val list = realEvents!!.map {
                    EoEvent(
                        title = it.title,
                        meta = "${it.startsAt.take(10)} · ${it.city}",
                        status = if (it.status == "published") "Aktif" else "Draf",
                        sold = it.sold,
                        quota = it.quota,
                        poster = it.posterKey
                    )
                }
                if (list.isEmpty()) {
                    container.addView(TextView(this).apply {
                        text = "Belum ada acara. Tambahkan acara baru menggunakan tombol di atas."
                        textSize = 13f
                        setTextColor(inactiveColor)
                        setPadding(0, dp(8), 0, dp(8))
                    })
                } else {
                    fillEvents(container, list)
                }
            }
        }
    }

    private fun posterRes(key: String): Int = when (key) {
        "poster_senja" -> R.drawable.poster_senja
        "poster_ruang" -> R.drawable.poster_ruang
        "poster_design" -> R.drawable.poster_design
        else -> 0
    }

    private fun fillEvents(container: LinearLayout, list: List<EoEvent>) {
        list.forEach { e ->
            val v = layoutInflater.inflate(R.layout.item_eo_event, container, false)
            v.findViewById<TextView>(R.id.tvEoEventTitle).text = e.title
            v.findViewById<TextView>(R.id.tvEoEventMeta).text = e.meta
            styleChip(v.findViewById(R.id.tvEoEventStatus), e.status)

            val poster = v.findViewById<ImageView>(R.id.imgEoEventPoster)
            val res = posterRes(e.poster)
            if (e.poster.startsWith("http://") || e.poster.startsWith("https://")) {
                com.kelompok7.atik.PosterImageLoader.load(
                    imageView = poster,
                    posterUrl = e.poster,
                    fallbackRes = R.drawable.poster_senja,
                    widthDp = 72,
                    heightDp = 72
                )
            } else if (res != 0) {
                poster.setImageResource(res)
                poster.setPadding(0, 0, 0, 0)
                ImageViewCompat.setImageTintList(poster, null)
            }

            val soldView = v.findViewById<TextView>(R.id.tvEoEventSold)
            val bar = v.findViewById<ProgressBar>(R.id.pbEoEventSold)
            if (e.quota > 0) {
                soldView.text = "${e.sold} dari ${e.quota} tiket terjual"
                bar.max = e.quota
                bar.progress = e.sold
            } else {
                soldView.visibility = View.GONE
                bar.visibility = View.GONE
            }
            container.addView(v)
        }
    }

    // ---------------- Check-in ----------------
    private fun bindCheckin() {
        findViewById<View>(R.id.btnScan).setOnClickListener {
            startQrScanner()
        }
        findViewById<View>(R.id.btnVerifikasi).setOnClickListener {
            val code = findViewById<TextInputEditText>(R.id.etKodeTiket).text.toString().trim()
            val cleanCode = code.removePrefix("ATIK-QR:").trim()
            if (cleanCode.isEmpty()) {
                findViewById<TextInputEditText>(R.id.etKodeTiket).error = "Isi kode tiket."
            } else {
                processCheckinTicket(cleanCode)
            }
        }
        val container = findViewById<LinearLayout>(R.id.llCheckin)
        container.removeAllViews()
        container.addView(TextView(this).apply {
            text = "Belum tersedia"
            textSize = 13f
            setTextColor(inactiveColor)
            setPadding(0, dp(8), 0, dp(8))
        })
    }

    private fun processCheckinTicket(code: String) {
        val resultView = findViewById<TextView>(R.id.tvCheckinResult)
        resultView.visibility = View.VISIBLE
        resultView.text = "Memeriksa tiket #$code..."

        ioExecutor.execute {
            try {
                if (SessionCoordinator.check(applicationContext) != SessionCheckResult.Ready) {
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        resultView.text = "Sesi berakhir. Silakan login kembali."
                        Toast.makeText(this@EoHomeActivity, "Sesi berakhir. Silakan login kembali.", Toast.LENGTH_SHORT).show()
                    }
                    return@execute
                }

                val response = eoOpsRepository.checkinTicket(code)
                val isSuccess = response.isSuccessful
                val bodyText = response.body
                val statusCode = response.statusCode

                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    showCheckinResultDialog(code, isSuccess, statusCode, bodyText)
                }
            } catch (e: Exception) {
                val errorMsg = e.message ?: "Terjadi kesalahan koneksi saat memeriksa tiket."
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    resultView.text = "Gagal memproses tiket #$code: $errorMsg"
                    showCheckinResultDialog(code, false, 0, JSONObject().put("message", errorMsg).toString())
                }
            }
        }
    }

    private fun showCheckinResultDialog(
        code: String,
        isSuccess: Boolean,
        statusCode: Int,
        responseBody: String
    ) {
        val resultView = findViewById<TextView>(R.id.tvCheckinResult)
        val json = runCatching { JSONObject(responseBody) }.getOrDefault(JSONObject())

        val rawStatus = json.optString("status", "").lowercase()
        val buyerName = json.optString("buyer_name", json.optString("buyer", json.optString("holder", "-"))).ifBlank { "-" }
        val ticketName = json.optString("ticket_name", json.optString("ticket_type", json.optString("ticket", "-"))).ifBlank { "-" }
        val eventTitle = json.optString("event_title", json.optString("event", "-")).ifBlank { "-" }
        val serverMessage = json.optString("message", json.optString("error", ""))

        val (dialogTitle, statusLabel, isVal) = when {
            rawStatus == "already_used" || serverMessage.contains("sudah digunakan", ignoreCase = true) || serverMessage.contains("already used", ignoreCase = true) -> {
                Triple("Tiket Sudah Pernah Digunakan!", "SUDAH DIGUNAKAN", false)
            }
            rawStatus == "invalid_event" || serverMessage.contains("bukan acara", ignoreCase = true) || serverMessage.contains("tidak sesuai", ignoreCase = true) -> {
                Triple("Bukan Acara EO Ini!", "TIDAK SESUAI", false)
            }
            rawStatus == "not_found" || serverMessage.contains("tidak ditemukan", ignoreCase = true) -> {
                Triple("Tiket Tidak Ditemukan!", "TIDAK DITEMUKAN", false)
            }
            isSuccess && (rawStatus == "success" || rawStatus == "valid" || rawStatus.isBlank()) -> {
                Triple("Check-in Berhasil!", "VALID / SUKSES", true)
            }
            else -> {
                Triple("Check-in Gagal", "TIDAK VALID", false)
            }
        }

        val displayMsg = if (serverMessage.isNotBlank()) serverMessage else if (isVal) "Tiket valid dan check-in berhasil dicatat." else "Tiket tidak dapat dipergunakan (HTTP $statusCode)."
        resultView.text = "Kode Tiket: $code\nStatus: $statusLabel\nPesan: $displayMsg"

        val details = StringBuilder()
            .append("Kode Tiket: ").append(code).append("\n")
            .append("Status: ").append(statusLabel).append("\n")
            .append("Pemegang Tiket: ").append(buyerName).append("\n")
            .append("Jenis Tiket: ").append(ticketName).append("\n")
            .append("Acara: ").append(eventTitle).append("\n\n")
            .append(displayMsg)

        AlertDialog.Builder(this)
            .setTitle(dialogTitle)
            .setMessage(details.toString())
            .setPositiveButton("Scan Tiket Lain") { dialog, _ ->
                dialog.dismiss()
                startQrScanner()
            }
            .setNegativeButton("Tutup") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    // ---------------- Pesanan ----------------
    private fun bindPesanan() {
        val summaryView = findViewById<TextView>(R.id.tvPesananSummary)
        val container = findViewById<LinearLayout>(R.id.llPesanan)
        container.removeAllViews()

        val orders = realOrders
        when {
            isLoading -> {
                summaryView.text = "Memuat..."
                container.addView(infoText("Memuat daftar pesanan..."))
            }
            orders.isNullOrEmpty() -> {
                summaryView.text = "0 pesanan"
                container.addView(infoText("Belum ada pesanan masuk."))
            }
            else -> {
                val paidCount = orders.count { it.status == "Lunas" }
                summaryView.text = "${orders.size} pesanan ($paidCount lunas)"
                fillOrders(container, orders)
            }
        }
    }

    private fun fillOrders(container: LinearLayout, orders: List<EoOrderModel>) {
        orders.forEach { o ->
            val v = layoutInflater.inflate(R.layout.item_eo_order, container, false)
            v.findViewById<TextView>(R.id.tvOrderCode).text = "#${o.code}"
            styleChip(v.findViewById(R.id.tvOrderStatus), o.status)
            v.findViewById<TextView>(R.id.tvOrderEvent).text = o.eventTitle
            v.findViewById<TextView>(R.id.tvOrderTicket).text = o.ticketName
            v.findViewById<TextView>(R.id.tvOrderBuyer).text = o.buyerName
            v.findViewById<TextView>(R.id.tvOrderTotal).text = o.totalFormatted
            container.addView(v)
        }
    }

    private fun infoText(msg: String) = TextView(this).apply {
        text = msg
        textSize = 13f
        setTextColor(inactiveColor)
        setPadding(0, dp(8), 0, dp(8))
    }

    // ---------------- Util ----------------
    private fun styleChip(chip: TextView, status: String) {
        val (text, bg) = when (status) {
            "Aktif", "Lunas" -> Color.parseColor("#1B7F4B") to Color.parseColor("#E3F6EC")
            "Menunggu", "Draf" -> Color.parseColor("#B76E00") to Color.parseColor("#FFF1D6")
            "Dibatalkan" -> Color.parseColor("#C0392B") to Color.parseColor("#FDE8E6")
            else -> Color.parseColor("#4A5568") to Color.parseColor("#EDF1F7")
        }
        chip.text = status
        chip.setTextColor(text)
        chip.background.mutate().setTint(bg)
    }

    private fun applyInsets() {
        val header = findViewById<View>(R.id.eoHeader)
        val nav = findViewById<View>(R.id.eoNav)
        val headerTop = header.paddingTop
        val navBottom = nav.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.eoRoot)) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            header.updatePadding(top = headerTop + bars.top)
            nav.updatePadding(bottom = navBottom + bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(findViewById(R.id.eoRoot))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()
}

package com.kelompok7.atik.checkout

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.util.Patterns
import android.view.Gravity
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabsIntent
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.kelompok7.atik.BuildConfig
import com.kelompok7.atik.auth.data.SessionCheckResult
import com.kelompok7.atik.auth.data.SessionCoordinator
import java.io.IOException
import java.text.NumberFormat
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

class CheckoutActivity : AppCompatActivity() {

    private val repository = OrderRepository()
    private val executor = Executors.newSingleThreadExecutor()
    private val ui by lazy { CheckoutUi(this) }

    private val moneyFormat = NumberFormat.getCurrencyInstance(
        Locale.forLanguageTag("id-ID")
    ).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }

    private var busy = false

    private var requestId = ""
    private var orderId: String? = null
    private var currentOrder: OrderData? = null
    private var currentTicket: TicketData? = null

    private var buyerName = ""
    private var buyerEmail = ""
    private var buyerPhone = ""
    private var method = "bca_va"

    private lateinit var nameInput: EditText
    private lateinit var emailInput: EditText
    private lateinit var phoneInput: EditText

    private var backAction: () -> Unit = { finish() }

    private var openedMidtransTab = false
    private var pendingMidtransUrl: String? = null
    private var appliedVoucher: com.kelompok7.atik.AtikVoucher? = null

    private val eventId: Int
        get() = intent.getIntExtra("event_id", 0)

    private val ticketTypeId: Int
        get() = intent.getIntExtra("ticket_type_id", 0)

    private val quantity: Int
        get() = intent.getIntExtra("quantity", 1)

    private val eventTitle: String
        get() = intent.getStringExtra("event_title").orEmpty()

    private val ticketName: String
        get() = intent.getStringExtra("ticket_name").orEmpty()

    private val previewPrice: Long
        get() = intent.getIntExtra("unit_price", 0).toLong()

    private val savePdf = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val order = currentOrder
        val ticket = currentTicket

        if (uri != null && order != null && ticket != null) {
            runTask(
                label = "Menyimpan PDF…",
                task = {
                    repository.loadEticketContext(
                        orderId = order.id,
                        ticketId = ticket.id
                    )

                    writePdf(uri, order, ticket)
                },
                success = { success ->
                    if (success == true) {
                        showTicket(order, ticket)
                        Toast.makeText(
                            this,
                            "PDF tiket berhasil disimpan.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        Toast.makeText(
                            this,
                            "Gagal menyimpan PDF.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                retry = { showTicket(order, ticket) }
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        requestId = savedInstanceState?.getString("request_id")
            ?: intent.getStringExtra("request_id")
                    ?: UUID.randomUUID().toString()

        orderId = savedInstanceState?.getString("order_id")
        buyerName = savedInstanceState?.getString("buyer_name").orEmpty()
        buyerEmail = savedInstanceState?.getString("buyer_email").orEmpty()
        buyerPhone = savedInstanceState?.getString("buyer_phone").orEmpty()
        method = savedInstanceState?.getString("method") ?: "bca_va"
        pendingMidtransUrl = savedInstanceState?.getString("pending_midtrans_url")
        openedMidtransTab = savedInstanceState?.getBoolean("opened_midtrans_tab") ?: false

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (!busy) backAction()
                }
            }
        )

        val modeString = intent.getStringExtra(EXTRA_ENTRY_MODE)
        val isHistory = modeString == CheckoutEntryMode.ORDER_HISTORY.name || intent.getBooleanExtra("history", false)
        val isMyTickets = modeString == CheckoutEntryMode.MY_TICKETS.name

        when {
            orderId != null -> restoreOrder(orderId!!)
            isMyTickets -> showOrders(false)
            isHistory -> showOrders(true)
            ticketTypeId <= 0 || quantity <= 0 -> {
                if (modeString != null) {
                    showOrders(isHistory)
                } else {
                    page("Pilihan tidak tersedia") { finish() }
                    ui.body.addView(
                        ui.text("Kembali ke acara dan pilih tiket lagi.")
                    )
                    ui.action("Kembali") { finish() }
                }
            }
            else -> showBuyerForm()
        }
    }

    private fun page(title: String, back: () -> Unit) {
        backAction = back
        ui.page(title) { if (!busy) back() }
    }

    private fun showBuyerForm() {
        page("Data pemesan") { finish() }

        ui.body.addView(
            ui.steps(1)
        )

        ui.body.addView(
            ui.eventCard(eventTitle, "$ticketName • $quantity tiket")
        )

        nameInput = field(
            "Nama lengkap",
            buyerName,
            android.text.InputType.TYPE_CLASS_TEXT or
                    android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS
        )

        emailInput = field(
            "Email",
            buyerEmail,
            android.text.InputType.TYPE_CLASS_TEXT or
                    android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        )

        phoneInput = field(
            "WhatsApp (opsional)",
            buyerPhone,
            android.text.InputType.TYPE_CLASS_PHONE
        )

        ui.body.addView(
            ui.notice(
                "Satu pemesan, QR berbeda untuk setiap tiket",
                "Setiap tiket memiliki kode dan QR yang berbeda."
            )
        )

        ui.action("Tinjau pesanan") {
            buyerName = nameInput.text.toString().trim()
            buyerEmail = emailInput.text.toString().trim()
            buyerPhone = phoneInput.text.toString().trim()

            nameInput.error = null
            emailInput.error = null
            phoneInput.error = null

            when {
                buyerName.length !in 2..150 -> {
                    nameInput.error = "Isi nama lengkap 2–150 karakter."
                    nameInput.requestFocus()
                }

                !Patterns.EMAIL_ADDRESS.matcher(buyerEmail).matches() -> {
                    emailInput.error = "Isi email yang valid."
                    emailInput.requestFocus()
                }

                buyerPhone.length > 30 -> {
                    phoneInput.error = "Nomor terlalu panjang."
                }

                else -> {
                    val manager = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                    manager.hideSoftInputFromWindow(nameInput.windowToken, 0)
                    showPreview()
                }
            }
        }
    }

    private fun field(
        title: String,
        value: String,
        type: Int
    ): EditText {
        return ui.field(title, value, type)
    }

    private fun showPreview() {
        page("Konfirmasi pesanan") { showBuyerForm() }
        ui.body.addView(ui.steps(2))

        val subtotal = previewPrice * quantity
        val feePerTicket = if (previewPrice == 0L) {
            0L
        } else {
            3000L + (previewPrice * 3L + 99L) / 100L
        }
        val feeTotal = feePerTicket * quantity
        val discount = appliedVoucher?.let { v ->
            if (subtotal >= v.minPurchase) minOf(v.discountAmount, subtotal) else 0L
        } ?: 0L
        val total = (subtotal + feeTotal - discount).coerceAtLeast(if (previewPrice == 0L) 0L else 1000L)

        ui.body.addView(
            ui.eventCard(eventTitle, "$ticketName × $quantity")
        )

        ui.body.addView(ui.card("Data pemesan", buyerName, buyerEmail).apply {
            addView(ui.button("Ubah data", false) { showBuyerForm() })
        })

        // Form input kode voucher opsional
        val voucherCard = ui.card(
            "Kode Voucher (opsional)",
            if (appliedVoucher != null) "Dipakai: ${appliedVoucher!!.code} (-${money(discount)})"
            else "Masukkan kode voucher dari penyelenggara acara."
        )
        val voucherInput = android.widget.EditText(this).apply {
            hint = "Contoh: SENJA20"
            setText(appliedVoucher?.code.orEmpty())
            isSingleLine = true
            textSize = 14f
            setTextColor(ui.navy)
        }
        voucherCard.addView(voucherInput)
        voucherCard.addView(
            ui.button(if (appliedVoucher != null) "Ganti / Pakai Ulang Voucher" else "Terapkan Voucher", false) {
                val code = voucherInput.text.toString().trim().uppercase()
                if (code.isBlank()) {
                    appliedVoucher = null
                    showPreview()
                    return@button
                }
                runTask(
                    label = "Memeriksa voucher…",
                    task = {
                        com.kelompok7.atik.VoucherRepository.validateVoucherForEvent(
                            context = applicationContext,
                            rawCode = code,
                            eventId = eventId,
                            subtotal = subtotal
                        )
                    },
                    success = { valid ->
                        appliedVoucher = valid
                        Toast.makeText(this, "Voucher ${valid.code} diterapkan (-${money(minOf(valid.discountAmount, subtotal))})!", Toast.LENGTH_SHORT).show()
                        showPreview()
                    },
                    retry = { showPreview() }
                )
            }
        )
        if (appliedVoucher != null) {
            voucherCard.addView(ui.button("Hapus Voucher", false) {
                appliedVoucher = null
                showPreview()
            })
        }
        ui.body.addView(voucherCard)

        ui.body.addView(
            ui.costs(money(subtotal), money(feeTotal), money(total))
        )

        ui.body.addView(
            ui.notice(
                "Ketentuan pemesanan",
                "Biaya layanan dihitung per tiket. Pembayaran diproses dengan aman via Midtrans."
            )
        )

        val termsBox = CheckBox(this).apply {
            text = "Saya menyetujui pemesanan, batas pembayaran, " +
                    "dan ketentuan tiket ATIK."
            isChecked = false
            textSize = 13.5f
            setTextColor(ui.navy)
            setPadding(ui.dp(8), ui.dp(12), ui.dp(8), ui.dp(12))
        }

        ui.body.addView(termsBox)

        val payButton = ui.action("Lanjut ke Pembayaran Midtrans") {
            if (!termsBox.isChecked) {
                Toast.makeText(
                    this,
                    "Setujui ketentuan pemesanan terlebih dahulu.",
                    Toast.LENGTH_SHORT
                ).show()
                return@action
            }

            createMidtransTransaction()
        }

        payButton.isEnabled = false

        termsBox.setOnCheckedChangeListener { _, isChecked ->
            payButton.isEnabled = isChecked
        }
    }

    private fun createMidtransTransaction() {
        if (eventId <= 0) {
            Toast.makeText(
                this,
                "ID acara tidak valid. Silakan pilih tiket ulang dari halaman detail acara.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        runTask(
            label = "Menyiapkan pembayaran Midtrans…",
            task = {
                repository.createMidtransCheckout(
                    eventId = eventId,
                    ticketTypeId = ticketTypeId,
                    quantity = quantity,
                    name = buyerName,
                    email = buyerEmail,
                    phone = buyerPhone,
                    voucherCode = appliedVoucher?.code
                )
            },
            success = { response ->
                orderId = response.orderId
                pendingMidtransUrl = response.redirectUrl
                savePendingPaymentUrl(response.orderId, response.redirectUrl)
                launchMidtransPayment(response.redirectUrl)
            },
            retry = { createMidtransTransaction() }
        )
    }

    private fun launchMidtransPayment(url: String) {
        openedMidtransTab = true
        val uri = Uri.parse(url)
        val opened = runCatching {
            val customTabsIntent = CustomTabsIntent.Builder().build()
            customTabsIntent.launchUrl(this, uri)
            true
        }.getOrElse {
            runCatching {
                startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri))
                true
            }.getOrDefault(false)
        }
        if (!opened) {
            openedMidtransTab = false
            Toast.makeText(this, "Tidak ada browser untuk membuka halaman pembayaran.", Toast.LENGTH_LONG).show()
        }
    }

    private fun savePendingPaymentUrl(orderId: String, url: String) {
        getSharedPreferences("atik_pending_payments", MODE_PRIVATE)
            .edit().putString(orderId, url).apply()
    }

    private fun getPendingPaymentUrl(orderId: String): String? {
        return getSharedPreferences("atik_pending_payments", MODE_PRIVATE)
            .getString(orderId, null)
    }

    private fun clearPendingPaymentUrl(orderId: String) {
        getSharedPreferences("atik_pending_payments", MODE_PRIVATE)
            .edit().remove(orderId).apply()
    }

    override fun onResume() {
        super.onResume()
        val currentId = orderId
        if (currentId != null && openedMidtransTab) {
            openedMidtransTab = false
            checkOrderStatusAfterPayment(currentId)
        }
    }

    private fun checkOrderStatusAfterPayment(id: String) {
        runTask(
            label = "Memeriksa status pembayaran…",
            task = { repository.get(id) },
            success = { order ->
                currentOrder = order
                remember(order)
                when {
                    order.status == "paid" -> {
                        clearPendingPaymentUrl(order.id)
                        loadTickets(order)
                    }
                    order.status == "canceled" -> {
                        clearPendingPaymentUrl(order.id)
                        page("Pesanan Dibatalkan") { finish() }
                        ui.body.addView(ui.statusHero("Pesanan Dibatalkan", "Pesanan ini telah dibatalkan.", false))
                        ui.action("Kembali ke Beranda") { finish() }
                    }
                    order.status == "expired" || isExpired(order) -> {
                        clearPendingPaymentUrl(order.id)
                        page("Pesanan Kedaluwarsa") { finish() }
                        ui.body.addView(ui.statusHero("Batas Waktu Habis", "Waktu pembayaran untuk pesanan ini telah habis.", false))
                        ui.action("Kembali ke Beranda") { finish() }
                    }
                    order.status == "denied" || order.status == "failed" -> {
                        clearPendingPaymentUrl(order.id)
                        page("Pembayaran Gagal") { finish() }
                        ui.body.addView(ui.statusHero("Pembayaran Gagal", "Transaksi ditolak atau tidak dapat diproses.", false))
                        ui.action("Kembali ke Beranda") { finish() }
                    }
                    else -> {
                        showPendingMidtransPage(order)
                    }
                }
            },
            retry = { checkOrderStatusAfterPayment(id) }
        )
    }

    private fun showPendingMidtransPage(order: OrderData) {
        page("Status Pembayaran") { finish() }

        ui.body.addView(ui.statusHero("Menunggu Pembayaran", "Selesaikan pembayaran di halaman Midtrans Snap.", false))
        ui.body.addView(ui.card("Detail Pesanan", order.eventTitle, moneyFormat.format(order.total)))

        val url = pendingMidtransUrl ?: getPendingPaymentUrl(order.id)
        if (!url.isNullOrBlank()) {
            ui.action("Buka Halaman Midtrans Snap") {
                launchMidtransPayment(url)
            }
        } else if (BuildConfig.DEBUG) {
            ui.action("Lanjutkan Pembayaran (Simulasi Debug)") {
                showMethods(order)
            }
        } else {
            ui.body.addView(
                ui.notice(
                    "Tautan pembayaran tidak tersimpan",
                    "Tautan Midtrans Snap tidak ditemukan di perangkat ini. Tekan Cek Status Pembayaran untuk memperbarui status, atau buat pesanan baru."
                )
            )
        }

        ui.action("Cek Status Pembayaran", false) {
            checkOrderStatusAfterPayment(order.id)
        }
    }

    private fun showMethods(order: OrderData) {
        page("Metode pembayaran") {
            if (order.status == "pending") {
                showInstructions(order)
            } else {
                finish()
            }
        }

        ui.body.addView(ui.steps(3))
        ui.body.addView(ui.statusHero("Menunggu pembayaran", "Pilih metode pembayaran simulasi di bawah ini.", false))

        simulationNotice()

        ui.body.addView(ui.card("Total tagihan", eventTitle, moneyFormat.format(order.total)))

        ui.body.addView(ui.text("Pilih metode pembayaran simulasi.", 12).apply {
            setTextColor(ui.gray)
            setPadding(0, ui.dp(8), 0, ui.dp(8))
        })

        val methodsLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val radios = mutableListOf<android.widget.RadioButton>()

        paymentMethods.forEach { (key, title) ->
            val radio = android.widget.RadioButton(this).apply {
                text = title
                isChecked = key == method
                textSize = 15f
                setTextColor(ui.navy)
                setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12))
                setOnClickListener {
                    method = key
                    radios.forEach { other -> if (other !== this) other.isChecked = false }
                }
            }
            radios.add(radio)
            methodsLayout.addView(radio)
        }

        ui.body.addView(methodsLayout)

        ui.action("Lanjut ke instruksi") {
            finishOrder(order, "pay")
        }
    }

    private fun finishOrder(order: OrderData, action: String) {
        runTask(
            label = "Memproses pembayaran…",
            task = { repository.finish(order.id, action, method) },
            success = { updated ->
                currentOrder = updated

                if (updated.status == "paid") {
                    showOrderDetail(updated)
                } else if (updated.status == "canceled") {
                    page("Pesanan dibatalkan") { finish() }
                    ui.body.addView(ui.text("Pesanan telah dibatalkan."))
                    ui.action("Kembali ke beranda") { finish() }
                } else {
                    showInstructions(updated)
                }
            },
            retry = { finishOrder(order, action) }
        )
    }

    private fun showInstructions(order: OrderData) {
        page("Instruksi pembayaran") { showOrders(false) }

        ui.body.addView(ui.statusHero("Instruksi pembayaran", "Selesaikan pembayaran simulasi untuk menerbitkan e-tiket.", false))

        simulationNotice()

        ui.body.addView(ui.card("Nomor pesanan", order.id))
        ui.body.addView(ui.card("Total tagihan", moneyFormat.format(order.total)))

        val methodName = paymentMethods.first { it.first == method }.second

        ui.body.addView(ui.card("Metode", methodName, "Silakan selesaikan simulasi pembayaran."))

        ui.body.addView(ui.text("Kode simulasi", 12).apply { setTextColor(ui.gray) })
        ui.body.addView(ui.text("SIMULASI-${order.id.take(8).uppercase()}", 20, true).apply {
            setTextColor(ui.blue)
        })

        ui.action("Simulasikan pembayaran berhasil") { finishOrder(order, "success") }
        ui.action("Lihat pesanan", false) { showOrders(false) }
    }

    private fun showOrderDetail(order: OrderData) {
        currentOrder = order
        page("Detail Pesanan") { showOrders(true) }

        val isPaid = order.status == "paid"
        val (bannerTitle, bannerDesc) = when {
            isPaid -> "Pembayaran Berhasil" to "Pesanan kamu telah dibayar dan tiket sudah tersedia untuk digunakan."
            order.status == "canceled" -> "Pesanan Dibatalkan" to "Pesanan ini telah dibatalkan."
            order.status == "expired" || isExpired(order) -> "Pesanan Kedaluwarsa" to "Batas waktu pembayaran untuk pesanan ini telah habis."
            order.status == "denied" || order.status == "failed" -> "Pembayaran Ditolak" to "Transaksi pembayaran tidak dapat diproses."
            else -> "Menunggu Pembayaran" to "Selesaikan pembayaran sesuai instruksi di bawah."
        }

        ui.body.addView(ui.statusHero(bannerTitle, bannerDesc, isPaid))

        // Ringkasan Acara Card
        ui.body.addView(ui.card(
            order.eventTitle,
            order.ticketName,
            "Kode Pesanan: ${order.id.take(18)}"
        ))

        // Informasi Pemesan Card (hanya dari data server)
        val contactPhone = if (order.buyerPhone.isNotBlank()) order.buyerPhone else "Tidak tersedia"
        ui.body.addView(ui.card(
            "Informasi Pemesan",
            "Nama: ${order.buyerName}",
            "Email: ${order.buyerEmail}",
            "WhatsApp: $contactPhone"
        ))

        // Detail Pembayaran Card (hanya dari data server, tanpa default BCA)
        val displayMethod = if (order.paymentMethod.isNotBlank()) order.paymentMethod else "Tidak tersedia"
        val statusLabel = when (order.status) {
            "paid" -> "Lunas"
            "pending" -> "Menunggu Pembayaran"
            "canceled" -> "Dibatalkan"
            "expired" -> "Kedaluwarsa"
            "denied", "failed" -> "Ditolak / Gagal"
            else -> order.status
        }

        ui.body.addView(ui.card(
            "Detail Pembayaran",
            "Metode: $displayMethod",
            "Status: $statusLabel"
        ))

        // Rincian biaya menggunakan snapshot pesanan dari server.
        val fee = order.fee
        val subtotal = order.subtotal
        ui.body.addView(ui.costs(
            money(subtotal),
            money(fee),
            money(order.total)
        ))

        // Action Buttons
        val savedSnapUrl = getPendingPaymentUrl(order.id)
        if (isPaid) {
            ui.action("Lihat Tiket") { loadTickets(order) }
        } else if (order.status == "pending" && !isExpired(order)) {
            if (!savedSnapUrl.isNullOrBlank()) {
                ui.action("Lanjutkan Pembayaran (Midtrans Snap)") {
                    launchMidtransPayment(savedSnapUrl)
                }
            } else if (BuildConfig.DEBUG) {
                ui.action("Lanjutkan Pembayaran (Simulasi Debug)") { showMethods(order) }
            }
            ui.action("Cek Status Pembayaran", false) {
                checkOrderStatusAfterPayment(order.id)
            }
            ui.action("Batalkan Pesanan", false) {
                AlertDialog.Builder(this)
                    .setTitle("Batalkan Pesanan")
                    .setMessage("Yakin ingin membatalkan pesanan ini? Kuota tiket akan dilepaskan.")
                    .setPositiveButton("Ya, Batalkan") { _, _ ->
                        finishOrder(order, "cancel")
                    }
                    .setNegativeButton("Tidak", null)
                    .show()
            }
        }
    }

    private fun showOrders(isHistory: Boolean, filterStatus: String = "Semua") {
        runTask(
            label = if (isHistory) "Memuat riwayat pesanan…" else "Memuat tiket aktif…",
            task = { repository.listOrders() },
            success = { allOrders ->
                page(if (isHistory) "Riwayat Pesanan" else "Tiket Saya") { finish() }

                if (isHistory) {
                    val filters = listOf("Semua", "Lunas", "Menunggu", "Dibatalkan")
                    val filterScroll = android.widget.HorizontalScrollView(this).apply {
                        isHorizontalScrollBarEnabled = false
                    }
                    val chipGroup = com.google.android.material.chip.ChipGroup(this).apply {
                        isSingleSelection = true
                    }
                    filters.forEach { f ->
                        chipGroup.addView(com.google.android.material.chip.Chip(this).apply {
                            text = f
                            isCheckable = true
                            isChecked = f == filterStatus
                            setOnClickListener { showOrders(isHistory = true, filterStatus = f) }
                        })
                    }
                    filterScroll.addView(chipGroup)
                    ui.body.addView(filterScroll)
                }

                val orders = if (!isHistory) {
                    allOrders.filter { it.status == "paid" }
                } else {
                    when (filterStatus) {
                        "Lunas" -> allOrders.filter { it.status == "paid" }
                        "Menunggu" -> allOrders.filter { it.status == "pending" && !isExpired(it) }
                        "Dibatalkan" -> allOrders.filter { it.status == "canceled" || it.status == "denied" || it.status == "expired" || isExpired(it) }
                        else -> allOrders
                    }
                }

                if (orders.isEmpty()) {
                    ui.body.addView(
                        ui.text(if (isHistory) "Belum ada pesanan pada kategori $filterStatus." else "Belum ada tiket aktif.")
                    )
                }

                orders.forEach { order ->
                    val statusLabel = when {
                        order.status == "paid" -> if (isHistory) "Lunas" else "Tiket tersedia"
                        isExpired(order) -> "Kedaluwarsa"
                        order.status == "canceled" -> "Dibatalkan"
                        else -> "Menunggu"
                    }

                    val card = ui.card(
                        order.eventTitle,
                        "${order.ticketName} • ${order.quantity} tiket",
                        "Status: $statusLabel"
                    )

                    card.addView(
                        ui.button(
                            if (isHistory) {
                                "Lihat detail >"
                            } else {
                                "Buka tiket"
                            }
                        ) {
                            if (isHistory) {
                                restoreOrder(order.id) // Opens showOrderDetail!
                            } else {
                                loadTickets(order) // Opens E-Tiket directly!
                            }
                        }
                    )

                    ui.body.addView(card)
                }

                ui.action("Muat ulang", false) { showOrders(isHistory) }
            },
            retry = { showOrders(isHistory) }
        )
    }

    private fun restoreOrder(id: String) {
        runTask(
            label = "Memuat pesanan…",
            task = { repository.get(id) },
            success = { order ->
                remember(order)
                showOrderDetail(order)
            },
            retry = { restoreOrder(id) }
        )
    }

    private fun loadTickets(order: OrderData) {
        runTask(
            label = "Memuat tiket…",
            task = { repository.tickets(order.id) },
            success = { tickets ->
                page("E-Tiket") { showOrders(false) }

                ui.body.addView(
                    ui.eventCard(order.eventTitle, "${order.ticketName} • ${order.quantity} tiket")
                )

                if (tickets.isEmpty()) {
                    ui.body.addView(
                        ui.text("Tiket belum ditemukan. Coba muat ulang.")
                    )
                } else {
                    tickets.forEach { ticket ->
                        currentTicket = ticket
                        ui.body.addView(ui.panel().apply {
                            addView(ui.text("Tiket ${ticket.number} dari ${order.quantity}", 13, true).apply {
                                setTextColor(ui.blue)
                            })

                            val qrImage = ImageView(this@CheckoutActivity).apply {
                                setImageBitmap(qrBitmap(ticket.code))
                                tag = "qr_${ticket.id}"
                                setPadding(0, dp(12), 0, dp(12))
                            }
                            addView(qrImage)

                            val statusText = if (ticket.status == "unused") "Belum digunakan" else "Sudah digunakan"
                            addView(ui.text(statusText, 12, true).apply {
                                setTextColor(if (ticket.status == "unused") ui.green else ui.gray)
                                background = ui.rounded(ui.soft, 8, ui.soft)
                                setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4))
                            })

                            addView(ui.text("Pemegang Tiket: ${order.buyerName}", 13).apply {
                                setPadding(0, dp(6), 0, 0)
                            })
                            addView(ui.text("Kode Pesanan: ${order.id.take(8)}", 12).apply {
                                setTextColor(ui.gray)
                            })
                            addView(ui.text("Kode Unik: ${ticket.code}", 12).apply {
                                setTextColor(ui.gray)
                            })

                            addView(ui.button("Unduh PDF Tiket #${ticket.number}") {
                                currentOrder = order
                                currentTicket = ticket
                                savePdf.launch("ATIK-Tiket-${order.eventTitle.take(8)}-${ticket.number}-${ticket.id.take(4)}.pdf")
                            })
                        })
                    }

                    ui.body.addView(
                        ui.notice("Petunjuk Tiket", "Setiap tiket memiliki QR berbeda. Pastikan Anda menggunakan tiket yang sesuai saat masuk acara.")
                    )
                }

                ui.action("Kembali ke daftar tiket", false) { showOrders(false) }
            },
            retry = { loadTickets(order) }
        )
    }

    private fun showTicket(order: OrderData, ticket: TicketData) {
        currentTicket = ticket
        page("E-tiket") { showOrders(false) }

        ui.body.addView(
            ui.card(
                order.eventTitle,
                "${order.ticketName} • Tiket ${ticket.number} dari ${order.quantity}",
                "Pemesan: ${order.buyerName}"
            )
        )

        val qrImage = ImageView(this).apply {
            setImageBitmap(qrBitmap(ticket.code))
            tag = "qr_${ticket.id}"
            setPadding(0, dp(16), 0, dp(16))
        }

        ui.body.addView(qrImage)

        val ticketStatus = when (ticket.status) {
            "unused" -> "Tiket aktif • Belum digunakan"
            "used" -> "Sudah digunakan"
            else -> "Status: ${ticket.status}"
        }

        ui.body.addView(ui.text(ticketStatus, 13, true).apply {
            gravity = Gravity.CENTER
            setTextColor(if (ticket.status == "unused") ui.green else ui.gray)
            background = ui.rounded(ui.soft, 10, ui.soft)
            setPadding(ui.dp(8), ui.dp(10), ui.dp(8), ui.dp(10))
        })
        ui.body.addView(ticketCardNotice())

        ui.action("Unduh PDF") {
            savePdf.launch(
                "ATIK-Tiket-${order.eventTitle.take(10)}.pdf"
            )
        }

        ui.action("Tiket lainnya", false) { loadTickets(order) }
    }

    private fun ticketCardNotice(): android.view.View {
        return ui.notice("Ketentuan tiket",
            "Satu kali masuk. Tunjukkan QR Code tiket ini kepada petugas di pintu masuk acara.")
    }

    private fun remember(order: OrderData) {
        currentOrder = order
        orderId = order.id
        buyerName = order.buyerName
        buyerEmail = order.buyerEmail
    }

    private fun simulationNotice() {
        ui.body.addView(ui.notice("Pembayaran simulasi", "Tidak ada uang yang ditagihkan."))
    }

    private fun qrBitmap(code: String): Bitmap {
        val size = 512

        val matrix = QRCodeWriter().encode(
            code,
            BarcodeFormat.QR_CODE,
            size,
            size,
            mapOf(EncodeHintType.MARGIN to 4)
        )

        val pixels = IntArray(size * size) { index ->
            if (matrix[index % size, index / size]) {
                Color.BLACK
            } else {
                Color.WHITE
            }
        }

        return Bitmap.createBitmap(
            pixels, size, size, Bitmap.Config.ARGB_8888
        )
    }

    private fun writePdf(
        uri: android.net.Uri,
        order: OrderData,
        ticket: TicketData
    ): Boolean {
        val document = PdfDocument()

        return try {
            val page = document.startPage(
                PdfDocument.PageInfo.Builder(595, 842, 1).create()
            )

            val canvas = page.canvas
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(16, 42, 67)
                textSize = 16f
            }

            canvas.drawText("ATIK E-TIKET", 40f, 60f, paint)
            paint.textSize = 13f
            canvas.drawText("Acara: ${order.eventTitle}", 40f, 90f, paint)
            canvas.drawText("Tiket: ${order.ticketName}", 40f, 115f, paint)
            canvas.drawText("Nomor Tiket: ${ticket.number} / ${order.quantity}", 40f, 140f, paint)
            canvas.drawText("Pemesan: ${order.buyerName}", 40f, 165f, paint)
            canvas.drawText("Kode Unik: ${ticket.code}", 40f, 190f, paint)

            val qr = qrBitmap(ticket.code)
            canvas.drawBitmap(qr, null, Rect(40, 220, 240, 420), null)

            document.finishPage(page)
            contentResolver.openOutputStream(uri)?.use { stream ->
                document.writeTo(stream)
                true
            } ?: false
        } catch (_: IOException) {
            false
        } finally {
            document.close()
        }
    }

    private fun isExpired(order: OrderData): Boolean {
        return runCatching {
            val expiresAt = OffsetDateTime.parse(order.expiresAt)
            OffsetDateTime.now(ZoneId.of("Asia/Jakarta")).isAfter(expiresAt)
        }.getOrDefault(false)
    }

    private fun money(value: Long): String {
        return moneyFormat.format(value)
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density + 0.5f).toInt()
    }

    private fun <T> runTask(
        label: String,
        task: () -> T,
        success: (T) -> Unit,
        retry: () -> Unit
    ) {
        if (busy) return
        busy = true

        page(label) { finish() }
        ui.body.addView(ProgressBar(this))

        executor.execute {
            try {
                when (
                    val session = SessionCoordinator.check(
                        applicationContext
                    )
                ) {
                    SessionCheckResult.Ready -> Unit

                    SessionCheckResult.LoginRequired ->
                        error("Sesi berakhir. Kembali ke beranda untuk login.")

                    is SessionCheckResult.Retry ->
                        error(session.message)
                }

                val result = task()

                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        busy = false
                        success(result)
                    }
                }
            } catch (exception: Exception) {
                val message = when (exception) {
                    is IOException ->
                        "Koneksi atau akses file gagal. Periksa dan coba lagi."

                    is IllegalStateException ->
                        exception.message ?: "Permintaan belum berhasil."

                    else ->
                        "Data belum dapat diproses. Silakan coba lagi."
                }

                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        busy = false

                        page("Belum berhasil") { finish() }
                        ui.body.addView(ui.text(message))

                        ui.action("Coba lagi") { retry() }
                        ui.action("Kembali", false) { finish() }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::nameInput.isInitialized) {
            buyerName = nameInput.text.toString().trim()
            buyerEmail = emailInput.text.toString().trim()
            buyerPhone = phoneInput.text.toString().trim()
        }

        outState.putString("request_id", requestId)
        outState.putString("order_id", orderId)
        outState.putString("buyer_name", buyerName)
        outState.putString("buyer_email", buyerEmail)
        outState.putString("buyer_phone", buyerPhone)
        outState.putString("method", method)
        outState.putString("pending_midtrans_url", pendingMidtransUrl)
        outState.putBoolean("opened_midtrans_tab", openedMidtransTab)

        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_ENTRY_MODE = "atik.checkout.entry_mode"

        enum class CheckoutEntryMode {
            CHECKOUT,
            MY_TICKETS,
            ORDER_HISTORY
        }

        private val paymentMethods = listOf(
            "qris" to "QRIS",
            "bca_va" to "BCA Virtual Account",
            "bni_va" to "BNI Virtual Account",
            "bri_va" to "BRI Virtual Account",
            "mandiri_va" to "Mandiri Virtual Account"
        )
    }
}

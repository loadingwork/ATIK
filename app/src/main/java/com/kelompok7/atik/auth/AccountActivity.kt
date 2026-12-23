package com.kelompok7.atik.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.button.MaterialButton
import com.kelompok7.atik.HomeImages
import com.kelompok7.atik.MainActivity
import com.kelompok7.atik.R
import com.kelompok7.atik.auth.data.AtikProfile
import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.checkout.CheckoutActivity
import com.kelompok7.atik.eo.EoRegistrationActivity
import com.kelompok7.atik.eo.EoLoadResult
import com.kelompok7.atik.eo.EoNameState
import com.kelompok7.atik.eo.EoNotificationActivity
import com.kelompok7.atik.eo.EoPublicIdentityRepository
import com.kelompok7.atik.eo.EoPresentation
import com.kelompok7.atik.eo.EoStaffActivity
import java.util.concurrent.Executors

sealed interface EoIdentityUiState {
    object Loading : EoIdentityUiState
    object NotFound : EoIdentityUiState
    data class Found(val rawPublicName: String?, val reviewStatus: String?) : EoIdentityUiState
    data class Failed(val message: String) : EoIdentityUiState
}

class AccountActivity : AppCompatActivity() {

    private lateinit var viewModel: ProfileViewModel

    private lateinit var avatarView: TextView
    private lateinit var nameView: TextView
    private lateinit var roleBadge: TextView
    private lateinit var locationView: TextView
    private lateinit var editProfileHeaderBtn: MaterialButton
    private lateinit var logoutButton: MaterialButton
    private lateinit var switchModeButton: MaterialButton
    private lateinit var switchToEoButton: MaterialButton

    private var isBuyerMode = true
    private var currentUserId = ""
    private var eoState: EoIdentityUiState = EoIdentityUiState.Loading
    private var eoInfoRequested = false
    private var eoInfoVersion = 0
    private val eoExecutor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Atik_Login)
        super.onCreate(savedInstanceState)

        val session = runCatching { AuthSessionStore.requireValidSession() }.getOrNull()
        if (session == null) {
            openLogin()
            return
        }

        currentUserId = session.userId
        val selectedEo = getSharedPreferences("atik_account_mode", MODE_PRIVATE)
            .getBoolean("eo_$currentUserId", false)
        isBuyerMode = savedInstanceState?.getBoolean("is_buyer_mode") ?: !selectedEo

        enableEdgeToEdge()
        setContentView(R.layout.activity_account)
        // Same official, alpha-trimmed logo loader as MainActivity / Beranda.
        findViewById<ImageView>(R.id.ivAccountLogo)?.let { HomeImages.logo(it) }

        bindViews()
        applyWindowInsets()
        setupActions()

        viewModel = ViewModelProvider(this)[ProfileViewModel::class.java]

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handleBackToHome()
                }
            }
        )

        observeProfile()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("is_buyer_mode", isBuyerMode)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        eoInfoVersion += 1
        eoInfoRequested = false
        eoState = EoIdentityUiState.Loading
        viewModel.retryLoad()
    }

    override fun onDestroy() {
        eoExecutor.shutdown()
        super.onDestroy()
    }

    private fun bindViews() {
        avatarView = findViewById(R.id.tvAccountAvatar)
        nameView = findViewById(R.id.tvAccountName)
        roleBadge = findViewById(R.id.tvAccountRoleBadge)
        locationView = findViewById(R.id.tvAccountLocation)
        editProfileHeaderBtn = findViewById(R.id.btnEditProfileHeader)
        logoutButton = findViewById(R.id.btnLogoutAccount)
        switchModeButton = findViewById(R.id.btnSwitchAccountMode)
        switchToEoButton = findViewById(R.id.btnSwitchToEo)

        findViewById<View>(R.id.menuPersonalData)?.setOnClickListener {
            openEditProfile()
        }

        findViewById<View>(R.id.menuPaymentMethods)?.setOnClickListener {
            showInfoDialog(
                getString(R.string.account_payment_methods),
                "Pembayaran ATIK terintegrasi dengan Midtrans Snap.\n\nMetode yang tersedia saat checkout:\n• QRIS (GoPay, OVO, DANA, ShopeePay, LinkAja, m-Banking)\n• Virtual Account (BCA, BNI, BRI, Mandiri, Permata)\n• GoPay & E-Wallet\n• Kartu Kredit / Debit\n\nPembayaran diproses otomatis dan E-Tiket QR langsung terbit setelah status Lunas."
            )
        }

        findViewById<View>(R.id.menuPrivacySecurity)?.setOnClickListener {
            if (!isBuyerMode) {
                startActivity(Intent(this, com.kelompok7.atik.eo.EoSecurityActivity::class.java))
            } else {
                showInfoDialog(
                    getString(R.string.account_privacy_security),
                    "• Sesi login disimpan terenkripsi di perangkat ini.\n• Password tidak disimpan di aplikasi.\n• Gunakan tombol Keluar Akun saat memakai perangkat bersama."
                )
            }
        }

        findViewById<View>(R.id.menuHelp)?.setOnClickListener {
            if (!isBuyerMode) {
                startActivity(Intent(this, com.kelompok7.atik.eo.EoHelpActivity::class.java))
            } else {
                showInfoDialog(
                    getString(R.string.account_help),
                    "• Tiket aktif & kode QR dapat dilihat di menu Tiket Saya.\n• Status pembayaran Midtrans diperbarui otomatis setelah transaksi selesai.\n• Jika mengalami kendala pesanan, cek menu Riwayat Pesanan atau hubungi panitia acara."
                )
            }
        }
    }

    private fun setupActions() {
        editProfileHeaderBtn.setOnClickListener {
            openEditProfile()
        }

        logoutButton.setOnClickListener {
            runCatching { AuthSessionStore.clear() }
            runCatching {
                getSharedPreferences("atik_pending_payments", MODE_PRIVATE).edit().clear().apply()
            }
            openLogin()
        }
    }

    private fun setupBuyerBottomNav() {
        findViewById<View>(R.id.navBeranda)?.setOnClickListener {
            handleBackToHome()
        }

        findViewById<View>(R.id.navJelajah)?.setOnClickListener {
            handleBackToHome()
        }

        findViewById<View>(R.id.navTiket)?.setOnClickListener {
            openTicketList(CheckoutActivity.Companion.CheckoutEntryMode.MY_TICKETS)
        }

        updateBuyerBottomNavActiveState()
    }

    private fun setupEoBottomNav() {
        val navEoShell = findViewById<View>(R.id.navEoShell)

        fun openEo(tab: Int) {
            startActivity(
                Intent(this, com.kelompok7.atik.eo.EoHomeActivity::class.java)
                    .putExtra("tab", tab) // 0=Dashboard, 1=Acara, 2=Check-in, 3=Pesanan
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
            finish()
        }

        navEoShell?.findViewById<View>(R.id.navEoDashboard)?.setOnClickListener { openEo(0) }
        navEoShell?.findViewById<View>(R.id.navEoAcara)?.setOnClickListener { openEo(1) }
        navEoShell?.findViewById<View>(R.id.navEoCheckin)?.setOnClickListener { openEo(2) }
        navEoShell?.findViewById<View>(R.id.navEoPesanan)?.setOnClickListener { openEo(3) }
        navEoShell?.findViewById<View>(R.id.navEoProfil)?.setOnClickListener {
            // Sudah di halaman Profil EO
        }
    }

    private fun updateBuyerBottomNavActiveState() {
        val textIds = intArrayOf(
            R.id.tvNavBerandaText,
            R.id.tvNavJelajahText,
            R.id.tvNavTiketText,
            R.id.tvNavAkunText
        )

        val iconIds = intArrayOf(
            R.id.ivNavBeranda,
            R.id.ivNavJelajah,
            R.id.ivNavTiket,
            R.id.ivNavAkun
        )

        val pillIds = intArrayOf(
            R.id.pillNavBeranda,
            R.id.pillNavJelajah,
            R.id.pillNavTiket,
            R.id.pillNavAkun
        )

        val labels = listOf("Beranda", "Jelajah", "Tiket Saya", "Akun")
        val activeColor = android.graphics.Color.parseColor("#145BE8")
        val inactiveColor = android.graphics.Color.parseColor("#7C8CA3")
        val indicatorColor = android.graphics.Color.parseColor("#E8F1FF")

        for (index in textIds.indices) {
            val isActive = index == 3 // Akun tab is active

            val color = if (isActive) activeColor else inactiveColor

            findViewById<TextView>(textIds[index])?.apply {
                text = labels[index]
                setTextColor(color)
                setTypeface(
                    null,
                    if (isActive) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL
                )
            }

            findViewById<ImageView>(iconIds[index])?.let { icon ->
                androidx.core.widget.ImageViewCompat.setImageTintList(
                    icon,
                    android.content.res.ColorStateList.valueOf(color)
                )
            }

            findViewById<com.google.android.material.card.MaterialCardView>(pillIds[index])?.setCardBackgroundColor(
                if (isActive) indicatorColor else android.graphics.Color.TRANSPARENT
            )
        }
    }

    private fun observeProfile() {
        viewModel.state.observe(this) { state ->
            when (state) {
                is ProfileState.Loaded -> displayProfile(state.profile)
                is ProfileState.Saved -> displayProfile(state.profile)
                else -> Unit
            }
        }
        viewModel.load()
    }

    private fun displayProfile(profile: AtikProfile) {
        val isActualEo = profile.accountRole == "eo"
        val showAsEo = isActualEo && !isBuyerMode

        val buyerContainer = findViewById<View>(R.id.buyerContainer)
        val eoContainer = findViewById<View>(R.id.eoContainer)
        val section1Title = findViewById<TextView>(R.id.tvSection1Title)
        val section2Title = findViewById<TextView>(R.id.tvSection2Title)
        val headerTitle = findViewById<TextView>(R.id.tvHeaderTitle)
        val headerArt = findViewById<ImageView>(R.id.ivAccountHeaderArt)

        val navBuyerShell = findViewById<View>(R.id.navBuyerShell)
        val navEoShell = findViewById<View>(R.id.navEoShell)

        buyerContainer?.visibility = if (showAsEo) View.GONE else View.VISIBLE
        eoContainer?.visibility = if (showAsEo) View.VISIBLE else View.GONE
        navBuyerShell?.visibility = if (showAsEo) View.GONE else View.VISIBLE
        navEoShell?.visibility = if (showAsEo) View.VISIBLE else View.GONE

        section1Title?.text = if (showAsEo) "Operasional" else getString(R.string.account_section_my_activity)
        section2Title?.text = if (showAsEo) "Pengaturan" else getString(R.string.account_section_account)
        headerTitle?.text = if (showAsEo) "Akun EO" else getString(R.string.account_title)
        headerArt?.setImageResource(if (showAsEo) R.drawable.atik_pz_header_eo_dekorasi else R.drawable.atik_pz_header_pembeli_dekorasi)

        switchToEoButton.visibility =
            if (isActualEo && !showAsEo) {
                View.VISIBLE
            } else {
                View.GONE
            }

        switchModeButton.visibility =
            if (showAsEo) {
                View.VISIBLE
            } else {
                View.GONE
            }

        switchToEoButton.text = "Beralih ke Mode EO"
        switchModeButton.text = "Beralih ke Mode Pembeli"

        switchToEoButton.setOnClickListener {
            if (isActualEo) {
                switchAccountMode(profile, buyerMode = false)
            }
        }

        switchModeButton.setOnClickListener {
            if (isActualEo) {
                switchAccountMode(profile, buyerMode = true)
            }
        }

        val displayName = profile.fullName.ifBlank { "Pengguna ATIK" }

        val initials = displayName.split(" ")
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .take(2)
            .joinToString("")
            .ifBlank { if (showAsEo) "EO" else "AT" }

        val cityStr = profile.city.trim()
        val provStr = profile.province.trim()
        val locStr = when {
            cityStr.isNotBlank() && provStr.isNotBlank() -> "$cityStr, $provStr"
            cityStr.isNotBlank() -> cityStr
            provStr.isNotBlank() -> provStr
            else -> "Belum diatur"
        }

        val menuItem5 = findViewById<View>(R.id.menuItem5)
        val menuPaymentMethods = findViewById<View>(R.id.menuPaymentMethods)
        val dividerPaymentMethods = findViewById<View>(R.id.dividerPaymentMethods)

        if (showAsEo) {
            // These are ORGANIZATION fields. A personal profile is not the EO identity.
            applyEoIdentity()
            loadEoIdentityIfNeeded()

            // EO operational menus
            findViewById<TextView>(R.id.tvMenu1Title)?.text = "Profil Penyelenggara"
            findViewById<TextView>(R.id.tvMenu1Sub)?.text = "Identitas publik, kontak bantuan, dan alamat"
            findViewById<ImageView>(R.id.ivMenu1)?.setImageResource(R.drawable.atik_pz_ic_building)
            findViewById<View>(R.id.menuItem1)?.setOnClickListener {
                openOrganizationProfile()
            }

            findViewById<TextView>(R.id.tvMenu2Title)?.text = "Verifikasi EO"
            findViewById<ImageView>(R.id.ivMenu2)?.setImageResource(R.drawable.atik_pz_ic_shield)
            findViewById<View>(R.id.menuItem2)?.setOnClickListener {
                startActivity(
                    Intent(this, EoRegistrationActivity::class.java)
                )
            }

            findViewById<TextView>(R.id.tvMenu3Title)?.text = "Rekening Pencairan"
            findViewById<TextView>(R.id.tvMenu3Sub)?.text = "Bank untuk pencairan hasil penjualan"
            findViewById<ImageView>(R.id.ivMenu3)?.setImageResource(R.drawable.atik_pz_ic_bank)
            findViewById<View>(R.id.menuItem3)?.setOnClickListener {
                startActivity(Intent(this, com.kelompok7.atik.eo.EoPayoutActivity::class.java))
            }

            findViewById<TextView>(R.id.tvMenu4Title)?.text = "Tim & Petugas"
            findViewById<TextView>(R.id.tvMenu4Sub)?.text = "Kelola akses admin dan petugas lapangan"
            findViewById<ImageView>(R.id.ivMenu4)?.setImageResource(R.drawable.atik_pz_ic_users)
            findViewById<View>(R.id.menuItem4)?.setOnClickListener {
                startActivity(Intent(this, EoStaffActivity::class.java))
            }

            menuItem5?.visibility = View.VISIBLE
            findViewById<TextView>(R.id.tvMenu5Title)?.text = "Notifikasi EO"
            findViewById<TextView>(R.id.tvMenu5Sub)?.text = "Atur pemberitahuan akun dan acara EO"
            findViewById<ImageView>(R.id.ivMenu5)?.setImageResource(R.drawable.atik_pz_ic_bell)
            menuItem5?.setOnClickListener {
                startActivity(Intent(this, EoNotificationActivity::class.java))
            }

            menuPaymentMethods?.visibility = View.GONE
            dividerPaymentMethods?.visibility = View.GONE

            logoutButton.text = "Keluar Akun EO"

            setupEoBottomNav()
        } else {
            avatarView.text = initials
            nameView.text = displayName
            locationView.text = locStr

            // 1. Tiket Saya (MY_TICKETS)
            findViewById<TextView>(R.id.tvMenu1Title)?.text = getString(R.string.account_my_tickets)
            findViewById<TextView>(R.id.tvMenu1Sub)?.text = getString(R.string.account_my_tickets_sub)
            findViewById<ImageView>(R.id.ivMenu1)?.setImageResource(R.drawable.atik_pz_ic_ticket)
            findViewById<View>(R.id.menuItem1)?.setOnClickListener {
                openTicketList(CheckoutActivity.Companion.CheckoutEntryMode.MY_TICKETS)
            }

            // 2. Riwayat Pesanan (ORDER_HISTORY)
            findViewById<TextView>(R.id.tvMenu2Title)?.text = getString(R.string.account_order_history)
            findViewById<TextView>(R.id.tvMenu2Sub)?.text = getString(R.string.account_order_history_sub)
            findViewById<ImageView>(R.id.ivMenu2)?.setImageResource(R.drawable.atik_pz_ic_history)
            findViewById<View>(R.id.menuItem2)?.setOnClickListener {
                openTicketList(CheckoutActivity.Companion.CheckoutEntryMode.ORDER_HISTORY)
            }

            // 3. Favorit
            findViewById<TextView>(R.id.tvMenu3Title)?.text = getString(R.string.account_favorites)
            findViewById<TextView>(R.id.tvMenu3Sub)?.text = getString(R.string.account_favorites_sub)
            findViewById<ImageView>(R.id.ivMenu3)?.setImageResource(R.drawable.atik_pz_ic_heart)
            findViewById<View>(R.id.menuItem3)?.setOnClickListener {
                startActivity(Intent(this, com.kelompok7.atik.FavoritesActivity::class.java))
            }

            // 4. Voucher & Promo
            findViewById<TextView>(R.id.tvMenu4Title)?.text = getString(R.string.account_voucher_promo)
            findViewById<TextView>(R.id.tvMenu4Sub)?.text = getString(R.string.account_voucher_promo_sub)
            findViewById<ImageView>(R.id.ivMenu4)?.setImageResource(R.drawable.atik_pz_ic_voucher)
            findViewById<View>(R.id.menuItem4)?.setOnClickListener {
                startActivity(Intent(this, com.kelompok7.atik.VoucherActivity::class.java))
            }

            menuItem5?.visibility = View.GONE
            menuPaymentMethods?.visibility = View.VISIBLE
            dividerPaymentMethods?.visibility = View.VISIBLE

            logoutButton.text = getString(R.string.account_logout)

            setupBuyerBottomNav()
        }
    }

    private fun switchAccountMode(profile: AtikProfile, buyerMode: Boolean) {
        if (!buyerMode && profile.accountRole != "eo") return
        isBuyerMode = buyerMode
        getSharedPreferences("atik_account_mode", MODE_PRIVATE).edit()
            .putBoolean("eo_$currentUserId", !buyerMode)
            .apply()
        displayProfile(profile)
        val target = if (buyerMode) {
            Intent(this, MainActivity::class.java)
        } else {
            Intent(this, com.kelompok7.atik.eo.EoHomeActivity::class.java)
        }
        target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(target)
        finish()
    }

    private fun loadEoIdentityIfNeeded(forceRetry: Boolean = false) {
        if (eoInfoRequested && !forceRetry) return
        eoInfoRequested = true
        eoState = EoIdentityUiState.Loading
        applyEoIdentity()

        val requestVersion = eoInfoVersion
        eoExecutor.execute {
            // Read only. Never use EoRegistrationRepository.load() here:
            // that method can CREATE an organization when none exists.
            val result = EoPublicIdentityRepository().loadResult()
            val newState = when (result) {
                is EoLoadResult.NotFound -> EoIdentityUiState.NotFound
                is EoLoadResult.Success -> EoIdentityUiState.Found(
                    result.identity.publicName,
                    result.identity.reviewStatus
                )
                is EoLoadResult.Error -> EoIdentityUiState.Failed(result.message)
            }
            runOnUiThread {
                if (isFinishing || isDestroyed || requestVersion != eoInfoVersion) return@runOnUiThread
                eoState = newState
                applyEoIdentity()
            }
        }
    }

    private fun applyEoIdentity() {
        val isActualEo = (viewModel.state.value as? ProfileState.Loaded)?.profile?.accountRole == "eo"
        val showAsEo = isActualEo && !isBuyerMode

        val tvEoName = findViewById<TextView>(R.id.tvEoName)
        val tvEoAvatar = findViewById<TextView>(R.id.tvEoAvatar)
        val tvEoLocation = findViewById<TextView>(R.id.tvEoLocation)
        val ivEoVerifiedBadge = findViewById<View>(R.id.ivEoVerifiedBadge)
        val tvMenu2Sub = findViewById<TextView>(R.id.tvMenu2Sub)

        // Reset location click listener & touch target
        tvEoLocation?.isClickable = false
        tvEoLocation?.isFocusable = false
        tvEoLocation?.setOnClickListener(null)

        if (!showAsEo) {
            return
        }

        when (val state = eoState) {
            is EoIdentityUiState.Loading -> {
                tvEoName?.text = "Memuat organisasi…"
                tvEoAvatar?.text = "EO"
                tvEoLocation?.text = "Memuat data organisasi…"
                ivEoVerifiedBadge?.visibility = View.GONE
                tvMenu2Sub?.text = "Status verifikasi belum tersedia"
            }
            is EoIdentityUiState.NotFound -> {
                tvEoName?.text = "Lengkapi profil penyelenggara"
                tvEoAvatar?.text = "EO"
                tvEoLocation?.text = "Organisasi belum terdaftar."
                ivEoVerifiedBadge?.visibility = View.GONE
                tvMenu2Sub?.text = "Status verifikasi belum tersedia"
            }
            is EoIdentityUiState.Found -> {
                val parsed = EoPresentation.parseName(state.rawPublicName)
                when (parsed) {
                    is EoNameState.InvalidEmpty -> {
                        tvEoName?.text = "Nama organisasi belum diisi"
                        tvEoAvatar?.text = "EO"
                        tvEoLocation?.text = "Lengkapi nama melalui pengajuan Verifikasi EO."
                    }
                    is EoNameState.Valid -> {
                        tvEoName?.text = parsed.displayName
                        tvEoAvatar?.text = parsed.initials
                        tvEoLocation?.text = "Kontak dan alamat tersedia di Profil Penyelenggara"
                    }
                }
                val isVerified = EoPresentation.isVerified(state.reviewStatus)
                ivEoVerifiedBadge?.visibility = if (isVerified) View.VISIBLE else View.GONE
                tvMenu2Sub?.text = EoPresentation.verificationLabel(state.reviewStatus)
            }
            is EoIdentityUiState.Failed -> {
                tvEoName?.text = "Gagal memuat organisasi"
                tvEoAvatar?.text = "EO"
                tvEoLocation?.text = "Tidak dapat memuat data. Ketuk untuk mencoba lagi."
                tvEoLocation?.isClickable = true
                tvEoLocation?.isFocusable = true
                tvEoLocation?.setOnClickListener {
                    loadEoIdentityIfNeeded(forceRetry = true)
                }
                ivEoVerifiedBadge?.visibility = View.GONE
                tvMenu2Sub?.text = "Status verifikasi belum tersedia"
            }
        }
    }

    private fun showInfoDialog(title: String, message: String) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("Tutup", null)
            .show()
    }

    private fun openEditProfile() {
        startActivity(Intent(this, ProfileActivity::class.java))
    }

    private fun openOrganizationProfile() {
        startActivity(
            Intent(
                this,
                com.kelompok7.atik.eo.EoOrganizationProfileActivity::class.java
            )
        )
    }

    private fun openTicketList(mode: CheckoutActivity.Companion.CheckoutEntryMode) {
        val intent = Intent(this, CheckoutActivity::class.java).apply {
            putExtra(CheckoutActivity.EXTRA_ENTRY_MODE, mode.name)
        }
        startActivity(intent)
    }

    private fun handleBackToHome() {
        if (isTaskRoot) {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
            )
        }
        finish()
    }

    private fun openLogin() {
        startActivity(
            Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        )
        finish()
    }

    private fun applyWindowInsets() {
        val root = findViewById<View>(R.id.accountRoot)

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout() or
                        WindowInsetsCompat.Type.ime()
            )

            view.setPadding(
                safe.left,
                safe.top,
                safe.right,
                safe.bottom
            )

            insets
        }

        ViewCompat.requestApplyInsets(root)
    }
}

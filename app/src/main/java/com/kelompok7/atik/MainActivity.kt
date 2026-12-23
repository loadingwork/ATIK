package com.kelompok7.atik

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.core.widget.doOnTextChanged
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.kelompok7.atik.auth.AccountActivity
import com.kelompok7.atik.auth.LoginActivity
import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.auth.data.SessionCheckResult
import com.kelompok7.atik.auth.data.SessionCoordinator
import com.kelompok7.atik.catalog.CatalogState
import com.kelompok7.atik.catalog.CatalogViewModel
import com.kelompok7.atik.checkout.CheckoutActivity
import com.kelompok7.atik.onboarding.OnboardingActivity
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private val sessionExecutor =
        Executors.newSingleThreadExecutor()

    private val catalogViewModel: CatalogViewModel by lazy {
        ViewModelProvider(this)[CatalogViewModel::class.java]
    }

    private var isHomeReady = false
    private var isCheckingSession = false
    private var isNavigating = false

    private val recommendationAdapter =
        EventAdapter(emptyList(), landscape = true)

    private val nearbyAdapter =
        EventAdapter(emptyList())

    private var selectedCity = "Semarang"
    private var searchQuery = ""
    private var selectedCategory: String? = null

    private val eventDateFormat =
        DateTimeFormatter.ofPattern(
            "d MMM yyyy",
            Locale.forLanguageTag("id-ID")
        )

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(
            AppCompatDelegate.MODE_NIGHT_NO
        )

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Inisialisasi Google Mobile Ads SDK dengan perlindungan try-catch
        runCatching {
            MobileAds.initialize(this) {}
        }

        searchQuery =
            savedInstanceState?.getString(KEY_SEARCH).orEmpty()

        selectedCategory =
            savedInstanceState?.getString(KEY_CATEGORY)

        selectedCity =
            savedInstanceState?.getString(KEY_CITY) ?: "Semarang"

        catalogViewModel.state.observe(this) { state ->
            if (isHomeReady && !isNavigating) {
                renderCatalog(state)
            }
        }

        checkSession()
    }

    override fun onPause() {
        runCatching { findViewById<AdView>(R.id.adViewHome)?.pause() }
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        runCatching { findViewById<AdView>(R.id.adViewHome)?.resume() }

        if (
            isHomeReady &&
            !isCheckingSession &&
            !isNavigating &&
            !hasValidSession()
        ) {
            checkSession()
        }
    }

    private fun checkSession() {
        if (isCheckingSession || isNavigating) return

        isCheckingSession = true
        isHomeReady = false

        showSessionScreen(
            "Memeriksa sesi akun…",
            true
        )

        sessionExecutor.execute {
            val result = try {
                SessionCoordinator.check(applicationContext)
            } catch (_: Exception) {
                runOnUiThread {
                    if (
                        !isFinishing &&
                        !isDestroyed &&
                        !isNavigating
                    ) {
                        isCheckingSession = false

                        showSessionScreen(
                            "Sesi belum dapat diperiksa. Silakan coba lagi.",
                            false
                        )
                    }
                }
                return@execute
            }

            runOnUiThread {
                if (
                    isFinishing ||
                    isDestroyed ||
                    isNavigating
                ) {
                    return@runOnUiThread
                }

                isCheckingSession = false

                when (result) {
                    SessionCheckResult.Ready -> showHome()

                    SessionCheckResult.LoginRequired ->
                        openInitialAccess()

                    is SessionCheckResult.Retry ->
                        showSessionScreen(
                            result.message,
                            false
                        )
                }
            }
        }
    }

    private fun showHome() {
        if (!hasValidSession()) {
            showSessionScreen(
                "Sesi berubah. Silakan coba lagi.",
                false
            )
            return
        }

        setContentView(R.layout.activity_main)

        applyWindowInsets()
        HomeImages.logo(findViewById(R.id.imgHomeLogo))
        val screenWidthDp = (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt()
        HomeImages.show(findViewById(R.id.imgHomeBackground), R.drawable.bg_atik_header_illustration, screenWidthDp, 230)
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false
        findViewById<View>(R.id.btnHeaderNotification).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Notifikasi ATIK")
                .setMessage("Daftar notifikasi belum tersedia pada versi ini. Fitur ini memerlukan tabel notifikasi dan izin akses akun di Supabase.")
                .setPositiveButton("Mengerti", null)
                .show()
        }
        setupCategories()
        setupSearch()
        setupRecommendations()
        setupNearbyEvents()
        setupHomeBanner()
        setupHomeNavigation()
        setupBannerAd()
        findViewById<NestedScrollView>(R.id.homeScroll).setOnScrollChangeListener(
            NestedScrollView.OnScrollChangeListener { _, _, scrollY, _, _ ->
                val header = findViewById<View>(R.id.header)
                WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars =
                    scrollY >= header.height
            }
        )

        findViewById<View>(
            R.id.btnHomeCity
        ).setOnClickListener {
            chooseCity()
        }

        findViewById<View>(
            R.id.btnSeeAllEvents
        ).setOnClickListener {
            focusSearch()
        }
        findViewById<View>(R.id.btnSeeAllCategories).setOnClickListener {
            chooseCategoryFromList()
        }

        findViewById<View>(
            R.id.btnReloadCatalog
        ).setOnClickListener {
            catalogViewModel.retry()
        }

        isHomeReady = true

        catalogViewModel.state.value?.let {
            renderCatalog(it)
        }

        catalogViewModel.load()
    }

    private fun setupRecommendations() {
        findViewById<RecyclerView>(
            R.id.rvEvent
        ).apply {
            layoutManager = LinearLayoutManager(
                this@MainActivity,
                RecyclerView.HORIZONTAL,
                false
            )

            adapter = recommendationAdapter
            itemAnimator = null
            setHasFixedSize(false)
            isNestedScrollingEnabled = false
        }
    }

    private fun setupNearbyEvents() {
        findViewById<RecyclerView>(
            R.id.rvNearby
        ).apply {
            layoutManager = LinearLayoutManager(
                this@MainActivity,
                RecyclerView.VERTICAL,
                false
            )

            adapter = nearbyAdapter
            itemAnimator = null
            isNestedScrollingEnabled = false
        }
    }

    private fun setupHomeBanner() {
        val banner = findViewById<RecyclerView>(
            R.id.rvHomeBanner
        )

        banner.layoutManager = LinearLayoutManager(
            this,
            RecyclerView.HORIZONTAL,
            false
        )

        banner.itemAnimator = null

        if (banner.onFlingListener == null) {
            PagerSnapHelper().attachToRecyclerView(banner)
        }
    }

    private fun setupSearch() {
        findViewById<EditText>(
            R.id.etCari
        ).apply {
            setText(searchQuery)

            doOnTextChanged { text, _, _, _ ->
                searchQuery = text?.toString().orEmpty()
                renderCurrentCatalog()
            }
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                    (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                        .hideSoftInputFromWindow(windowToken, 0)
                    clearFocus()
                    true
                } else false
            }
        }
    }

    private fun setupCategories() {
        val container = findViewById<LinearLayout>(
            R.id.llKategori
        )

        val categories = listOf(
            R.drawable.ic_category_music to "Musik",
            R.drawable.ic_category_festival to "Wisata",
            R.drawable.ic_category_sport to "Olahraga",
            R.drawable.ic_category_workshop to "Workshop",
            R.drawable.ic_category_art to "Pameran",
            R.drawable.ic_category_talkshow to "Talkshow"
        )

        container.removeAllViews()

        for ((icon, name) in categories) {
            val item = layoutInflater.inflate(
                R.layout.item_kategori,
                container,
                false
            )

            val image = item.findViewById<ImageView>(
                R.id.imgKategori
            )

            val title = item.findViewById<TextView>(
                R.id.tvNamaKategori
            )

            HomeImages.show(image, icon, 48, 48)
            title.text = name
            val available = resources.displayMetrics.widthPixels / resources.displayMetrics.density - 32
            item.layoutParams.width = dp((available / 5).toInt().coerceAtLeast(62))

            item.isFocusable = true
            item.minimumHeight = dp(48)

            item.setOnClickListener {
                selectedCategory =
                    if (selectedCategory == name) {
                        null
                    } else {
                        name
                    }

                updateCategorySelection()
                renderCurrentCatalog()
            }

            container.addView(item)
        }

        updateCategorySelection()
    }

    /** Choose from the categories represented by the home screen. */
    private fun chooseCategoryFromList() {
        val labels = arrayOf("Semua kategori", "Musik", "Wisata", "Olahraga", "Workshop", "Pameran", "Talkshow")
        val selectedIndex = labels.indexOf(selectedCategory ?: "Semua kategori")
        AlertDialog.Builder(this)
            .setTitle("Jelajahi kategori")
            .setSingleChoiceItems(labels, selectedIndex) { dialog, index ->
                selectedCategory = if (index == 0) null else labels[index]
                updateCategorySelection()
                renderCurrentCatalog()
                dialog.dismiss()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun updateCategorySelection() {
        val container = findViewById<LinearLayout>(
            R.id.llKategori
        )

        for (index in 0 until container.childCount) {
            val item = container.getChildAt(index)

            val name = item.findViewById<TextView>(
                R.id.tvNamaKategori
            ).text.toString()

            val selected = selectedCategory == name

            item.isSelected = selected

            // Keep every category readable; selection is shown via the background state.
            item.alpha = 1f
            item.findViewById<TextView>(R.id.tvNamaKategori).setTextColor(
                if (selected) android.graphics.Color.rgb(20, 91, 232)
                else android.graphics.Color.rgb(16, 42, 67)
            )

            item.contentDescription =
                if (selected) {
                    "$name, dipilih. Ketuk untuk menampilkan semua kategori."
                } else {
                    "Filter kategori $name"
                }
        }
    }

    private fun renderCurrentCatalog() {
        if (!isHomeReady || isNavigating) return

        catalogViewModel.state.value?.let {
            renderCatalog(it)
        }
    }

    private fun renderCatalog(state: CatalogState) {
        val recycler = findViewById<RecyclerView>(
            R.id.rvEvent
        )

        val reloadButton = findViewById<Button>(
            R.id.btnReloadCatalog
        )

        findViewById<TextView>(
            R.id.tvCatalogFilter
        ).text = selectedCategory?.let {
            "Kategori: $it · Ketuk kategori lagi untuk semua"
        } ?: "Semua kategori"

        findViewById<TextView>(R.id.tvCatalogFilter).visibility =
            if (selectedCategory != null || searchQuery.isNotBlank()) View.VISIBLE else View.GONE
        reloadButton.isEnabled = state !is CatalogState.Loading

        if (state !is CatalogState.Loaded) {
            findViewById<View>(
                R.id.rvHomeBanner
            ).visibility = View.GONE

            findViewById<View>(
                R.id.nearbySection
            ).visibility = View.GONE
        }

        when (state) {
            CatalogState.Idle,
            CatalogState.Loading -> {
                recycler.visibility = View.GONE

                showCatalogStatus(
                    "Memuat acara dari server…",
                    true
                )
            }

            CatalogState.LoginRequired -> {
                openLogin()
            }

            is CatalogState.Failed -> {
                recycler.visibility = View.GONE

                showCatalogStatus(
                    state.message +
                            "\nTekan Muat ulang untuk mencoba kembali.",
                    false
                )
            }

            is CatalogState.Loaded -> {
                val filtered = filterEvents(state.events)

                recommendationAdapter.submit(filtered)

                renderHomeSections(
                    state.events,
                    filtered
                )

                if (filtered.isEmpty()) {
                    recycler.visibility = View.GONE

                    val message =
                        if (state.events.isEmpty()) {
                            "Belum ada acara yang diterbitkan."
                        } else {
                            "Tidak ada acara yang cocok. Ubah pencarian atau kategori."
                        }

                    showCatalogStatus(
                        message,
                        false
                    )
                } else {
                    findViewById<View>(
                        R.id.catalogStatus
                    ).visibility = View.GONE

                    recycler.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun filterEvents(
        events: List<Event>
    ): List<Event> {
        val query = searchQuery
            .trim()
            .lowercase(Locale.ROOT)

        return events.filter { event ->
            val categoryMatches =
                selectedCategory == null ||
                        event.kategori.equals(
                            selectedCategory,
                            ignoreCase = true
                        )

            val searchableText = listOf(
                event.judul,
                event.kategori,
                event.lokasi
            ).joinToString(" ")
                .lowercase(Locale.ROOT)

            categoryMatches &&
                    (
                            query.isEmpty() ||
                                    searchableText.contains(query)
                            )
        }
    }

    private fun showCatalogStatus(
        message: String,
        loading: Boolean
    ) {
        findViewById<View>(
            R.id.catalogStatus
        ).visibility = View.VISIBLE

        findViewById<ProgressBar>(
            R.id.catalogProgress
        ).visibility =
            if (loading) View.VISIBLE else View.GONE

        findViewById<TextView>(
            R.id.tvCatalogStatus
        ).text = message
    }

    private fun renderHomeSections(
        allEvents: List<Event>,
        filtered: List<Event>
    ) {
        val banner = findViewById<RecyclerView>(
            R.id.rvHomeBanner
        )

        val highlights = allEvents.take(5)

        val current = banner.adapter as? HomeBannerAdapter

        if (
            current == null ||
            current.events != highlights
        ) {
            banner.adapter = HomeBannerAdapter(highlights)
        }

        banner.visibility =
            if (highlights.isEmpty()) {
                View.GONE
            } else {
                View.VISIBLE
            }

        val nearbySection = findViewById<View>(
            R.id.nearbySection
        )

        nearbySection.visibility =
            if (allEvents.isEmpty()) {
                View.GONE
            } else {
                View.VISIBLE
            }

        findViewById<TextView>(
            R.id.btnHomeCity
        ).text = "$selectedCity · Ubah"

        val today = LocalDate.now(
            ZoneId.of("Asia/Jakarta")
        )

        val nearby = filtered.mapNotNull { event ->
            val date = runCatching {
                LocalDate.parse(
                    event.tanggal,
                    eventDateFormat
                )
            }.getOrNull()

            val locationMatches =
                selectedCity == "Semua kota" ||
                        event.lokasi.trim().equals(
                            selectedCity,
                            ignoreCase = true
                        )

            if (
                date != null &&
                !date.isBefore(today) &&
                locationMatches
            ) {
                event to date
            } else {
                null
            }
        }.sortedBy {
            it.second
        }.map {
            it.first
        }

        nearbyAdapter.submit(nearby)

        findViewById<View>(
            R.id.rvNearby
        ).visibility =
            if (nearby.isEmpty()) {
                View.GONE
            } else {
                View.VISIBLE
            }

        findViewById<TextView>(
            R.id.tvNearbyEmpty
        ).apply {
            visibility =
                if (nearby.isEmpty()) {
                    View.VISIBLE
                } else {
                    View.GONE
                }

            text = "Belum ada acara mendatang yang sesuai. Ubah lokasi atau filter pencarian."
        }
    }

    private fun chooseCity() {
        val state =
            catalogViewModel.state.value as? CatalogState.Loaded
                ?: return

        val cities = (
                listOf("Semua kota") +
                        state.events
                            .map { it.lokasi.trim() }
                            .filter { it.isNotBlank() }
                            .distinct()
                            .sorted()
                ).toTypedArray()

        val selectedIndex = cities.indexOf(selectedCity)

        AlertDialog.Builder(this)
            .setTitle("Pilih lokasi acara")
            .setSingleChoiceItems(
                cities,
                selectedIndex
            ) { dialog, which ->
                selectedCity = cities[which]
                dialog.dismiss()
                renderCurrentCatalog()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun setupHomeNavigation() {
        findViewById<View>(
            R.id.navBeranda
        ).setOnClickListener {
            selectedCategory = null
            searchQuery = ""

            findViewById<EditText>(
                R.id.etCari
            ).setText("")

            updateCategorySelection()
            renderCurrentCatalog()

            findViewById<NestedScrollView>(
                R.id.homeScroll
            ).smoothScrollTo(0, 0)
        }

        findViewById<View>(
            R.id.navJelajah
        ).setOnClickListener {
            startActivity(Intent(this, ExploreActivity::class.java))
        }

        findViewById<View>(
            R.id.navTiket
        ).setOnClickListener {
            startActivity(
                Intent(
                    this,
                    CheckoutActivity::class.java
                ).putExtra("history", true)
            )
        }

        findViewById<View>(
            R.id.navAkun
        ).setOnClickListener {
            startActivity(
                Intent(
                    this,
                    AccountActivity::class.java
                )
            )
        }
    }

    private fun focusSearch() {
        val input = findViewById<EditText>(
            R.id.etCari
        )

        findViewById<NestedScrollView>(R.id.homeScroll).smoothScrollTo(0, 0)
        input.requestFocus()

        val keyboard = getSystemService(
            INPUT_METHOD_SERVICE
        ) as InputMethodManager

        keyboard.showSoftInput(
            input,
            InputMethodManager.SHOW_IMPLICIT
        )
    }

    private fun hasValidSession(): Boolean {
        return runCatching {
            AuthSessionStore.requireValidSession()
        }.isSuccess
    }

    private fun showSessionScreen(
        message: String,
        loading: Boolean
    ) {
        isHomeReady = false

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER

            setPadding(
                dp(24),
                dp(24),
                dp(24),
                dp(24)
            )
        }

        ViewCompat.setOnApplyWindowInsetsListener(
            root
        ) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout()
            )

            view.setPadding(
                dp(24) + bars.left,
                dp(24) + bars.top,
                dp(24) + bars.right,
                dp(24) + bars.bottom
            )

            insets
        }

        if (loading) {
            root.addView(
                ProgressBar(this),
                LinearLayout.LayoutParams(
                    dp(48),
                    dp(48)
                )
            )
        }

        root.addView(
            TextView(this).apply {
                text = message
                textSize = 16f
                gravity = Gravity.CENTER

                setPadding(
                    0,
                    dp(20),
                    0,
                    dp(20)
                )
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        if (!loading) {
            root.addView(
                Button(this).apply {
                    text = "Coba lagi"
                    isAllCaps = false

                    setOnClickListener {
                        checkSession()
                    }
                }
            )

            root.addView(
                Button(this).apply {
                    text = "Masuk ulang"
                    isAllCaps = false

                    setOnClickListener {
                        clearSessionAndOpenLogin()
                    }
                }
            )
        }

        setContentView(root)
        ViewCompat.requestApplyInsets(root)
    }

    private fun clearSessionAndOpenLogin() {
        if (isCheckingSession || isNavigating) return

        isCheckingSession = true

        showSessionScreen(
            "Menyiapkan halaman login…",
            true
        )

        sessionExecutor.execute {
            val cleared = runCatching {
                AuthSessionStore.clear()
            }.isSuccess

            runOnUiThread {
                if (isFinishing || isDestroyed) {
                    return@runOnUiThread
                }

                isCheckingSession = false

                if (cleared) {
                    openLogin()
                } else {
                    showSessionScreen(
                        "Sesi lokal belum dapat dihapus. Coba lagi.",
                        false
                    )
                }
            }
        }
    }

    private fun openInitialAccess() {
        val preferences = getSharedPreferences(
            "atik_onboarding",
            MODE_PRIVATE
        )

        if (
            preferences.getBoolean(
                "onboarding_presented",
                false
            )
        ) {
            openLogin()
            return
        }

        preferences.edit()
            .putBoolean(
                "onboarding_presented",
                true
            )
            .apply()

        navigateTo(
            OnboardingActivity::class.java
        )
    }

    private fun openLogin() {
        navigateTo(
            LoginActivity::class.java
        )
    }

    private fun navigateTo(
        destination: Class<*>
    ) {
        if (isNavigating) return

        isNavigating = true

        startActivity(
            Intent(this, destination).apply {
                flags =
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        )

        finish()
    }

    private fun applyWindowInsets() {
        val root = findViewById<View>(
            R.id.main
        )

        val header = findViewById<View>(
            R.id.header
        )

        val initialHeaderTop = header.paddingTop

        ViewCompat.setOnApplyWindowInsetsListener(
            root
        ) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout() or
                        WindowInsetsCompat.Type.ime()
            )

            view.setPadding(
                bars.left,
                0,
                bars.right,
                bars.bottom
            )

            header.updatePadding(
                top = initialHeaderTop + bars.top
            )

            insets
        }

        ViewCompat.requestApplyInsets(root)
    }

    private fun dp(value: Int): Int {
        return (
                value * resources.displayMetrics.density + 0.5f
                ).toInt()
    }

    override fun onSaveInstanceState(
        outState: Bundle
    ) {
        outState.putString(
            KEY_SEARCH,
            searchQuery
        )

        outState.putString(
            KEY_CATEGORY,
            selectedCategory
        )

        outState.putString(
            KEY_CITY,
            selectedCity
        )

        super.onSaveInstanceState(outState)
    }

    private fun setupBannerAd() {
        val adView = findViewById<AdView>(R.id.adViewHome) ?: return
        adView.loadAd(AdRequest.Builder().build())
    }

    override fun onDestroy() {
        runCatching { findViewById<AdView>(R.id.adViewHome)?.destroy() }
        sessionExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val KEY_SEARCH = "catalog_search"
        private const val KEY_CATEGORY = "catalog_category"
        private const val KEY_CITY = "home_city"
    }
}
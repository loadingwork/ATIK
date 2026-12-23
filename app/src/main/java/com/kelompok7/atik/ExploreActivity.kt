package com.kelompok7.atik

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doOnTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.kelompok7.atik.auth.AccountActivity
import com.kelompok7.atik.checkout.CheckoutActivity
import com.kelompok7.atik.data.events.EventRepository
import java.util.concurrent.Executors

/** Halaman khusus Jelajah Acara: pencarian, filter kategori, dan daftar acara aktif. */
class ExploreActivity : AppCompatActivity() {

    private val categories = listOf("Semua", "Musik", "Wisata", "Olahraga", "Workshop", "Pameran", "Talkshow")
    private val executor = Executors.newSingleThreadExecutor()
    private val adapter = EventAdapter(emptyList(), landscape = false)

    private var allEvents: List<Event> = emptyList()
    private var selectedCategory: String = "Semua"
    private var searchQuery: String = ""

    private lateinit var recycler: RecyclerView
    private lateinit var statusView: TextView
    private lateinit var progressBar: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F5F7FA"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(16), dp(14), dp(16), dp(12))
            elevation = dp(2).toFloat()
        }

        val title = TextView(this).apply {
            text = "Jelajah Acara"
            textSize = 20f
            setTextColor(getColor(R.color.atik_navy))
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        header.addView(title)

        val searchBox = EditText(this).apply {
            hint = "Cari nama acara, kota, atau kategori..."
            textSize = 14f
            setPadding(dp(14), dp(11), dp(14), dp(11))
            setBackgroundResource(R.drawable.bg_chip)
            setTextColor(getColor(R.color.atik_navy))
            setHintTextColor(getColor(R.color.atik_gray))
            isSingleLine = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
            doOnTextChanged { text, _, _, _ ->
                searchQuery = text?.toString().orEmpty().trim()
                applyFilter()
            }
        }
        header.addView(searchBox)

        val chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        val chipGroup = ChipGroup(this).apply {
            isSingleSelection = true
            isSelectionRequired = true
        }
        categories.forEach { cat ->
            val chip = Chip(this).apply {
                text = cat
                isCheckable = true
                isChecked = cat == selectedCategory
                setOnClickListener {
                    selectedCategory = cat
                    applyFilter()
                }
            }
            chipGroup.addView(chip)
        }
        chipScroll.addView(chipGroup)
        header.addView(chipScroll)
        root.addView(header)

        progressBar = ProgressBar(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(24)
            }
        }
        root.addView(progressBar)

        statusView = TextView(this).apply {
            textSize = 14f
            setTextColor(getColor(R.color.atik_gray))
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(24), dp(20), dp(24))
            visibility = View.GONE
        }
        root.addView(statusView)

        recycler = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@ExploreActivity)
            this.adapter = this@ExploreActivity.adapter
            setPadding(dp(16), dp(12), dp(16), dp(16))
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        root.addView(recycler)

        val bottomNav = layoutInflater.inflate(R.layout.layout_bottom_nav, root, false)
        root.addView(bottomNav)
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            header.updatePadding(top = dp(14) + bars.top)
            bottomNav.updatePadding(bottom = bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)

        setupBottomNav(bottomNav)
        loadEvents()
    }

    private fun setupBottomNav(nav: View) {
        val activeColor = Color.parseColor("#145BE8")
        val inactiveColor = Color.parseColor("#7C8CA3")
        val indicatorColor = Color.parseColor("#E8F1FF")

        val textIds = intArrayOf(R.id.tvNavBerandaText, R.id.tvNavJelajahText, R.id.tvNavTiketText, R.id.tvNavAkunText)
        val iconIds = intArrayOf(R.id.ivNavBeranda, R.id.ivNavJelajah, R.id.ivNavTiket, R.id.ivNavAkun)
        val pillIds = intArrayOf(R.id.pillNavBeranda, R.id.pillNavJelajah, R.id.pillNavTiket, R.id.pillNavAkun)

        for (i in textIds.indices) {
            val active = i == 1
            val color = if (active) activeColor else inactiveColor
            nav.findViewById<TextView>(textIds[i])?.setTextColor(color)
            nav.findViewById<ImageView>(iconIds[i])?.setColorFilter(color)
            nav.findViewById<View>(pillIds[i])?.background?.mutate()?.setTint(
                if (active) indicatorColor else Color.TRANSPARENT
            )
        }

        nav.findViewById<View>(R.id.navBeranda)?.setOnClickListener {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
            finish()
        }
        nav.findViewById<View>(R.id.navTiket)?.setOnClickListener {
            startActivity(Intent(this, CheckoutActivity::class.java).putExtra("history", true))
        }
        nav.findViewById<View>(R.id.navAkun)?.setOnClickListener {
            startActivity(Intent(this, AccountActivity::class.java))
        }
    }

    private fun loadEvents() {
        progressBar.visibility = View.VISIBLE
        statusView.visibility = View.GONE
        executor.execute {
            runCatching { EventRepository().loadPublishedEvents() }
                .onSuccess { list ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        progressBar.visibility = View.GONE
                        allEvents = list
                        applyFilter()
                    }
                }
                .onFailure { err ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        progressBar.visibility = View.GONE
                        statusView.text = err.message ?: "Gagal memuat acara."
                        statusView.visibility = View.VISIBLE
                    }
                }
        }
    }

    private fun applyFilter() {
        val filtered = allEvents.filter { ev ->
            val catMatch = selectedCategory == "Semua" || ev.kategori.equals(selectedCategory, ignoreCase = true)
            val q = searchQuery.lowercase()
            val qMatch = q.isBlank() ||
                ev.judul.lowercase().contains(q) ||
                ev.lokasi.lowercase().contains(q) ||
                ev.kategori.lowercase().contains(q)
            catMatch && qMatch
        }
        adapter.submit(filtered)
        if (filtered.isEmpty()) {
            statusView.text = "Tidak ada acara yang cocok dengan filter saat ini."
            statusView.visibility = View.VISIBLE
        } else {
            statusView.visibility = View.GONE
        }
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()
}

package com.kelompok7.atik

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.kelompok7.atik.data.events.EventRepository
import java.util.concurrent.Executors

/** Halaman daftar acara favorit pembeli. */
class FavoritesActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val adapter = EventAdapter(emptyList(), landscape = false)
    private lateinit var progress: ProgressBar
    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F5F7FA"))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(8), dp(10), dp(16), dp(10))
            elevation = dp(2).toFloat()
        }
        header.addView(MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "‹"
            textSize = 22f
            strokeWidth = 0
            minimumWidth = dp(44)
            setOnClickListener { finish() }
        })
        header.addView(TextView(this).apply {
            text = "Acara Favorit"
            textSize = 18f
            setTextColor(getColor(R.color.atik_navy))
            setTypeface(null, android.graphics.Typeface.BOLD)
        })
        root.addView(header)

        progress = ProgressBar(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(24)
            }
        }
        root.addView(progress)

        statusView = TextView(this).apply {
            textSize = 14f
            setTextColor(getColor(R.color.atik_gray))
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(32), dp(20), dp(20))
            visibility = View.GONE
        }
        root.addView(statusView)

        val recycler = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@FavoritesActivity)
            this.adapter = this@FavoritesActivity.adapter
            setPadding(dp(16), dp(12), dp(16), dp(16))
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        root.addView(recycler)

        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            header.updatePadding(top = dp(10) + bars.top)
            recycler.updatePadding(bottom = dp(16) + bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    override fun onResume() {
        super.onResume()
        loadFavorites()
    }

    private fun loadFavorites() {
        val ids = FavoritesStore.getIds(this)
        if (ids.isEmpty()) {
            progress.visibility = View.GONE
            adapter.submit(emptyList())
            statusView.text = "Belum ada acara favorit.\nBuka detail acara lalu tekan Simpan ke Favorit."
            statusView.visibility = View.VISIBLE
            return
        }
        progress.visibility = View.VISIBLE
        statusView.visibility = View.GONE
        executor.execute {
            runCatching { EventRepository().loadPublishedEvents().filter { it.id in ids } }
                .onSuccess { list ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        progress.visibility = View.GONE
                        adapter.submit(list)
                        if (list.isEmpty()) {
                            statusView.text = "Acara favorit belum tersedia."
                            statusView.visibility = View.VISIBLE
                        }
                    }
                }
                .onFailure { err ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        progress.visibility = View.GONE
                        statusView.text = err.message ?: "Gagal memuat acara favorit."
                        statusView.visibility = View.VISIBLE
                    }
                }
        }
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()
}

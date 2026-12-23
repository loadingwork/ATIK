package com.kelompok7.atik

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.Executors

/** Halaman Voucher & Promo untuk Pembeli. */
class VoucherActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val rupiah = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID")).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }
    private lateinit var listContainer: LinearLayout
    private lateinit var progress: ProgressBar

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
            text = "Voucher & Promo"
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
                topMargin = dp(20)
            }
        }
        root.addView(progress)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(20))
        }
        scroll.addView(listContainer)
        root.addView(scroll)

        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            header.updatePadding(top = dp(10) + bars.top)
            listContainer.updatePadding(bottom = dp(20) + bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
        loadVouchers()
    }

    private fun loadVouchers() {
        progress.visibility = View.VISIBLE
        listContainer.removeAllViews()
        executor.execute {
            val result = runCatching { VoucherRepository.listActiveVouchers(applicationContext) }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                progress.visibility = View.GONE
                result.onSuccess { list ->
                    if (list.isEmpty()) {
                        listContainer.addView(TextView(this).apply {
                            text = "Belum ada voucher promo aktif saat ini.\nPenyelenggara acara dapat membuat voucher promo dari Panel EO."
                            textSize = 14f
                            setTextColor(getColor(R.color.atik_gray))
                            gravity = Gravity.CENTER
                            setPadding(dp(16), dp(32), dp(16), dp(16))
                        })
                    } else {
                        list.forEach { v -> addVoucherCard(v) }
                    }
                }.onFailure { err ->
                    listContainer.addView(TextView(this).apply {
                        text = err.message ?: "Gagal memuat voucher."
                        setTextColor(Color.RED)
                    })
                }
            }
        }
    }

    private fun addVoucherCard(v: AtikVoucher) {
        val card = MaterialCardView(this).apply {
            radius = dp(14).toFloat()
            cardElevation = dp(2).toFloat()
            setCardBackgroundColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        box.addView(TextView(this).apply {
            text = v.title
            textSize = 16f
            setTextColor(getColor(R.color.atik_navy))
            setTypeface(null, android.graphics.Typeface.BOLD)
        })
        box.addView(TextView(this).apply {
            text = "Potongan ${rupiah.format(v.discountAmount)} · Min. belanja ${rupiah.format(v.minPurchase)}"
            textSize = 13f
            setTextColor(getColor(R.color.atik_gray))
            setPadding(0, dp(4), 0, dp(8))
        })
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(TextView(this).apply {
            text = v.code
            textSize = 14f
            setTextColor(getColor(R.color.atik_blue))
            setTypeface(null, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        row.addView(MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Salin Kode"
            isAllCaps = false
            setOnClickListener {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Voucher ATIK", v.code))
                Toast.makeText(this@VoucherActivity, "Kode ${v.code} disalin.", Toast.LENGTH_SHORT).show()
            }
        })
        box.addView(row)
        card.addView(box)
        listContainer.addView(card)
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()
}

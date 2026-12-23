package com.kelompok7.atik

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.content.Context
import android.view.Menu
import android.view.MenuItem
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate

/**
 * Demo walkthrough untuk presentasi client; seluruh halaman dan checkout pada aset HTML
 * merupakan data simulasi offline. Source Android/Supabase lama tetap terpisah.
 * Aset hanya dimuat dari file:///android_asset/atik_demo/ — tidak boleh membuka URL luar.
 */
class ClientPreviewActivity : AppCompatActivity() {
    private lateinit var preview: WebView
    private var pendingCsv: String? = null
    private val saveCsvDocument = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val value = pendingCsv
        pendingCsv = null
        if (uri != null && value != null) {
            runCatching {
                contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(value.toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(9, 61, 152)
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = 0
        preview = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = false
            settings.allowFileAccess = true
            settings.allowContentAccess = false
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            settings.userAgentString = settings.userAgentString + " ATIKClientPreview"
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?): Boolean {
                    return true  // Tidak ada navigasi web eksternal di demo offline.
                }
            }
            addJavascriptInterface(object {
                @JavascriptInterface
                fun saveCsv(filename: String, content: String) {
                    runOnUiThread {
                        pendingCsv = content
                        saveCsvDocument.launch(filename.take(80).ifBlank { "atik_demo.csv" })
                    }
                }

                @JavascriptInterface
                fun printPdf() {
                    runOnUiThread {
                        val pm = getSystemService(Context.PRINT_SERVICE) as PrintManager
                        pm.print(
                            "ATIK E-Tiket DEMO",
                            createPrintDocumentAdapter("ATIK_Demo_E_Tiket"),
                            PrintAttributes.Builder().build()
                        )
                    }
                }
            }, "AndroidDemo")
        }
        setContentView(preview, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))
        preview.loadUrl("file:///android_asset/atik_demo/index.html")
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                preview.evaluateJavascript("window.atikBack && window.atikBack();", null)
            }
        })
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(0, 1, 0, "Buka aplikasi dengan Supabase")
        menu.add(0, 2, 1, "Kembali ke pratinjau")
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        1 -> { startActivity(Intent(this, MainActivity::class.java)); true }
        2 -> { preview.loadUrl("file:///android_asset/atik_demo/index.html"); true }
        else -> super.onOptionsItemSelected(item)
    }

    override fun onDestroy() {
        preview.removeJavascriptInterface("AndroidDemo")
        preview.destroy()
        super.onDestroy()
    }
}

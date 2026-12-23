package com.kelompok7.atik.eo

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.kelompok7.atik.R
import org.json.JSONArray
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class EoLocationPickerActivity : AppCompatActivity() {

    private lateinit var mapView: MapView
    private var mapLibreMap: MapLibreMap? = null
    private lateinit var coordText: TextView
    private lateinit var confirmBtn: MaterialButton
    private val executor = Executors.newSingleThreadExecutor()

    private var selectedPoint: LatLng? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Atik_Login)
        MapLibre.getInstance(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val root = FrameLayout(this)

        mapView = MapView(this).apply {
            id = android.view.View.generateViewId()
        }
        root.addView(mapView, FrameLayout.LayoutParams(-1, -1))

        // Center Pin Marker
        val pin = TextView(this).apply {
            text = "📍"
            textSize = 36f
            gravity = Gravity.CENTER
        }
        root.addView(
            pin,
            FrameLayout.LayoutParams(-2, -2).apply {
                gravity = Gravity.CENTER
            }
        )

        // Top Search & Toolbar Container
        val topContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            elevation = dp(4).toFloat()

            // Header Toolbar
            val topBar = LinearLayout(this@EoLocationPickerActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(16), dp(12), dp(16), dp(12))

                val backBtn = TextView(this@EoLocationPickerActivity).apply {
                    text = "← Kembali"
                    textSize = 15f
                    setTextColor(Color.rgb(18, 90, 242))
                    setOnClickListener { finish() }
                }
                addView(backBtn, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(16) })

                val title = TextView(this@EoLocationPickerActivity).apply {
                    text = "Pilih lokasi operasional"
                    textSize = 16f
                    setTextColor(Color.rgb(16, 42, 67))
                }
                addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            }
            addView(topBar)

            // Search Bar & Link Input Buttons
            val toolsRow = LinearLayout(this@EoLocationPickerActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(16), 0, dp(16), dp(12))

                val searchBtn = MaterialButton(this@EoLocationPickerActivity).apply {
                    text = "🔍 Cari Alamat"
                    isAllCaps = false
                    textSize = 12f
                    cornerRadius = dp(8)
                    setOnClickListener { showSearchDialog() }
                }
                addView(searchBtn, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })

                val linkBtn = MaterialButton(this@EoLocationPickerActivity).apply {
                    text = "🔗 Tempel G-Maps"
                    isAllCaps = false
                    textSize = 12f
                    cornerRadius = dp(8)
                    setOnClickListener { showGmapsLinkDialog() }
                }
                addView(linkBtn, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) })
            }
            addView(toolsRow)
        }
        root.addView(
            topContainer,
            FrameLayout.LayoutParams(-1, -2).apply {
                gravity = Gravity.TOP
            }
        )

        // Bottom Panel
        val bottomPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(20), dp(16), dp(20), dp(20))
            elevation = dp(8).toFloat()

            val hint = TextView(this@EoLocationPickerActivity).apply {
                text = "Geser peta / cari alamat untuk menentukan lokasi"
                textSize = 13f
                setTextColor(Color.rgb(88, 105, 123))
            }
            addView(hint)

            coordText = TextView(this@EoLocationPickerActivity).apply {
                text = "Belum ada titik yang dipilih"
                textSize = 14f
                setTextColor(Color.rgb(16, 42, 67))
                setPadding(0, dp(4), 0, dp(12))
            }
            addView(coordText)

            confirmBtn = MaterialButton(this@EoLocationPickerActivity).apply {
                text = "Gunakan titik ini"
                isEnabled = false
                isAllCaps = false
                cornerRadius = dp(10)
                minHeight = dp(48)
                setOnClickListener { confirmSelection() }
            }
            addView(confirmBtn, LinearLayout.LayoutParams(-1, -2))
        }

        root.addView(
            bottomPanel,
            FrameLayout.LayoutParams(-1, -2).apply {
                gravity = Gravity.BOTTOM
            }
        )

        val initLat = intent.getDoubleExtra(EXTRA_LATITUDE, Double.NaN)
        val initLon = intent.getDoubleExtra(EXTRA_LONGITUDE, Double.NaN)

        mapView.onCreate(savedInstanceState)
        mapView.getMapAsync { map ->
            mapLibreMap = map

            val rasterStyle = Style.Builder().fromJson(
                """
                {
                  "version": 8,
                  "sources": {
                    "osm-tiles": {
                      "type": "raster",
                      "tiles": ["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],
                      "tileSize": 256,
                      "attribution": "© OpenStreetMap contributors"
                    }
                  },
                  "layers": [
                    {
                      "id": "osm-tiles-layer",
                      "type": "raster",
                      "source": "osm-tiles",
                      "minzoom": 0,
                      "maxzoom": 19
                    }
                  ]
                }
                """.trimIndent()
            )

            map.setStyle(rasterStyle) {
                if (initLat.isFinite() && initLon.isFinite() && initLat in -90.0..90.0 && initLon in -180.0..180.0) {
                    val initialLatLng = LatLng(initLat, initLon)
                    moveMapTo(initialLatLng, 15.0)
                } else {
                    // Default camera over Indonesia
                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(-6.200000, 106.816666))
                        .zoom(5.0)
                        .build()
                }

                map.addOnCameraMoveListener {
                    val center = map.cameraPosition.target
                    if (center != null) {
                        updateSelectedPoint(center)
                    }
                }
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topContainer.setPadding(0, safe.top, 0, 0)
            bottomPanel.setPadding(dp(20), dp(16), dp(20), safe.bottom + dp(20))
            insets
        }

        setContentView(root)
    }

    private fun showSearchDialog() {
        val input = EditText(this).apply {
            hint = "Contoh: Semarang, Jawa Tengah"
            setSingleLine(true)
        }

        AlertDialog.Builder(this)
            .setTitle("Cari Tempat / Alamat")
            .setView(input)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Cari") { _, _ ->
                val query = input.text.toString().trim()
                if (query.isNotBlank()) {
                    searchOsmAddress(query)
                }
            }
            .show()
    }

    private fun searchOsmAddress(query: String) {
        Toast.makeText(this, "Mencari tempat…", Toast.LENGTH_SHORT).show()
        executor.execute {
            try {
                val encoded = URLEncoder.encode(query, "UTF-8")
                val urlStr = "https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=5&countrycodes=id"
                val conn = URL(urlStr).openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.setRequestProperty("User-Agent", "ATIK-Android-App/1.0")
                conn.connectTimeout = 10_000

                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    conn.disconnect()
                    val arr = JSONArray(body)

                    if (arr.length() > 0) {
                        val items = mutableListOf<String>()
                        val points = mutableListOf<LatLng>()
                        for (i in 0 until arr.length()) {
                            val row = arr.getJSONObject(i)
                            val lat = row.optString("lat").toDoubleOrNull()
                            val lon = row.optString("lon").toDoubleOrNull()
                            val name = row.optString("display_name")
                            if (lat != null && lon != null && name.isNotBlank()) {
                                items.add(name)
                                points.add(LatLng(lat, lon))
                            }
                        }

                        if (items.isNotEmpty()) {
                            runOnUiThread {
                                AlertDialog.Builder(this)
                                    .setTitle("Pilih Hasil Pencarian")
                                    .setItems(items.toTypedArray()) { _, which ->
                                        val selected = points[which]
                                        moveMapTo(selected, 15.0)
                                        Toast.makeText(this, "Lokasi dipilih.", Toast.LENGTH_SHORT).show()
                                    }
                                    .setNegativeButton("Batal", null)
                                    .show()
                            }
                            return@execute
                        }
                    }
                }
                runOnUiThread {
                    Toast.makeText(this, "Tempat tidak ditemukan. Coba kata kunci lain atau geser pin.", Toast.LENGTH_LONG).show()
                }
            } catch (_: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "Pencarian gagal. Periksa koneksi internet.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showGmapsLinkDialog() {
        val input = EditText(this).apply {
            hint = "Tempel tautan Google Maps di sini"
            setSingleLine(true)
        }

        AlertDialog.Builder(this)
            .setTitle("Masukkan Tautan Google Maps")
            .setMessage("Mendukung tautan maps.app.goo.gl, google.com/maps?q=lat,lon, atau geo:lat,lon.")
            .setView(input)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Proses") { _, _ ->
                val link = input.text.toString().trim()
                if (link.isNotBlank()) {
                    processGmapsLink(link)
                }
            }
            .show()
    }

    private fun processGmapsLink(link: String) {
        if (!EoGmapsUrlValidator.isValidUri(link)) {
            Toast.makeText(this, "Tautan Google Maps tidak valid atau domain tidak diizinkan.", Toast.LENGTH_LONG).show()
            return
        }

        val directPoint = EoGmapsUrlValidator.parseExplicitPlaceCoordinates(link)
        if (directPoint != null) {
            moveMapTo(LatLng(directPoint.latitude, directPoint.longitude), 16.0)
            Toast.makeText(this, "Koordinat tempat ditemukan. Konfirmasi posisi pin.", Toast.LENGTH_LONG).show()
            return
        }

        if (EoGmapsUrlValidator.isAmbiguousCameraCenter(link)) {
            val centerPoint = EoGmapsUrlValidator.extractAmbiguousCameraCenter(link)
            if (centerPoint != null) {
                moveMapTo(LatLng(centerPoint.latitude, centerPoint.longitude), 16.0)
                Toast.makeText(this, "Koordinat ini adalah pusat peta (bukan tempat spesifik). Sesuaikan pin manual.", Toast.LENGTH_LONG).show()
                return
            }
        }

        Toast.makeText(this, "Mengekstrak lokasi dari tautan…", Toast.LENGTH_SHORT).show()
        executor.execute {
            try {
                val resolvedUrl = EoGmapsUrlValidator.resolveRedirects(link)
                val resolvedPoint = EoGmapsUrlValidator.parseExplicitPlaceCoordinates(resolvedUrl)

                runOnUiThread {
                    if (resolvedPoint != null) {
                        moveMapTo(LatLng(resolvedPoint.latitude, resolvedPoint.longitude), 16.0)
                        Toast.makeText(this, "Lokasi dari tautan berhasil ditemukan.", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(this, "Tidak dapat mengekstrak koordinat tempat yang spesifik. Gunakan pencarian tempat atau geser pin manual.", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (_: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "Gagal memproses tautan. Gunakan pencarian tempat atau geser pin manual.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun moveMapTo(point: LatLng, zoomLevel: Double) {
        val map = mapLibreMap ?: return
        map.cameraPosition = CameraPosition.Builder()
            .target(point)
            .zoom(zoomLevel)
            .build()
        updateSelectedPoint(point)
    }

    private fun updateSelectedPoint(point: LatLng) {
        selectedPoint = point
        coordText.text = "Koordinat: %.6f, %.6f".format(point.latitude, point.longitude)
        confirmBtn.isEnabled = true
    }

    private fun confirmSelection() {
        val point = selectedPoint ?: return
        val result = Intent().apply {
            putExtra(EXTRA_LATITUDE, point.latitude)
            putExtra(EXTRA_LONGITUDE, point.longitude)
        }
        setResult(Activity.RESULT_OK, result)
        finish()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    override fun onStart() { super.onStart(); mapView.onStart() }
    override fun onResume() { super.onResume(); mapView.onResume() }
    override fun onPause() { super.onPause(); mapView.onPause() }
    override fun onStop() { super.onStop(); mapView.onStop() }
    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); mapView.onSaveInstanceState(outState) }
    override fun onDestroy() { executor.shutdown(); super.onDestroy(); mapView.onDestroy() }
    override fun onLowMemory() { super.onLowMemory(); mapView.onLowMemory() }

    companion object {
        const val EXTRA_LATITUDE = "extra_latitude"
        const val EXTRA_LONGITUDE = "extra_longitude"
    }
}

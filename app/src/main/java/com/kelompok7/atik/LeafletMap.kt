package com.kelompok7.atik

import android.annotation.SuppressLint
import android.text.TextUtils
import android.view.MotionEvent
import android.webkit.WebView
import android.webkit.WebViewClient

object LeafletMap {

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    fun show(webView: WebView, lat: Double, lng: Double, title: String) {
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.webViewClient = WebViewClient()

        // Agar peta bisa digeser tanpa ikut menggulung halaman
        webView.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                    v.parent.requestDisallowInterceptTouchEvent(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.parent.requestDisallowInterceptTouchEvent(false)
            }
            false
        }

        val safeTitle = TextUtils.htmlEncode(title)

        val html = """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"/>
              <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
              <style>
                html, body, #map { height: 100%; margin: 0; padding: 0; }
              </style>
            </head>
            <body>
              <div id="map"></div>
              <script>
                var map = L.map('map').setView([$lat, $lng], 16);
                L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
                  maxZoom: 19,
                  attribution: '&copy; OpenStreetMap'
                }).addTo(map);
                L.marker([$lat, $lng]).addTo(map).bindPopup('$safeTitle').openPopup();
              </script>
            </body>
            </html>
        """.trimIndent()

        webView.loadDataWithBaseURL(
            "https://atik.local/", html, "text/html", "UTF-8", null
        )
    }
}
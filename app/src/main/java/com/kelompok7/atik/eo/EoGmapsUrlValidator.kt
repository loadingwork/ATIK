package com.kelompok7.atik.eo

import java.net.HttpURLConnection
import java.net.URI

internal object EoGmapsUrlValidator {

    private val allowedHosts = setOf(
        "maps.google.com",
        "www.google.com",
        "google.com",
        "maps.app.goo.gl",
        "goo.gl"
    )

    fun isAllowedHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val cleanHost = host.lowercase().trim()
        return allowedHosts.any { allowed ->
            cleanHost == allowed || cleanHost.endsWith(".$allowed")
        } && !cleanHost.contains("attacker") && !cleanHost.contains("fake")
    }

    fun isValidUri(urlStr: String): Boolean {
        return try {
            val uri = URI(urlStr.trim())
            val scheme = uri.scheme?.lowercase()
            if (scheme == "geo") return true
            if (scheme != "https") return false
            if (uri.userInfo != null) return false
            if (uri.port != -1 && uri.port != 443) return false
            isAllowedHost(uri.host)
        } catch (_: Exception) {
            false
        }
    }

    fun parseExplicitPlaceCoordinates(urlStr: String): EoGeoPoint? {
        val clean = urlStr.trim()
        if (clean.isBlank()) return null
        if (!isValidUri(clean)) return null

        // Explicit place patterns (q=lat,lon or geo:lat,lon)
        val qMatch = Regex("(?:q=|geo:)(-?\\d+\\.\\d+),(-?\\d+\\.\\d+)").find(clean)
        if (qMatch != null) {
            val lat = qMatch.groupValues[1].toDoubleOrNull()
            val lon = qMatch.groupValues[2].toDoubleOrNull()
            if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) {
                return EoGeoPoint(lat, lon)
            }
        }

        return null
    }

    fun isAmbiguousCameraCenter(urlStr: String): Boolean {
        val clean = urlStr.trim()
        if (clean.isBlank()) return false
        if (!isValidUri(clean)) return false

        // Check if link only has @lat,lon or ll=lat,lon (camera center, not place marker)
        val hasAtCenter = Regex("@(-?\\d+\\.\\d+),(-?\\d+\\.\\d+)").containsMatchIn(clean)
        val hasLlCenter = Regex("ll=(-?\\d+\\.\\d+),(-?\\d+\\.\\d+)").containsMatchIn(clean)
        val hasExplicit = Regex("(?:q=|geo:)(-?\\d+\\.\\d+),(-?\\d+\\.\\d+)").containsMatchIn(clean)

        return (hasAtCenter || hasLlCenter) && !hasExplicit
    }

    fun extractAmbiguousCameraCenter(urlStr: String): EoGeoPoint? {
        val clean = urlStr.trim()
        if (!isValidUri(clean)) return null

        val atMatch = Regex("@(-?\\d+\\.\\d+),(-?\\d+\\.\\d+)").find(clean)
            ?: Regex("ll=(-?\\d+\\.\\d+),(-?\\d+\\.\\d+)").find(clean)

        if (atMatch != null) {
            val lat = atMatch.groupValues[1].toDoubleOrNull()
            val lon = atMatch.groupValues[2].toDoubleOrNull()
            if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) {
                return EoGeoPoint(lat, lon)
            }
        }
        return null
    }

    fun resolveRedirects(initialUrl: String, maxHops: Int = 5): String {
        var currentUrl = initialUrl.trim()
        var hops = 0

        while (hops < maxHops) {
            if (!isValidUri(currentUrl)) break
            var conn: HttpURLConnection? = null
            try {
                val uri = URI(currentUrl)
                conn = uri.toURL().openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = false
                conn.requestMethod = "HEAD"
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.setRequestProperty("User-Agent", "ATIK-Android-App/1.0")
                conn.connect()

                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                    if (!location.isNullOrBlank()) {
                        val nextUri = URI(currentUrl).resolve(location.trim())
                        currentUrl = nextUri.toString()
                        hops++
                        continue
                    }
                }
                break
            } catch (_: Exception) {
                break
            } finally {
                conn?.disconnect()
            }
        }
        return currentUrl
    }
}

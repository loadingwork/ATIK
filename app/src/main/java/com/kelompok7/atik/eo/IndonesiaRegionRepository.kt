package com.kelompok7.atik.eo

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

data class RegionItem(
    val id: String,
    val name: String
)

class IndonesiaRegionRepository {

    private val cache = ConcurrentHashMap<String, List<RegionItem>>()

    private fun fetch(urlStr: String): List<RegionItem> {
        cache[urlStr]?.let { return it }

        return try {
            val url = URL(urlStr)
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("User-Agent", "ATIK-Android-App/1.0")

            if (conn.responseCode !in 200..299) return emptyList()

            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val array = if (text.trim().startsWith("{")) {
                val obj = JSONObject(text)
                obj.optJSONArray("data") ?: JSONArray()
            } else {
                JSONArray(text)
            }

            val result = mutableListOf<RegionItem>()
            for (i in 0 until array.length()) {
                val row = array.getJSONObject(i)
                val id = row.optString("id")
                val name = row.optString("name")
                if (id.isNotBlank() && name.isNotBlank()) {
                    result.add(RegionItem(id, name))
                }
            }

            cache[urlStr] = result
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun provinces(): List<RegionItem> =
        fetch("https://www.emsifa.com/api-wilayah-indonesia/v2/provinces.json")

    fun regencies(provinceId: String): List<RegionItem> =
        if (provinceId.isBlank()) emptyList()
        else fetch("https://www.emsifa.com/api-wilayah-indonesia/v2/regencies/$provinceId.json")

    fun districts(regencyId: String): List<RegionItem> =
        if (regencyId.isBlank()) emptyList()
        else fetch("https://www.emsifa.com/api-wilayah-indonesia/v2/districts/$regencyId.json")

    fun villages(districtId: String): List<RegionItem> =
        if (districtId.isBlank()) emptyList()
        else fetch("https://www.emsifa.com/api-wilayah-indonesia/v2/villages/$districtId.json")
}

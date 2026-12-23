package com.kelompok7.atik

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.data.remote.SupabaseConfig
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Memuat poster acara dari URL (Supabase Storage) dengan cache memori,
 * atau fallback ke resource lokal bila URL belum tersedia.
 */
object PosterImageLoader {

    private val cache = object : LruCache<String, Bitmap>(24) {}
    private val executor = Executors.newFixedThreadPool(4)
    private val mainHandler = Handler(Looper.getMainLooper())

    fun load(
        imageView: ImageView,
        posterUrl: String?,
        fallbackRes: Int,
        widthDp: Int = 260,
        heightDp: Int = 160
    ) {
        val url = posterUrl?.trim().orEmpty()
        imageView.tag = url

        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            if (fallbackRes != 0) {
                HomeImages.show(imageView, fallbackRes, widthDp, heightDp)
            } else {
                imageView.setImageResource(android.R.drawable.ic_menu_gallery)
            }
            return
        }

        val cached = cache.get(url)
        if (cached != null && !cached.isRecycled) {
            imageView.setPadding(0, 0, 0, 0)
            imageView.imageTintList = null
            imageView.setImageBitmap(cached)
            return
        }

        if (fallbackRes != 0) {
            HomeImages.show(imageView, fallbackRes, widthDp, heightDp)
        } else {
            imageView.setImageResource(android.R.drawable.ic_menu_gallery)
        }

        executor.execute {
            val bitmap = fetchBitmap(url) ?: return@execute
            cache.put(url, bitmap)
            mainHandler.post {
                if (imageView.tag == url) {
                    imageView.setPadding(0, 0, 0, 0)
                    imageView.imageTintList = null
                    imageView.setImageBitmap(bitmap)
                }
            }
        }
    }

    private fun fetchBitmap(urlStr: String): Bitmap? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                requestMethod = "GET"
                if (urlStr.startsWith(SupabaseConfig.PROJECT_URL) && !urlStr.contains("/storage/v1/object/public/")) {
                    setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
                    runCatching { AuthSessionStore.requireValidSession().accessToken }.getOrNull()?.let { token ->
                        setRequestProperty("Authorization", "Bearer $token")
                    }
                }
            }
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}

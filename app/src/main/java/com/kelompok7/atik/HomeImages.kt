package com.kelompok7.atik

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.widget.ImageView
import kotlin.math.roundToInt

object HomeImages {

    private val cache =
        object : LruCache<String, Bitmap>(12 * 1024 * 1024) {

            override fun sizeOf(
                key: String,
                value: Bitmap
            ): Int = value.byteCount
        }

    fun show(
        view: ImageView,
        resource: Int,
        widthDp: Int,
        heightDp: Int
    ) {
        load(
            view = view,
            resource = resource,
            widthDp = widthDp,
            heightDp = heightDp,
            cropAlpha = false
        )
    }

    fun logo(view: ImageView) {
        load(
            view = view,
            resource = R.drawable.logo,
            widthDp = 180,
            heightDp = 90,
            cropAlpha = true
        )
    }

    private fun load(
        view: ImageView,
        resource: Int,
        widthDp: Int,
        heightDp: Int,
        cropAlpha: Boolean
    ) {
        val density = view.resources.displayMetrics.density

        val width = (widthDp * density)
            .roundToInt()
            .coerceAtLeast(1)

        val height = (heightDp * density)
            .roundToInt()
            .coerceAtLeast(1)

        val key = "$resource:$width:$height:$cropAlpha"

        cache.get(key)?.let {
            view.setImageBitmap(it)
            return
        }

        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
            inScaled = false
        }

        BitmapFactory.decodeResource(
            view.resources,
            resource,
            bounds
        )

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            view.setImageResource(resource)
            return
        }

        var sample = 1

        while (
            bounds.outWidth / (sample * 2) >= width &&
            bounds.outHeight / (sample * 2) >= height
        ) {
            sample *= 2
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inScaled = false
        }

        val decoded = BitmapFactory.decodeResource(
            view.resources,
            resource,
            options
        ) ?: return

        val result = if (cropAlpha && decoded.hasAlpha()) {
            trimTransparentMargin(decoded)
        } else {
            decoded
        }

        cache.put(key, result)
        view.setImageBitmap(result)
    }

    private fun trimTransparentMargin(
        bitmap: Bitmap
    ): Bitmap {
        val pixels = IntArray(bitmap.width * bitmap.height)

        bitmap.getPixels(
            pixels,
            0,
            bitmap.width,
            0,
            0,
            bitmap.width,
            bitmap.height
        )

        var left = bitmap.width
        var top = bitmap.height
        var right = -1
        var bottom = -1

        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val alpha =
                    pixels[y * bitmap.width + x] ushr 24

                if (alpha > 24) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }

        return if (right >= left && bottom >= top) {
            Bitmap.createBitmap(
                bitmap,
                left,
                top,
                right - left + 1,
                bottom - top + 1
            )
        } else {
            bitmap
        }
    }
}
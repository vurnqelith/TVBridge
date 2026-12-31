package com.tvbridge.launcher.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Synthesizes crisp 320x180 TV banners for mobile apps that do not ship a native Leanback banner,
 * extracting the dominant color palette from the app icon via AndroidX Palette.
 * Also scales/caches native banners for consistent rendering on 10-foot displays.
 */
class BannerGenerator(private val context: Context) {

    companion object {
        const val BANNER_WIDTH = 320
        const val BANNER_HEIGHT = 180
        private const val CACHE_DIR_NAME = "tv_banners"
        private const val MAX_MEMORY_CACHE_KB = 16 * 1024 // 16 MB LRU bitmap cache
    }

    private val cacheDir: File by lazy {
        File(context.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
    }

    private val memoryCache = object : LruCache<String, Bitmap>(MAX_MEMORY_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun getOrCreateBanner(
        packageName: String,
        versionCodeLong: Long,
        appLabel: String,
        nativeBanner: Drawable?,
        appIcon: Drawable
    ): Bitmap {
        val cacheKey = "${packageName}_v${versionCodeLong}"
        memoryCache.get(cacheKey)?.let { return it }

        val cacheFile = File(cacheDir, "${sanitizeFileName(cacheKey)}.png")
        if (cacheFile.exists() && cacheFile.length() > 0L) {
            val decoded = BitmapFactory.decodeFile(cacheFile.absolutePath)
            if (decoded != null) {
                memoryCache.put(cacheKey, decoded)
                return decoded
            }
        }

        val generated = if (nativeBanner != null) {
            renderNativeBanner(nativeBanner)
        } else {
            synthesizeMobileBanner(appLabel, appIcon)
        }

        runCatching {
            FileOutputStream(cacheFile).use { out ->
                generated.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
        }

        memoryCache.put(cacheKey, generated)
        return generated
    }

    fun invalidatePackage(packageName: String) {
        val prefix = "${packageName}_v"
        val snapshot = memoryCache.snapshot()
        snapshot.keys.filter { it.startsWith(prefix) }.forEach { memoryCache.remove(it) }
        val sanitizedPrefix = sanitizeFileName(prefix)
        cacheDir.listFiles()?.forEach { file ->
            if (file.name.startsWith(sanitizedPrefix)) {
                file.delete()
            }
        }
    }

    fun clearAllCaches() {
        memoryCache.evictAll()
        cacheDir.listFiles()?.forEach { it.delete() }
    }

    private fun renderNativeBanner(banner: Drawable): Bitmap {
        val output = Bitmap.createBitmap(BANNER_WIDTH, BANNER_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.parseColor("#0D1322"))

        val intrinsicW = banner.intrinsicWidth.takeIf { it > 0 } ?: BANNER_WIDTH
        val intrinsicH = banner.intrinsicHeight.takeIf { it > 0 } ?: BANNER_HEIGHT

        val scaleX = BANNER_WIDTH.toFloat() / intrinsicW.toFloat()
        val scaleY = BANNER_HEIGHT.toFloat() / intrinsicH.toFloat()
        val scale = maxOf(scaleX, scaleY)

        val drawW = (intrinsicW * scale).toInt()
        val drawH = (intrinsicH * scale).toInt()
        val left = (BANNER_WIDTH - drawW) / 2
        val top = (BANNER_HEIGHT - drawH) / 2

        banner.setBounds(left, top, left + drawW, top + drawH)
        banner.draw(canvas)
        return output
    }

    private fun synthesizeMobileBanner(appLabel: String, appIcon: Drawable): Bitmap {
        val iconBitmap = drawableToBitmap(appIcon, 160, 160)
        val palette = Palette.from(iconBitmap).maximumColorCount(16).generate()

        val rawPrimary = palette.getVibrantColor(
            palette.getDominantColor(
                palette.getMutedColor(Color.parseColor("#1E3A5F"))
            )
        )
        val rawSecondary = palette.getDarkVibrantColor(
            palette.getDarkMutedColor(darkenColor(rawPrimary, 0.45f))
        )
        val accentColor = palette.getLightVibrantColor(
            palette.getVibrantColor(lightenColor(rawPrimary, 0.3f))
        )

        val bgStart = ColorUtils.blendARGB(rawPrimary, Color.parseColor("#0B1020"), 0.58f)
        val bgEnd = ColorUtils.blendARGB(rawSecondary, Color.parseColor("#070A12"), 0.72f)

        val output = Bitmap.createBitmap(BANNER_WIDTH, BANNER_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        // 1. Diagonal gradient background derived from dominant icon colors
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f,
                BANNER_WIDTH.toFloat(), BANNER_HEIGHT.toFloat(),
                bgStart, bgEnd,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, BANNER_WIDTH.toFloat(), BANNER_HEIGHT.toFloat(), bgPaint)

        // 2. Soft radial ambient spotlight behind centered icon
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                BANNER_WIDTH / 2f,
                BANNER_HEIGHT * 0.40f,
                115f,
                intArrayOf(
                    ColorUtils.setAlphaComponent(accentColor, 105),
                    ColorUtils.setAlphaComponent(rawPrimary, 40),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, BANNER_WIDTH.toFloat(), BANNER_HEIGHT.toFloat(), glowPaint)

        // 3. Subtle geometric diagonal sheen lines
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(Color.WHITE, 14)
            strokeWidth = 1.5f
        }
        canvas.drawLine(0f, BANNER_HEIGHT * 0.85f, BANNER_WIDTH.toFloat(), BANNER_HEIGHT * 0.25f, sheenPaint)
        canvas.drawLine(0f, BANNER_HEIGHT * 0.92f, BANNER_WIDTH.toFloat(), BANNER_HEIGHT * 0.32f, sheenPaint)

        // 4. Elevated rounded plate behind the centered app icon
        val iconSize = 78f
        val iconLeft = (BANNER_WIDTH - iconSize) / 2f
        val iconTop = 26f
        val iconRect = RectF(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize)

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(Color.BLACK, 115)
        }
        val plateRect = RectF(iconLeft - 8f, iconTop - 8f, iconLeft + iconSize + 8f, iconTop + iconSize + 8f)
        canvas.drawRoundRect(
            RectF(plateRect.left, plateRect.top + 5f, plateRect.right, plateRect.bottom + 5f),
            24f, 24f, shadowPaint
        )

        val platePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(Color.WHITE, 26)
        }
        canvas.drawRoundRect(plateRect, 22f, 22f, platePaint)

        val plateBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
            color = ColorUtils.setAlphaComponent(Color.WHITE, 55)
        }
        canvas.drawRoundRect(plateRect, 22f, 22f, plateBorder)

        // 5. Draw crisp scaled icon centered inside plate
        val srcRect = Rect(0, 0, iconBitmap.width, iconBitmap.height)
        val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(iconBitmap, srcRect, iconRect, iconPaint)

        // 6. Subtle bottom dark scrim so title is always legible
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, BANNER_HEIGHT * 0.62f,
                0f, BANNER_HEIGHT.toFloat(),
                Color.TRANSPARENT,
                ColorUtils.setAlphaComponent(Color.BLACK, 175),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, BANNER_HEIGHT * 0.62f, BANNER_WIDTH.toFloat(), BANNER_HEIGHT.toFloat(), scrimPaint)

        // 7. Crisp centered app title
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(4f, 0f, 1.5f, ColorUtils.setAlphaComponent(Color.BLACK, 200))
        }
        val fittedTitle = ellipsizeText(appLabel.trim().ifEmpty { "App" }, titlePaint, BANNER_WIDTH - 28f)
        canvas.drawText(fittedTitle, BANNER_WIDTH / 2f, 152f, titlePaint)

        // 8. Slim accent bar along top edge referencing icon palette
        val topAccent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, BANNER_WIDTH.toFloat(), 0f,
                ColorUtils.setAlphaComponent(accentColor, 220),
                ColorUtils.setAlphaComponent(rawPrimary, 160),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, BANNER_WIDTH.toFloat(), 4f, topAccent)

        if (iconBitmap != (appIcon as? BitmapDrawable)?.bitmap) {
            iconBitmap.recycle()
        }
        return output
    }

    private fun drawableToBitmap(drawable: Drawable, targetW: Int, targetH: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            val existing = drawable.bitmap
            if (existing.width <= targetW * 2 && existing.height <= targetH * 2) {
                return existing
            }
            return Bitmap.createScaledBitmap(existing, targetW, targetH, true)
        }

        val width = drawable.intrinsicWidth.takeIf { it > 0 }?.let { min(it, targetW * 2) } ?: targetW
        val height = drawable.intrinsicHeight.takeIf { it > 0 }?.let { min(it, targetH * 2) } ?: targetH
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + ellipsis
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[2] = (hsv[2] * factor).coerceIn(0f, 1f)
        return Color.HSVToColor(hsv)
    }

    private fun lightenColor(color: Int, amount: Float): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[1] = (hsv[1] * (1f - amount * 0.4f)).coerceIn(0f, 1f)
        hsv[2] = (hsv[2] + (1f - hsv[2]) * amount).coerceIn(0f, 1f)
        return Color.HSVToColor(hsv)
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    }
}

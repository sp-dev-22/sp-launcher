package com.example.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.Color
import com.example.data.model.ImageWallpaperSource
import com.example.data.model.ImageWallpapers
import com.example.util.DownloadedWallpapers
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v1.37.0 (§30): reads the three colour roles — Dark, Lite, Lighter —
 * from the current wallpaper, so the theme colours follow the
 * wallpaper instead of a fixed palette.
 *
 * How: the wallpaper is decoded tiny (at most 64x64, sampled — cheap
 * on Android 12 Go, no new dependency), its pixels vote for a hue with
 * saturated pixels voting loudest, and the winning hue family becomes
 * the three roles at deep / mid / accent lightness. A grey or
 * near-grey wallpaper honestly yields neutral roles. Any failure
 * (missing file, unreadable gallery URI) returns null and the caller
 * keeps [NEUTRAL_SHADES] — never a crash, never a broken colour.
 *
 * Blocking file IO — call from an IO dispatcher, once per wallpaper
 * change (LauncherViewModel watches the selection flow).
 */
object WallpaperThemeColors {

    /** The roles for a stored wallpaper selection, or null for none/unreadable. */
    fun shadesForSelection(context: Context, selection: String): ThemeShades? {
        val bitmap = try {
            when (val source = ImageWallpapers.resolve(selection)) {
                is ImageWallpaperSource.None -> return null
                is ImageWallpaperSource.Downloaded ->
                    decodeFile(DownloadedWallpapers.file(context, source.filename).absolutePath)
                is ImageWallpaperSource.Gallery -> decodeUri(context, Uri.parse(source.uri))
            }
        } catch (_: Exception) {
            null
        } ?: return null
        return try {
            val small = if (bitmap.width > 64 || bitmap.height > 64) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    min(64, bitmap.width).coerceAtLeast(1),
                    min(64, bitmap.height).coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }
            val pixels = IntArray(small.width * small.height)
            small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
            if (small !== bitmap) small.recycle()
            shadesFromPixels(pixels)
        } catch (_: Exception) {
            null
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * The three roles from raw ARGB pixels. Pure maths (no Android
     * calls), so it is unit-testable: saturated pixels vote for their
     * hue, the winning hue's average saturation sets how colourful the
     * roles are, and Dark / Lite / Lighter are that family at deep /
     * mid / accent lightness.
     */
    fun shadesFromPixels(pixels: IntArray): ThemeShades? {
        if (pixels.isEmpty()) return null
        // 36 hue buckets of 10 degrees; weight = saturation squared, so
        // a small vivid subject beats a large washed-out background.
        val votes = DoubleArray(36)
        var satSum = 0.0
        var satWeight = 0.0
        var count = 0
        for (pixel in pixels) {
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha < 128) continue
            val color = Color(
                red = ((pixel shr 16) and 0xFF) / 255f,
                green = ((pixel shr 8) and 0xFF) / 255f,
                blue = (pixel and 0xFF) / 255f
            )
            val (hue, sat, light) = color.hsl()
            count++
            // Near-black and near-white pixels carry no usable hue.
            if (light < 0.04f || light > 0.96f) continue
            val weight = (sat * sat).toDouble()
            votes[((hue / 10f).toInt()).coerceIn(0, 35)] += weight
            satSum += sat * weight
            satWeight += weight
        }
        if (count == 0) return null

        // Smooth over neighbours so a hue straddling a bucket edge
        // still wins as one family, then take the strongest bucket.
        var bestBucket = -1
        var bestVotes = 0.0
        for (i in votes.indices) {
            val smoothed = votes[i] +
                0.5 * votes[(i + 35) % 36] + 0.5 * votes[(i + 1) % 36]
            if (smoothed > bestVotes) {
                bestVotes = smoothed
                bestBucket = i
            }
        }
        // No saturated colour anywhere: a grey wallpaper, neutral roles.
        if (bestBucket < 0 || bestVotes <= 0.0 || satWeight <= 0.0) return NEUTRAL_SHADES

        // Circular mean of the winning family (its bucket ± neighbours),
        // so the roles sit on the wallpaper's actual hue, not a bucket edge.
        var sinSum = 0.0
        var cosSum = 0.0
        for (pixel in pixels) {
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha < 128) continue
            val color = Color(
                red = ((pixel shr 16) and 0xFF) / 255f,
                green = ((pixel shr 8) and 0xFF) / 255f,
                blue = (pixel and 0xFF) / 255f
            )
            val (hue, sat, light) = color.hsl()
            if (light < 0.04f || light > 0.96f || sat < 0.15f) continue
            val bucket = ((hue / 10f).toInt()).coerceIn(0, 35)
            val distance = min(abs(bucket - bestBucket), 36 - abs(bucket - bestBucket))
            if (distance > 2) continue
            val weight = (sat * sat).toDouble()
            val radians = Math.toRadians(hue.toDouble())
            sinSum += sin(radians) * weight
            cosSum += cos(radians) * weight
        }
        val hue = if (sinSum == 0.0 && cosSum == 0.0) {
            bestBucket * 10f + 5f
        } else {
            var degrees = Math.toDegrees(kotlin.math.atan2(sinSum, cosSum)).toFloat()
            if (degrees < 0f) degrees += 360f
            degrees
        }

        val avgSat = (satSum / satWeight).toFloat()
        // Roles stay recognisably the wallpaper's colour without
        // turning neon: saturation is floored so a muted wallpaper
        // still tints the UI, and capped so a vivid one stays calm.
        val roleSat = avgSat.coerceIn(0.35f, 0.85f)
        return ThemeShades(
            dark = hslColor(hue, min(roleSat, 0.65f), 0.06f),
            lite = hslColor(hue, min(roleSat, 0.70f), 0.20f),
            lighter = hslColor(hue, roleSat, 0.72f)
        )
    }

    private fun decodeFile(path: String): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight)
        }
        return BitmapFactory.decodeFile(path, options)
    }

    private fun decodeUri(context: Context, uri: Uri): Bitmap? {
        // One seekable descriptor serves both passes, like the gallery
        // import — some photo-picker providers do not serve two opens.
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor, null, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight)
            }
            return BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor, null, options)
        }
        return null
    }

    private fun sampleSize(width: Int, height: Int): Int {
        var sample = 1
        while (max(width, height) / sample > 128) sample *= 2
        return sample
    }
}

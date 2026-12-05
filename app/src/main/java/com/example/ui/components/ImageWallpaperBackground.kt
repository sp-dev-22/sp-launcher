package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.data.model.ImageWallpaperSource
import java.io.File

/**
 * The image wallpaper behind the Home screen (v1.34.0, §17): a
 * downloaded website wallpaper or a gallery picture, full-screen
 * (cropped), in BOTH light and dark mode (unlike CSS wallpapers, which
 * are dark-only). v1.34.2: bundled pre-sets are gone — there is no
 * drawable-backed wallpaper any more.
 * Coil loads the picture (a file or a content:// gallery URI)
 * downsampled to the screen, so a big gallery photo never eats RAM.
 *
 * A subtle scrim keeps icons and text readable — dark in dark mode,
 * light in light mode (dark text needs a light scrim, light text a dark
 * one). It is heavier at the top (clock) and bottom (favorites bar) and
 * lighter in the middle, so the picture still shows. v1.35.1: the middle
 * is a touch stronger than before (0.10 dark / 0.15 light) — the phone
 * test showed a big quote wallpaper's text punching straight through
 * the transparent widgets in the middle of the screen. A gallery
 * picture that can no longer be read (deleted, permission revoked)
 * simply shows nothing — image and scrim hide together, instead of a
 * dimmed plain screen.
 */
@Composable
fun ImageWallpaperBackground(
    source: ImageWallpaperSource,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    /** filesDir/wallpapers/ — where downloaded website wallpapers live (v1.34.1). */
    downloadedDir: File? = null
) {
    var loadFailed by remember(source) { mutableStateOf(false) }
    if (source is ImageWallpaperSource.None || loadFailed) return
    val model: Any = when (source) {
        is ImageWallpaperSource.Gallery -> source.uri
        is ImageWallpaperSource.Downloaded -> {
            val dir = downloadedDir ?: return
            File(dir, source.filename)
        }
        is ImageWallpaperSource.None -> return
    }
    Box(modifier = modifier.fillMaxSize()) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onError = { loadFailed = true },
            onSuccess = { loadFailed = false },
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        if (isDarkTheme) {
                            listOf(
                                Color.Black.copy(alpha = 0.20f),
                                Color.Black.copy(alpha = 0.10f),
                                Color.Black.copy(alpha = 0.22f)
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.30f),
                                Color.White.copy(alpha = 0.15f),
                                Color.White.copy(alpha = 0.30f)
                            )
                        }
                    )
                )
        )
    }
}

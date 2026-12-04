package com.example.ui.components

import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.CssWallpapers

/**
 * The CSS wallpaper behind the Home screen (v1.33.0, §14): one WebView
 * painting the wallpaper's CSS full-screen. Android has no native CSS
 * renderer, and the pre-set CSS uses multi-layer gradients/patterns that a
 * Compose-brush parser could not render — so the WebView is the rendering
 * engine. It is recreated only when the CSS changes (key), so scrolling and
 * recomposition never reload the page. JavaScript is off, file/content
 * access is off and network loads are blocked, so the page cannot fetch
 * anything; the CSS itself is validated on save (CssWallpapers.validateCss)
 * and never loads external resources. No internet, no new permission.
 */
@Composable
fun CssWallpaperBackground(css: String, modifier: Modifier = Modifier) {
    key(css) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.blockNetworkLoads = true
                    settings.cacheMode = WebSettings.LOAD_NO_CACHE
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    loadDataWithBaseURL(
                        null,
                        CssWallpapers.buildWallpaperHtml(css),
                        "text/html",
                        "utf-8",
                        null
                    )
                }
            },
            onRelease = { it.destroy() },
            modifier = modifier.fillMaxSize()
        )
    }
}

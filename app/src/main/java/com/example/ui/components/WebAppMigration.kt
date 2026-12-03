package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import org.json.JSONTokener

/**
 * One-time WebView → native migration (v1.28.0): the v1.27.0 HTML apps
 * stored their data in WebView localStorage under the origin
 * https://sp-launcher.local/ (keys `family_recharge_v2` and
 * `pinkpenny_v3`). Deleting the HTML assets does not delete that
 * localStorage, so this hidden WebView loads a blank page at the same
 * origin, reads both keys and hands them to [onResult] (null when a key
 * was never set — a user who never opened the HTML apps has nothing to
 * migrate). The caller saves whatever parses and marks the migration
 * attempted either way, so this runs exactly once.
 *
 * Best effort by design: if the WebView cannot read the keys at all (or
 * takes longer than 10 seconds), [onResult] is still called with nulls
 * and the old WebView data simply stays unread — the native apps start
 * empty and the user re-enters or imports a JSON backup instead.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebAppDataMigration(onResult: (rechargeJson: String?, expenseJson: String?) -> Unit) {
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(10_000)
        if (!done) {
            done = true
            onResult(null, null)
        }
    }
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) {
                        if (done) return
                        done = true
                        view.evaluateJavascript("localStorage.getItem('family_recharge_v2')") { r1 ->
                            view.evaluateJavascript("localStorage.getItem('pinkpenny_v3')") { r2 ->
                                onResult(unquoteJsString(r1), unquoteJsString(r2))
                            }
                        }
                    }
                }
                loadDataWithBaseURL(
                    "https://sp-launcher.local/",
                    "<html><body></body></html>",
                    "text/html", "UTF-8", null
                )
            }
        },
        onRelease = { webView ->
            webView.stopLoading()
            webView.destroy()
        },
        modifier = Modifier.size(1.dp).testTag("webapp_migration_view")
    )
}

/** evaluateJavascript returns a JSON-encoded string, or the literal "null". */
private fun unquoteJsString(raw: String?): String? {
    if (raw == null || raw == "null") return null
    return try {
        JSONTokener(raw).nextValue() as? String
    } catch (_: Exception) {
        null
    }
}

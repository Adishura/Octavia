package com.adishura.octavia.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AColor
import android.view.MotionEvent
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView

private fun Color.css(): String {
    val argb = toArgb()
    return String.format("#%06X", 0xFFFFFF and argb)
}

/**
 * Shows GitHub-rendered HTML (README or any .md file) styled with the current MD3 colours.
 * [baseUrl] makes relative image paths load from raw.githubusercontent.com.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlView(html: String, baseUrl: String, modifier: Modifier = Modifier, pull: PullState? = null) {
    val c = MaterialTheme.colorScheme
    val css = """
        <style>
          :root { color-scheme: light dark; }
          body { font-family: sans-serif; font-size: 15px; line-height: 1.6; margin: 16px;
                 color: ${c.onSurface.css()}; background: ${c.surface.css()}; word-wrap: break-word; }
          a { color: ${c.primary.css()}; text-decoration: none; }
          h1, h2 { border-bottom: 1px solid ${c.outlineVariant.css()}; padding-bottom: .3em; }
          img { max-width: 100%; height: auto; }
          pre, code { font-family: monospace; font-size: 13px; background: ${c.surfaceContainerHigh.css()};
                      border-radius: 8px; }
          code { padding: 2px 5px; }
          pre { padding: 12px; overflow-x: auto; }
          pre code { padding: 0; background: none; }
          table { border-collapse: collapse; display: block; overflow-x: auto; }
          th, td { border: 1px solid ${c.outlineVariant.css()}; padding: 6px 12px; }
          blockquote { margin: 0; padding: 0 1em; color: ${c.onSurfaceVariant.css()};
                       border-left: 4px solid ${c.primary.css()}; }
          hr { border: none; border-top: 1px solid ${c.outlineVariant.css()}; }
          .anchor, .octicon { display: none; }
        </style>
    """.trimIndent()
    val page = "<!DOCTYPE html><html><head><meta name='viewport' content='width=device-width, initial-scale=1'>$css</head><body>$html</body></html>"
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PullWebView(ctx, pull).apply {
                setBackgroundColor(AColor.TRANSPARENT)
                settings.javaScriptEnabled = false
                settings.loadWithOverviewMode = true
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        openUrl(ctx, request.url.toString())
                        return true
                    }
                }
            }
        },
        // Only reload when the page actually changed, not on every recomposition.
        update = {
            if (it.tag != page) {
                it.tag = page
                it.loadDataWithBaseURL(baseUrl, page, "text/html", "utf-8", null)
            }
        },
        onRelease = { it.destroy() },
    )
}

/**
 * WebView that hands a downward drag at the very top of the page to [pull],
 * so pull-to-refresh works on the README too.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
private class PullWebView(context: android.content.Context, private val pull: PullState?) : WebView(context) {
    private var lastY = 0f
    private var pulling = false

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val p = pull ?: return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { lastY = event.y; pulling = false }
            MotionEvent.ACTION_MOVE -> {
                val dy = event.y - lastY
                lastY = event.y
                val atTop = !canScrollVertically(-1)
                if (atTop && (dy > 0 || pulling)) {
                    p.drag(dy)
                    val nowPulling = p.distance > 0f
                    if (nowPulling && !pulling) {
                        // Stop the WebView treating this gesture as a tap or scroll.
                        val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
                        super.onTouchEvent(cancel)
                        cancel.recycle()
                    }
                    if (nowPulling) { pulling = true; return true }
                    if (pulling) {
                        // Pulled back to zero: hand the gesture back to the page.
                        pulling = false
                        val down = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_DOWN }
                        super.onTouchEvent(down)
                        down.recycle()
                        return true
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (pulling) {
                    pulling = false
                    p.release()
                    return true
                }
            }
        }
        return super.onTouchEvent(event)
    }
}

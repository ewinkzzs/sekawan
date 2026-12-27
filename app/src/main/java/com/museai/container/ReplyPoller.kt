package com.museai.container

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import org.json.JSONTokener
import kotlin.coroutines.resume

/** The newest reply on a muse.ai page. [path] tells one conversation from another. */
internal data class ReplySnapshot(val path: String, val text: String, val approvals: Int?) {
    val signature: String get() = "${text.length}:${text.hashCode()}"
}

/** Remembers the last reply seen in each conversation, so the same reply is never announced twice. */
internal class SeenReplies(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("muse_seen_replies", Context.MODE_PRIVATE)

    /**
     * Stores [snapshot] and returns true when it holds a reply not seen before. A conversation met for the
     * first time only sets the starting point: its old messages are not news.
     */
    fun record(accountId: String, snapshot: ReplySnapshot): Boolean {
        val key = "$accountId|${snapshot.path}"
        val previous = prefs.getString(key, null)
        if (previous == snapshot.signature) return false
        prefs.edit().putString(key, snapshot.signature).apply()
        return previous != null
    }

    fun forget(accountId: String) {
        val edit = prefs.edit()
        prefs.all.keys.filter { it.startsWith("$accountId|") }.forEach(edit::remove)
        edit.apply()
    }
}

/** Loads one account in a short-lived WebView without a window, reads its newest reply, and closes it. */
internal class ReplyPoller(private val context: Context) {
    private val profiles = MuseWebViewManager()

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun poll(accountId: String): ReplySnapshot? {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return null
        var alive = true
        val webView = WebView(context)
        try {
            profiles.bindIsolatedProfile(webView, accountId)
            webView.settings.javaScriptEnabled = true
            webView.settings.domStorageEnabled = true
            webView.settings.allowFileAccess = false
            webView.settings.loadsImagesAutomatically = false
            webView.settings.mediaPlaybackRequiresUserGesture = true
            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean =
                    !MuseOrigin.isMuseUrl(request?.url?.toString())

                override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                    alive = false
                    return true
                }
            }
            // The page needs a phone-sized viewport to lay out its messages.
            webView.measure(
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2200, View.MeasureSpec.EXACTLY)
            )
            webView.layout(0, 0, 1080, 2200)
            webView.onResume()
            webView.loadUrl("https://muse.ai/")

            var last: ReplySnapshot? = null
            repeat(MAX_READS) {
                delay(READ_INTERVAL_MS)
                if (!alive) return null
                val now = read(webView)
                // Two equal reads in a row mean the reply is no longer being written.
                if (now != null && now == last) return now
                last = now
            }
            return null
        } finally {
            webView.stopLoading()
            webView.destroy()
        }
    }

    companion object {
        private const val READ_INTERVAL_MS = 3_000L
        private const val MAX_READS = 12

        suspend fun read(webView: WebView): ReplySnapshot? {
            if (!MuseOrigin.isMuseUrl(webView.url)) return null
            return suspendCancellableCoroutine { done ->
                webView.evaluateJavascript(SNAPSHOT_JS) { raw -> if (done.isActive) done.resume(parse(raw)) }
            }
        }

        internal fun parse(raw: String?): ReplySnapshot? = runCatching {
            val inner = JSONTokener(raw ?: return null).nextValue() as? String ?: return null
            val obj = JSONObject(inner)
            val text = obj.getString("text")
            if (text.isBlank()) return null
            ReplySnapshot(obj.getString("path"), text, if (obj.isNull("approvals")) null else obj.getInt("approvals"))
        }.getOrNull()

        internal val SNAPSHOT_JS = """
            (function() {
              var nodes = document.querySelectorAll(
                '[data-message-item][data-message-role="assistant"], [data-message-author-role="assistant"], ' +
                '[data-testid*="assistant-message" i], [aria-label*="Assistant message" i], [data-role="assistant"]');
              if (!nodes.length) return null;
              var last = nodes[nodes.length - 1];
              var text = String(last.innerText || last.textContent || '').replace(/\s+/g, ' ').trim();
              var panel = document.querySelector('[data-testid="hatch-status-panel-sliding-surface"]');
              var found = panel ? (panel.innerText || '').match(/Approvals?\s*\(?(\d+)\)?/i) : null;
              return JSON.stringify({
                path: location.pathname, text: text.slice(0, 4000), approvals: found ? parseInt(found[1], 10) : null
              });
            })()
        """.trimIndent()
    }
}

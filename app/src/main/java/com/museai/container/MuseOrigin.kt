package com.museai.container

import java.net.URI

/** Exact host checks. Substring checks would also accept "muse.ai.evil.com" or "evil.com/?x=muse.ai". */
internal object MuseOrigin {
    val ALLOWED_ORIGIN_RULES: Set<String> = setOf("https://muse.ai", "https://*.muse.ai")

    fun isMuseUrl(url: String?): Boolean {
        val uri = runCatching { URI(url?.trim().orEmpty().substringBefore('#').substringBefore('?')) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        return host == "muse.ai" || host.endsWith(".muse.ai")
    }
}

/** How many accounts may stay loaded at once. Each WebView renderer costs roughly 150 to 300 MB. */
internal fun maxWarmWebViews(totalRamBytes: Long, isLowRamDevice: Boolean): Int {
    val gb = totalRamBytes / (1024.0 * 1024.0 * 1024.0)
    return when {
        isLowRamDevice || gb < 3.5 -> 2
        gb < 5.5 -> 3
        gb < 7.5 -> 4
        else -> 6
    }
}

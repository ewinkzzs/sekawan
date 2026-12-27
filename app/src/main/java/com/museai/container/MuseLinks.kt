package com.museai.container

import java.net.URI

/** muse.ai addresses this app opens directly. */
internal object MuseLinks {
    /** Muse Network: the people and Muses an account is connected to. */
    const val NETWORK_URL = "https://muse.ai/connections"

    private val urlPattern = Regex("""https://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val invitePaths = listOf("/invite/", "/p/", "/peer/accept", "/hatch/peer/accept", "/games/invite/")
    private val sharedPaths = listOf("/connection-space/", "/space/", "/shared-agents/", "/s/", "/share/")

    /** First muse.ai link in shared or pasted text. Keeps the part after '#', which carries the invite key. */
    fun find(text: String?): String? =
        urlPattern.findAll(text.orEmpty())
            .map { it.value.trimEnd('.', ',', ')', ']', '!', '?', ';') }
            .firstOrNull { (isInvite(it) || isShared(it)) }

    fun isInvite(url: String?): Boolean = matches(url, invitePaths)

    fun isShared(url: String?): Boolean = matches(url, sharedPaths)

    /** Pages worth visiting once, never worth restoring as "the last chat". */
    fun isOneOff(url: String?): Boolean = isInvite(url) || path(url) == "/connections"

    /** Pages where a typed message would be lost or would reach another Muse. */
    fun isOutsideChat(url: String?): Boolean = isOneOff(url) || matches(url, listOf("/connection-space/"))

    private fun matches(url: String?, prefixes: List<String>): Boolean {
        val path = path(url) ?: return false
        return prefixes.any { path.startsWith(it) && (path.length > it.length || !it.endsWith("/")) }
    }

    private fun path(url: String?): String? =
        if (!MuseOrigin.isMuseUrl(url)) null
        else runCatching { URI(url!!.trim().substringBefore('#').substringBefore('?')).path }.getOrNull()
}

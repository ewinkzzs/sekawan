package com.museai.container

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * On-device storage for the group room. Used whenever no Space server is configured,
 * so the group chat works offline-first and its transcript never leaves the phone.
 */
internal class LocalSpaceStore(private val file: File) {
    private val mutex = Mutex()
    private var cache: List<SpaceMessage>? = null
    private var nextId = 1L

    suspend fun fetch(afterId: Long): List<SpaceMessage> = locked { it.filter { m -> m.id > afterId } }

    suspend fun post(sender: String, text: String, mentions: List<String>, role: String): SpaceMessage =
        locked { current ->
            val message = SpaceMessage(
                id = nextId++,
                sender = sender.ifBlank { "Anda" },
                role = if (role == "agent") "agent" else "user",
                text = text,
                mentions = mentions,
                createdAt = System.currentTimeMillis()
            )
            persist((current + message).takeLast(MAX_MESSAGES))
            message
        }

    suspend fun delete(id: Long) = locked { current -> persist(current.filterNot { it.id == id }) }

    suspend fun clear() = locked { persist(emptyList()) }

    private suspend fun <T> locked(block: (List<SpaceMessage>) -> T): T = withContext(Dispatchers.IO) {
        mutex.withLock { block(cache ?: load().also { cache = it }) }
    }

    private fun load(): List<SpaceMessage> {
        if (!file.exists()) return emptyList()
        val root = runCatching { JSONObject(file.readText()) }.getOrElse {
            // Keep the unreadable file for recovery instead of overwriting it on the next post.
            file.renameTo(File(file.path + ".corrupt"))
            return emptyList()
        }
        val arr = root.optJSONArray("messages") ?: JSONArray()
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val mentions = o.optJSONArray("mentions") ?: JSONArray()
            SpaceMessage(
                id = o.optLong("id"),
                sender = o.optString("sender"),
                role = o.optString("role"),
                text = o.optString("text"),
                mentions = (0 until mentions.length()).map { mentions.optString(it) },
                createdAt = o.optLong("createdAt")
            )
        }
        nextId = maxOf(root.optLong("nextId", 1L), (list.maxOfOrNull { it.id } ?: 0L) + 1L)
        return list
    }

    private fun persist(messages: List<SpaceMessage>) {
        val arr = JSONArray()
        messages.forEach { m ->
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("sender", m.sender)
                    .put("role", m.role)
                    .put("text", m.text)
                    .put("mentions", JSONArray(m.mentions))
                    .put("createdAt", m.createdAt)
            )
        }
        val tmp = File(file.path + ".tmp")
        tmp.writeText(JSONObject().put("nextId", nextId).put("messages", arr).toString())
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
        cache = messages
    }

    private companion object {
        const val MAX_MESSAGES = 200
    }
}

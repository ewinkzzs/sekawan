package com.museai.container

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.museai.container.ui.MuseAccount
import com.museai.container.ui.MuseUsageQuota
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class StorageTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("muse_multi_accounts", Context.MODE_PRIVATE)

    @Test fun accountsRoundTrip() {
        val repo = AccountRepository(context)
        val list = listOf(
            MuseAccount(id = "a", label = "A", unreadCount = 2, usageQuota = MuseUsageQuota(weeklyUsedPercent = 12)),
            MuseAccount(id = "b", label = "B")
        )
        repo.saveAccounts(list)
        assertEquals(list, repo.loadAccounts())
    }

    @Test fun oneDamagedEntryKeepsTheOthers() {
        val raw = """[{"id":"a","label":"A"},{"label":"no id"},{"id":"c","label":"C"}]"""
        prefs.edit().putString("accounts_json", raw).commit()
        assertEquals(listOf("a", "c"), AccountRepository(context).loadAccounts().map { it.id })
        assertEquals(raw, prefs.getString(AccountRepository.KEY_ACCOUNTS_UNREADABLE, null))
    }

    @Test fun localRoomWorksWithoutServer() = runBlocking {
        val client = CloudflareSpaceClient(context)
        val config = client.loadConfig()
        assertTrue(!config.isConfigured)
        (1..20).map { n -> async { client.postMessage(config, "Anda", "pesan $n", listOf("muse-1")).getOrThrow() } }.awaitAll()
        val all = client.fetchMessages(config).getOrThrow()
        assertEquals((1L..20L).toList(), all.map { it.id })
        client.deleteMessage(config, 5L).getOrThrow()

        // A fresh client reads from disk and never reuses ids.
        val reopened = CloudflareSpaceClient(context)
        assertEquals(19, reopened.fetchMessages(config).getOrThrow().size)
        assertEquals(21L, reopened.postMessage(config, "Muse", "hai", emptyList(), "agent").getOrThrow().id)
        assertEquals(1, reopened.fetchMessages(config, afterId = 20L).getOrThrow().size)
        reopened.clearRoom(config).getOrThrow()
        assertTrue(reopened.fetchMessages(config).getOrThrow().isEmpty())
    }

    @Test fun damagedRoomFileIsKeptAside() = runBlocking {
        val file = File(context.filesDir, "room.json").apply { writeText("{oops") }
        val store = LocalSpaceStore(file)
        assertTrue(store.fetch(0).isEmpty())
        store.post("Anda", "x", emptyList(), "user")
        assertEquals("{oops", File(file.path + ".corrupt").readText())
    }
}

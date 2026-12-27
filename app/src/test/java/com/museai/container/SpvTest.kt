package com.museai.container

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.museai.container.ui.MuseAccount
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SpvTest {
    private val asked = mutableListOf<Pair<String, String>>()
    private var answer: suspend (String) -> Result<MuseAnswer> = { Result.success(MuseAnswer("ok")) }
    private var saved: SpvTeam? = null
    private val link = "https://muse.ai/invite/abc#key"

    private fun setup(team: SpvTeam? = null) = SpvSetup(
        CoroutineScope(Dispatchers.Unconfined), team, { saved = it }, { "Akun $it" },
        { id, prompt -> asked += id to prompt; answer(prompt) }, now = { 99L }
    )

    @Test fun wholeSetupAsksTheRightAccountAndEndsConnected() {
        val s = setup()
        s.setPeople("s", listOf("a", "b", "s"))
        assertEquals(listOf("a", "b"), s.team!!.members.map { it.accountId })

        answer = { Result.success(MuseAnswer("Ini tautannya: Buka undangan", listOf("https://muse.ai/settings", link))) }
        s.createInvite("a")
        assertEquals("s", asked.last().first)
        assertTrue("Akun a" in asked.last().second)
        assertEquals(SpvStep.ACCEPT to link, s.team!!.member("a")!!.let { it.step to it.inviteLink })

        s.accepted("a"); s.confirmed("a")
        answer = { Result.success(MuseAnswer("Akun a membalas. SEKAWAN-OK")) }
        s.test("a")
        assertEquals("s", asked.last().first)
        assertEquals(SpvMember("a", SpvStep.CONNECTED, "", 99L), s.team!!.member("a"))
        assertNull(s.busyId)

        var sent = -1
        s.sendRules { sent = it }
        // Only the connected account is told, in its own chat.
        assertEquals("a", asked.last().first)
        assertEquals(1, sent)
        assertTrue(saved!!.member("a")!!.rulesSent)
        val before = asked.size
        s.sendRules()
        assertEquals(before, asked.size)
    }

    @Test fun missingLinkFailedTestAndErrorsNeverCountAsProgress() {
        val s = setup(SpvTeam("s", listOf(SpvMember("a"))))
        for (reply in listOf("Buka tab Network dulu.", "https://evil.com/invite/abc", "https://muse.ai/chat/1")) {
            answer = { Result.success(MuseAnswer(reply)) }
            s.createInvite("a")
            assertEquals(reply, SpvStep.INVITE, s.team!!.member("a")!!.step)
            assertNotNull(s.errors["a"])
        }
        s.useInvite("a", link); s.accepted("a"); s.confirmed("a")
        assertNull(s.errors["a"])
        for (reply in listOf("Dia tidak membalas. SEKAWAN-GAGAL", "Kalau dia membalas saya tulis SEKAWAN-OK, tapi tidak. SEKAWAN-GAGAL", "Masih menunggu.")) {
            answer = { Result.success(MuseAnswer(reply)) }
            s.test("a")
            assertEquals(reply, SpvStep.TEST, s.team!!.member("a")!!.step)
            assertFalse("SEKAWAN" in s.errors["a"]!!)
        }
        answer = { Result.failure(IllegalStateException("belum login")) }
        s.test("a")
        assertEquals("belum login", s.errors["a"])
        assertNull(s.busyId)
    }

    @Test fun cancelStopsTheStepAndAllowsTheNext() {
        val s = setup(SpvTeam("s", listOf(SpvMember("a"), SpvMember("b"))))
        val gate = CompletableDeferred<Result<MuseAnswer>>()
        answer = { gate.await() }
        s.createInvite("a")
        assertEquals("a", s.busyId)
        s.createInvite("b")
        assertEquals("one step at a time", 1, asked.size)
        s.cancel()
        assertNull(s.busyId)
        gate.complete(Result.success(MuseAnswer(link)))
        assertEquals(SpvStep.INVITE, s.team!!.member("a")!!.step)
        answer = { Result.success(MuseAnswer(link)) }
        s.createInvite("b")
        assertEquals(SpvStep.ACCEPT, s.team!!.member("b")!!.step)
    }

    @Test fun peopleAndRulesChangesKeepOnlyWhatStillHolds() {
        val done = SpvMember("a", SpvStep.CONNECTED, testedAtMs = 5, rulesSent = true)
        val team = SpvTeam("s", listOf(done, SpvMember("b")))
        assertEquals(done, team.withPeople("s", listOf("a", "c")).member("a"))
        assertEquals(SpvMember("a"), team.withPeople("b", listOf("a")).member("a"))
        assertFalse(team.withRules(SpvRules(shareFiles = true)).member("a")!!.rulesSent)
        assertTrue(team.withRules(SpvRules()).member("a")!!.rulesSent)
        assertNull(team.without("s"))
        assertEquals(listOf("b"), team.without("a")!!.members.map { it.accountId })
        assertEquals(SpvStep.TEST, team.recheck("a").member("a")!!.step)
        assertEquals(SpvStep.INVITE, team.recheck("s").member("b")!!.step)
    }

    @Test fun teamSurvivesRestartWithoutDeletedAccounts() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val store = SpvStore(context)
        assertNull(store.load(setOf("s")))
        val team = SpvTeam("s", listOf(SpvMember("a", SpvStep.CONNECTED, "", 7, true), SpvMember("b", SpvStep.ACCEPT, link)), SpvRules(false, true, true, "Pakai \"bahasa\" santai"))
        store.save(team)
        assertEquals(team, store.load(setOf("s", "a", "b")))
        assertEquals(listOf("b"), store.load(setOf("s", "b"))!!.members.map { it.accountId })
        assertNull(store.load(setOf("a", "b")))
        assertNull(SpvTeam.fromJson("rusak"))
    }

    @Test fun rulesAlwaysAskBeforeRiskyThings() {
        for (rules in listOf(SpvRules(), SpvRules(false, false, false), SpvRules(extra = "Balas singkat."))) {
            val text = rules.message("Bos")
            assertTrue("Bos" in text)
            assertTrue("Selalu tanya saya dulu sebelum mengirim pesan, membeli, menghapus" in text)
        }
        assertFalse("mengerjakan tugas" in SpvRules(takeTasks = false).message("Bos"))
    }

    @Test fun reportLinesBecomeStatusesAndEverythingElseStaysText() {
        val (text, rows) = SpvReport.parse("Sudah dibagi.\n\nSTATUS | Riset | selesai | harga | lengkap\n- **STATUS** | @studio-a | Dikerjakan |\nstatus | B | menunggu\n| STATUS | C | gagal | habis |\nSTATUS | D | mungkin | x\nStatus kerja baik.")
        assertEquals(
            listOf("Riset" to SpvStatus.State.DONE, "studio-a" to SpvStatus.State.WORKING, "B" to SpvStatus.State.WAITING, "C" to SpvStatus.State.FAILED),
            rows.map { it.name to it.state }
        )
        assertEquals("habis", rows[3].note)
        assertEquals("Sudah dibagi.\n\nSTATUS | D | mungkin | x\nStatus kerja baik.", text)
    }

    @Test fun typingNeverHappensOnAnInviteOrConnectionPage() {
        listOf(link, MuseLinks.NETWORK_URL, "https://muse.ai/connection-space/1").forEach { assertTrue(it, MuseLinks.isOutsideChat(it)) }
        listOf("https://muse.ai/", "https://muse.ai/c/1", null).forEach { assertFalse("$it", MuseLinks.isOutsideChat(it)) }
    }

    @Test fun groupGoesToTheSupervisorUnlessTheUserSaysOtherwise() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val room = GroupRoom(CoroutineScope(Dispatchers.Unconfined), CloudflareSpaceClient(context))
        val accounts = listOf("s", "a", "b").map { MuseAccount(it, it) }
        val all = setOf("s", "a", "b")
        room.syncAccounts(accounts, all)
        assertNull("no team: everyone answers, as before", room.leadingSupervisor)
        room.syncAccounts(accounts, all, SpvTeam("s", listOf(SpvMember("a"))))
        room.draft = "halo"
        assertEquals("s", room.leadingSupervisor?.account?.id)
        room.draft = "halo @b"
        assertNull("a named account wins", room.leadingSupervisor)
        room.draft = "halo"
        room.viaSupervisor = false
        assertNull(room.leadingSupervisor)
        room.viaSupervisor = true
        room.syncAccounts(accounts, setOf("a"), SpvTeam("s", listOf(SpvMember("a"))))
        assertNull("a signed-out supervisor cannot lead", room.leadingSupervisor)
    }
}

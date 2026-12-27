package com.museai.container.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.museai.container.CloudflareSpaceClient
import com.museai.container.GroupRoom
import com.museai.container.SpvMember
import com.museai.container.SpvStep
import com.museai.container.SpvTeam
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xhdpi")
class SpvScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val signedIn = setOf("1", "2", "3", "4")
    private val team = SpvTeam(
        "2",
        listOf(SpvMember("1", SpvStep.CONNECTED, testedAtMs = System.currentTimeMillis(), rulesSent = true), SpvMember("3", SpvStep.ACCEPT, "https://muse.ai/invite/x"), SpvMember("4"))
    )
    private var spv by mutableStateOf(SpvUiState(signedInIds = signedIn))

    private fun show(tab: HomeTab = HomeTab.NETWORK, dark: Boolean = false, actions: HomeActions = HomeActions()) {
        rule.setContent { MuseVaultTheme(dark = dark) { HomeScreen(HomeState(SampleData.accounts, tab, spv = spv), actions, {}) } }
        rule.waitForIdle()
    }

    private fun capture(name: String) {
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/shots/$name.png")
        val density = rule.activity.resources.displayMetrics.density
        val small = rule.onAllNodes(SemanticsMatcher("clickable") { it.config.getOrNull(SemanticsActions.OnClick) != null })
            .fetchSemanticsNodes()
            .filter { it.touchBoundsInRoot.width / density < 47.5f || it.touchBoundsInRoot.height / density < 47.5f }
            .map { "${it.config.getOrNull(SemanticsProperties.ContentDescription) ?: it.config.getOrNull(SemanticsProperties.Text)} ${it.touchBoundsInRoot}" }
        java.io.File("build/shots/$name.targets.txt").writeText(small.joinToString("\n"))
    }

    /** The invite card and the per-account list must stay, whatever the team looks like. */
    @Test fun inviteAndAccountListStayWithAndWithoutATeam() {
        var pasted = 0
        var opened: String? = null
        show(actions = HomeActions(pasteInvite = { pasted++ }, openNetwork = { opened = it.id }))
        for ((index, state) in listOf(spv, spv.copy(team = team)).withIndex()) {
            spv = state
            rule.waitForIdle()
            val list = rule.onNode(hasScrollToIndexAction())
            list.performScrollToNode(hasText("Dapat undangan?"))
            capture(if (index == 0) "spv_offer" else "spv_team")
            rule.onNodeWithText("Tempel undangan").performClick()
            assertEquals(index + 1, pasted)
            list.performScrollToNode(hasText("Network tiap akun"))
            rule.onNodeWithText("Network tiap akun").assertExists()
            capture(if (index == 0) "spv_offer_end" else "spv_team_end")
            opened = null
            rule.onNodeWithText("Muse 6").performScrollTo().performClick()
            assertEquals("6", opened)
        }
    }

    @Test fun choosingPeopleSavesThemAndMovesOn() {
        var saved: Pair<String, List<String>>? = null
        spv = spv.copy(page = SpvPage.PEOPLE)
        show(actions = HomeActions(spv = SpvActions(setPeople = { s, m -> saved = s to m }, openPage = { spv = spv.copy(page = it) })))
        capture("spv_people")
        rule.onNodeWithText("Lanjut dengan 2 akun").performClick()
        assertEquals("2" to setOf("1", "3"), saved!!.first to saved!!.second.toSet())
        assertEquals(SpvPage.CONNECT, spv.page)
    }

    @Test fun connectShowsOneStepAtATime() {
        val calls = mutableListOf<String>()
        spv = spv.copy(page = SpvPage.CONNECT, team = team)
        show(actions = HomeActions(spv = SpvActions(openInvite = { calls += "open $it" }, accepted = { calls += "ok $it" }, test = { calls += "test $it" }, cancel = { calls += "cancel" })))
        capture("spv_connect")
        rule.onNodeWithText("Buka undangan").performClick()
        rule.onNodeWithText("Sudah saya setujui").performClick()
        spv = spv.copy(team = team.change("3") { it.copy(step = SpvStep.TEST) }, errors = mapOf("3" to "Riset tidak membalas."))
        capture("spv_connect_error")
        rule.onNodeWithText("Tes lagi").performClick()
        spv = spv.copy(busyId = "3", busyText = "Klien Bandung memproses (12d)...", errors = emptyMap())
        capture("spv_connect_busy")
        rule.onNodeWithText("Batal").performClick()
        assertEquals(listOf("open 3", "ok 3", "test 3", "cancel"), calls)
    }

    @Test fun rulesPageAndDarkMode() {
        var sent = false
        spv = spv.copy(page = SpvPage.RULES, team = team.change("1") { it.copy(rulesSent = false) })
        show(dark = true, actions = HomeActions(spv = SpvActions(sendRules = { sent = true }, setRules = { spv = spv.copy(team = spv.team!!.withRules(it)) })))
        capture("spv_rules_dark")
        rule.onNodeWithText("Berbagi file hasil kerja").performClick()
        assertTrue(spv.team!!.rules.shareFiles)
        rule.onNodeWithText("Aturan tambahan (boleh kosong)").performScrollTo()
        capture("spv_rules_end_dark")
        rule.onNodeWithText("Kirim izin ke 1 akun").performClick()
        assertTrue(sent)
    }

    @Test fun disbandAsksFirst() {
        var gone = false
        spv = spv.copy(team = team)
        show(actions = HomeActions(spv = SpvActions(disband = { gone = true })))
        rule.onNodeWithContentDescription("Menu tim SPV").performClick()
        rule.onNodeWithText("Bubarkan tim").performClick()
        assertTrue(!gone)
        rule.onNodeWithText("Bubarkan").performClick()
        assertTrue(gone)
    }

    @Test fun groupLedByTheSupervisor() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val client = CloudflareSpaceClient(context)
        val config = client.loadConfig()
        runBlocking {
            client.postMessage(config, "Anda", "@klien-bandung Siapkan promo akhir tahun", listOf("klien-bandung"))
            client.postMessage(config, "Klien Bandung", "Tugas sudah dibagi lewat Network.\nSTATUS | Studio A | selesai | halaman promo\nSTATUS | Riset | menunggu | belum menjawab", emptyList(), "agent")
        }
        val room = GroupRoom(MainScope(), client)
        room.syncAccounts(SampleData.accounts, signedIn, team)
        rule.setContent {
            MuseVaultTheme { HomeScreen(HomeState(SampleData.accounts, HomeTab.GROUP_ROOM), HomeActions(), { GroupRoomPage(room, emptySet(), {}, {}, onViaSupervisor = { room.viaSupervisor = it }) }) }
        }
        rule.waitUntil(5_000) { room.messages.size == 2 }
        capture("spv_group")
        rule.onNodeWithText("Tulis tugas untuk SPV").assertExists()
        rule.onNodeWithText("Lewat SPV").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Tulis pesan").assertExists()
        rule.onNodeWithText("Lewat SPV").performClick()

        room.draft = "belum selesai"
        rule.onNodeWithText("Minta laporan").performClick()
        // The reply from storage arrives on the main looper, which the test has to turn itself.
        rule.waitUntil(5_000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            room.messages.size == 3
        }
        assertEquals("belum selesai", room.draft)
        assertTrue(room.messages.last().text.startsWith("@klien-bandung Tanya kabar"))
    }
}

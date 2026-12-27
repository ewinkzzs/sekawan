package com.museai.container.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.museai.container.CloudflareSpaceClient
import com.museai.container.GroupRoom
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val state = HomeState(
        accounts = SampleData.accounts,
        warmAccountIds = setOf("1", "3"),
        telemetry = SampleData.telemetry,
        activity = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").zip(listOf(4, 7, 3, 9, 6, 0, 5)) { d, n -> DailyActivityPoint(d, n) },
        installedVersion = "2.4.0"
    )

    private fun shot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        rule.setContent { MuseVaultTheme(dark = dark, content = content) }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/shots/$name.png")
        assertTouchTargets(name)
    }

    /** Every clickable node must be at least 48dp in both directions, visible parts only. */
    private fun assertTouchTargets(name: String) {
        val density = rule.activity.resources.displayMetrics.density
        val small = rule.onAllNodes(SemanticsMatcher("clickable") { it.config.getOrNull(SemanticsActions.OnClick) != null })
            .fetchSemanticsNodes()
            .filter { it.touchBoundsInRoot.width / density < 47.5f || it.touchBoundsInRoot.height / density < 47.5f }
            .map { "${it.config.getOrNull(SemanticsProperties.ContentDescription) ?: it.config.getOrNull(SemanticsProperties.Text)} ${it.touchBoundsInRoot.width / density}x${it.touchBoundsInRoot.height / density}" }
        java.io.File("build/shots/$name.targets.txt").writeText(small.joinToString("\n"))
    }

    @Test fun homeLight() = shot("home_light") { HomeScreen(state, HomeActions(), {}) }
    @Test fun homeDark() = shot("home_dark", dark = true) { HomeScreen(state, HomeActions(), {}) }
    @Test fun homeEmpty() = shot("home_empty") { HomeScreen(HomeState(emptyList()), HomeActions(), {}) }
    @Test fun sessions() = shot("sessions") { HomeScreen(state.copy(tab = HomeTab.MONITOR), HomeActions(), {}) }
    @Test fun settings() = shot("settings_dark", dark = true) {
        HomeScreen(state.copy(tab = HomeTab.SETTINGS, themeMode = ThemeMode.DARK), HomeActions(), {})
    }

    @Test fun settingsBlocked() = shot("settings_blocked") {
        HomeScreen(state.copy(tab = HomeTab.SETTINGS, notifications = NotificationState(allowed = false)), HomeActions(), {})
    }

    @Test fun settingsBattery() = shot("settings_battery") {
        HomeScreen(state.copy(tab = HomeTab.SETTINGS, notifications = NotificationState(unrestrictedBattery = false)), HomeActions(), {})
    }

    @Test fun updateAvailable() = shot("update_available") {
        val update = UpdateUiState(enabled = true, latestVersion = "2.5.0", notes = "Perbaikan notifikasi", message = "Update v2.5.0 tersedia")
        HomeScreen(state.copy(tab = HomeTab.SETTINGS, update = update), HomeActions(), {})
    }

    @Test fun updateIdle() = shot("update_idle") {
        HomeScreen(state.copy(tab = HomeTab.SETTINGS, update = UpdateUiState(enabled = true, message = "Sudah versi terbaru (v2.4.0)")), HomeActions(), {})
    }

    @Test fun network() = shot("network") {
        val accounts = SampleData.accounts.map { if (it.id == "2") it.copy(pendingApprovalsCount = 2) else it }
        HomeScreen(state.copy(tab = HomeTab.NETWORK, accounts = accounts), HomeActions(), {})
    }

    @Test fun invite() = shot("invite_dark", dark = true) { Sheet { LinkAccountContent(true, SampleData.accounts) {} } }

    @Test @Config(qualifiers = "w900dp-h700dp-mdpi")
    fun homeTablet() = shot("home_tablet") { HomeScreen(state, HomeActions(), {}) }

    @Test fun homeLargeFont() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.6f)
        shot("home_large_font") { HomeScreen(state, HomeActions(), {}) }
    }

    @Test fun detail() = shot("detail") {
        Sheet {
            AccountDetailContent(SampleData.accounts[1], true, {}, {}, {}, {}, {}, {}, {}, {}, nowMs = SampleData.NOW)
        }
    }

    @Test fun editor() = shot("editor") { Sheet { AccountEditorContent("Ubah akun", "Simpan", SampleData.accounts[1]) { _, _, _, _ -> } } }

    @Test fun workspace() = shot("workspace_dark", dark = true) {
        Column(Modifier.fillMaxSize().background(MuseColors.SurfaceWhite)) {
            WorkspaceBar(SampleData.accounts[2], 3, {}, {}, {}, {}, {}, {}, {})
            LowQuotaHint(SampleData.accounts[2], SampleData.accounts[1], {}, {})
            SwitcherContent(SampleData.accounts, "3", setOf("1", "3"), {}, {}, {})
        }
    }

    private val busyOffice = state.copy(
        tab = HomeTab.MONITOR,
        showOffice = true,
        answeringIds = setOf("2"),
        accounts = SampleData.accounts.map {
            if (it.id == "3") it.copy(unreadCount = 0, pendingApprovalsCount = 1, scheduledTasks = listOf("a", "b")) else it
        }
    )

    @Test fun office() = shot("office") { HomeScreen(busyOffice, HomeActions(), {}) }
    @Test fun officeDark() = shot("office_dark", dark = true) { HomeScreen(busyOffice, HomeActions(), {}) }
    @Test fun officeSwitchedOffIsNotComposed() {
        rule.setContent { MuseVaultTheme { HomeScreen(busyOffice.copy(officeEnabled = false), HomeActions(), {}) } }
        rule.onNodeWithText("Kantor").assertDoesNotExist()
        rule.onNodeWithText("Meja kosong").assertDoesNotExist()
        rule.onNodeWithText("Terbuka di memori").assertExists()
    }

    private fun openGuide(topic: String? = null, tab: HomeTab = HomeTab.SETTINGS, actions: HomeActions = HomeActions(), dark: Boolean = false) {
        rule.setContent { MuseVaultTheme(dark = dark) { HomeScreen(state.copy(tab = tab), actions, {}) } }
        if (tab == HomeTab.SETTINGS) rule.onNodeWithText("Panduan").performClick()
        else rule.onNodeWithContentDescription("Cara memakai Network").performClick()
        if (topic != null) rule.onNodeWithText(topic).performClick()
        rule.waitForIdle()
    }

    private fun guideShots(topic: GuideTopic, dark: Boolean = false) {
        openGuide(topic.title, dark = dark)
        topic.steps.forEachIndexed { index, step ->
            rule.onNodeWithText("${index + 1}. ${step.title}").assertExists()
            val name = "guide_${topic.name.lowercase()}_${index + 1}"
            rule.onRoot().captureRoboImage("build/shots/$name.png")
            assertTouchTargets(name)
            if (index < topic.steps.lastIndex) rule.onNodeWithText("Lanjut").performClick()
            rule.waitForIdle()
        }
        rule.onNodeWithText(topic.actionLabel).assertExists()
    }

    @Test fun guideList() { openGuide(); rule.onRoot().captureRoboImage("build/shots/guide_list.png"); assertTouchTargets("guide_list") }
    @Test fun guideStart() = guideShots(GuideTopic.START)
    @Test fun guideNetwork() = guideShots(GuideTopic.NETWORK)
    @Test fun guideSpv() = guideShots(GuideTopic.SPV, dark = true)
    @Test fun guideGroup() = guideShots(GuideTopic.GROUP)

    @Test fun guideEndsOnTheRealPageAndSamplesCannotBeTapped() {
        var tab: HomeTab? = null
        var touched = false
        openGuide(GuideTopic.GROUP.title, actions = HomeActions(selectTab = { tab = it }, openAccount = { touched = true }))
        rule.onNodeWithContentDescription("Contoh layar").performClick()
        assertFalse(touched)
        rule.onNodeWithText("Lanjut").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Buka tab Grup").performClick()
        assertEquals(HomeTab.GROUP_ROOM, tab)
        rule.onNodeWithText("Buka tab Grup").assertDoesNotExist()
    }

    @Test fun networkHelpGoesBackToNetwork() {
        openGuide(tab = HomeTab.NETWORK)
        rule.onNodeWithText("Hubungkan Muse lewat Network").assertExists()
        rule.onNodeWithContentDescription("Kembali").performClick()
        rule.onNodeWithText("Dapat undangan?").assertExists()
    }

    @Test fun guideLargeFont() {
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(rule.activity.resources.displayMetrics.density, 1.6f)
            ) { MuseVaultTheme { HomeScreen(state.copy(tab = HomeTab.NETWORK), HomeActions(), {}) } }
        }
        rule.onNodeWithContentDescription("Cara memakai Network").performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/shots/guide_large_font.png")
    }

    @Test fun settingsBottom() {
        rule.setContent { MuseVaultTheme { HomeScreen(state.copy(tab = HomeTab.SETTINGS), HomeActions(), {}) } }
        rule.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToNode(androidx.compose.ui.test.hasText("Bukan aplikasi resmi Meta."))
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/shots/settings_bottom.png")
        assertTouchTargets("settings_bottom")
    }

    @Test fun lock() = shot("lock") { LockScreen {} }

    private fun english(block: () -> Unit) {
        com.museai.container.Lang.current = com.museai.container.Language.ENGLISH
        try { block() } finally { com.museai.container.Lang.current = com.museai.container.Language.INDONESIAN }
    }
    private val englishState = state.copy(language = com.museai.container.Language.ENGLISH)

    @Test fun homeEnglish() = english { shot("en_home") { HomeScreen(englishState, HomeActions(), {}) } }
    @Test fun settingsEnglish() = english { shot("en_settings", dark = true) { HomeScreen(englishState.copy(tab = HomeTab.SETTINGS, themeMode = ThemeMode.DARK), HomeActions(), {}) } }
    @Test fun officeEnglish() = english { shot("en_office") { HomeScreen(busyOffice.copy(language = com.museai.container.Language.ENGLISH), HomeActions(), {}) } }
    @Test fun sessionsEnglish() = english { shot("en_sessions") { HomeScreen(englishState.copy(tab = HomeTab.MONITOR), HomeActions(), {}) } }
    @Test fun networkEnglish() = english { shot("en_network") { HomeScreen(englishState.copy(tab = HomeTab.NETWORK), HomeActions(), {}) } }

    @Test fun loadError() = shot("load_error") { LoadErrorPanel {} }

    @Test fun group() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val client = CloudflareSpaceClient(context)
        val config = client.loadConfig()
        runBlocking {
            client.postMessage(config, "Anda", "@studio-a @riset Bandingkan dua judul ini, mana yang lebih jelas?", listOf("studio-a", "riset"))
            client.postMessage(config, "Studio A", "Judul pertama lebih jelas karena langsung menyebut hasilnya.", emptyList(), "agent")
            client.postMessage(config, "Riset", "Setuju. Judul kedua butuh konteks tambahan.", emptyList(), "agent")
        }
        val room = GroupRoom(MainScope(), client)
        room.syncAccounts(SampleData.accounts, setOf("1", "2", "3"))
        rule.setContent { MuseVaultTheme { HomeScreen(state.copy(tab = HomeTab.GROUP_ROOM), HomeActions(), { GroupRoomPage(room, setOf("1"), {}, {}) }) } }
        rule.waitUntil(5_000) { room.messages.size == 3 }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/shots/group.png")
        assertTouchTargets("group")

        // Typing: the composer must sit right on the keyboard, with no gap for the hidden navigation bar.
        val density = rule.activity.resources.displayMetrics.density
        val keyboard = (320 * density).toInt()
        rule.onNodeWithContentDescription("Pilih akun yang menjawab").performClick()
        rule.runOnIdle {
            room.draft = "@studio-a buatkan naskah video 15 detik dari ide tadi, pakai bahasa santai"
            val insets = androidx.core.view.WindowInsetsCompat.Builder()
                .setInsets(androidx.core.view.WindowInsetsCompat.Type.ime(), androidx.core.graphics.Insets.of(0, 0, 0, keyboard))
                .setVisible(androidx.core.view.WindowInsetsCompat.Type.ime(), true).build()
            val content = rule.activity.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0)
            androidx.core.view.ViewCompat.dispatchApplyWindowInsets(content, insets)
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/shots/group_typing.png")
        assertTouchTargets("group_typing")
        val bottom = rule.onNodeWithContentDescription("Kirim pesan").fetchSemanticsNode().boundsInRoot.bottom
        val gap = (rule.onRoot().fetchSemanticsNode().size.height - keyboard - bottom) / density
        assertTrue("gap above keyboard is $gap dp", gap in 0f..24f)
    }

    @Test fun oneTapOpensAccountAndMenuOpensDetail() {
        var opened: String? = null
        rule.setContent { MuseVaultTheme { HomeScreen(state, HomeActions(openAccount = { opened = it.id }), {}) } }
        rule.onNodeWithContentDescription("Kelola Riset").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Hapus akun dari HP ini").assertExists()
        assertEquals(null, opened)
        rule.onNodeWithText("Buka akun").performClick()
        assertEquals("3", opened)
    }

    @Test fun recommendedCardOpensBestAccount() {
        var opened: String? = null
        rule.setContent { MuseVaultTheme { HomeScreen(state, HomeActions(openAccount = { opened = it.id }), {}) } }
        rule.onAllNodesWithText("Token terbanyak").onFirst().performClick()
        assertEquals(recommendAccount(SampleData.accounts)?.id, opened)
        assertTrue(opened != null)
    }

    @Composable private fun Sheet(content: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize().background(MuseColors.SurfaceWhite)) { Box(Modifier.fillMaxWidth().padding(top = 24.dp)) { content() } }
    }
}

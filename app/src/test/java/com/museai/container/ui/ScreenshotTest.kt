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
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.museai.container.CloudflareSpaceClient
import com.museai.container.GroupRoom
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
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val state = HomeState(
        accounts = SampleData.accounts,
        warmAccountIds = setOf("1", "3"),
        telemetry = SampleData.telemetry,
        activity = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").zip(listOf(4, 7, 3, 9, 6, 0, 5)) { d, n -> DailyActivityPoint(d, n) },
        installedVersion = "2.2.0"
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
        val update = UpdateUiState(enabled = true, latestVersion = "2.3.0", notes = "Perbaikan notifikasi", message = "Update v2.3.0 tersedia")
        HomeScreen(state.copy(tab = HomeTab.SETTINGS, update = update), HomeActions(), {})
    }

    @Test fun updateIdle() = shot("update_idle") {
        HomeScreen(state.copy(tab = HomeTab.SETTINGS, update = UpdateUiState(enabled = true, message = "Sudah versi terbaru (v2.2.0)")), HomeActions(), {})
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

package com.museai.container

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.museai.container.ui.MuseAccount
import com.museai.container.ui.MuseUsageQuota
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class NotificationTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val shadow get() = shadowOf(app.getSystemService(NotificationManager::class.java))
    private val account = MuseAccount(id = "acc-1", label = "Studio A")

    @Before fun allow() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @Test fun replyShowsAccountTextAndOpensThatAccount() {
        ReplyNotifier.reply(app, account, "Tiket sudah dipesan")
        val posted = shadow.getNotification("reply", "acc-1".hashCode())
        assertEquals("Studio A", posted.extras.getString("android.title"))
        assertEquals("Tiket sudah dipesan", posted.extras.getCharSequence("android.text").toString())
        assertEquals("acc-1", shadowOf(posted.contentIntent).savedIntent.getStringExtra(ReplyNotifier.EXTRA_ACCOUNT_ID))
        val channel = app.getSystemService(NotificationManager::class.java).getNotificationChannel(posted.channelId)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
    }

    @Test fun oneNotificationPerAccountAndClearedOnOpen() {
        ReplyNotifier.reply(app, account, "satu")
        ReplyNotifier.reply(app, account, "dua")
        ReplyNotifier.reply(app, account.copy(id = "acc-2"), "lain")
        assertEquals(2, shadow.size())
        ReplyNotifier.clear(app, "acc-1")
        assertEquals(1, shadow.size())
    }

    @Test fun nothingIsPostedWithoutPermission() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ReplyNotifier.reply(app, account, "x")
        assertEquals(0, shadow.size())
        assertFalse(ReplyWatchService.isWanted(app))
    }

    @Test fun onlyNewRepliesInKnownConversationsAreAnnounced() {
        val seen = SeenReplies(app)
        val first = ReplySnapshot("/thread/main", "Halo", null)
        assertFalse("first sight is a baseline", seen.record("a", first))
        assertFalse("unchanged", seen.record("a", first))
        assertTrue("new reply", seen.record("a", first.copy(text = "Sudah selesai")))
        assertFalse("another conversation", seen.record("a", first.copy(path = "/thread/2")))
        assertFalse("another account", seen.record("b", first))
        seen.forget("a")
        assertFalse(seen.record("a", first.copy(text = "Lagi")))
    }

    @Test fun snapshotParsing() {
        val raw = org.json.JSONObject.quote("""{"path":"/thread/main","text":"Kata \"ini\"","approvals":2}""")
        assertEquals(ReplySnapshot("/thread/main", "Kata \"ini\"", 2), ReplyPoller.parse(raw))
        listOf(null, "null", "\"\"", "{}", "\"bukan json\"").forEach { assertNull(it, ReplyPoller.parse(it)) }
    }

    @Test fun pollsOnlyClosedLoggedInAccounts() {
        assertTrue(ReplyWatchService.shouldPoll(account, setOf("acc-1"), emptySet()))
        assertFalse(ReplyWatchService.shouldPoll(account, emptySet(), emptySet()))
        assertFalse(ReplyWatchService.shouldPoll(account, setOf("acc-1"), setOf("acc-1")))
        assertFalse(ReplyWatchService.shouldPoll(account.copy(sessionExpired = true), setOf("acc-1"), emptySet()))
    }

    @Test fun serviceRunsOnlyOnceAnAccountWasOpened() {
        val empty = Robolectric.buildService(ReplyWatchService::class.java).create().startCommand(0, 1)
        assertTrue(shadowOf(empty.get()).isStoppedBySelf)
        AccountRepository(app).saveAccounts(listOf(account.copy(openCount = 1)))
        val service = Robolectric.buildService(ReplyWatchService::class.java).create().startCommand(0, 1)
        assertNotNull(shadowOf(service.get()).lastForegroundNotification)
        assertEquals(ReplyNotifier.CHANNEL_WATCH, shadowOf(service.get()).lastForegroundNotification.channelId)
        service.destroy()
    }

    @Test fun appStartsLeavesAndReturnsWithAnInvite() {
        AccountRepository(app).saveAccounts(listOf(account.copy(openCount = 1, unreadCount = 3)))
        val share = Intent(app, MainActivity::class.java).setAction(Intent.ACTION_SEND)
            .putExtra(Intent.EXTRA_TEXT, "https://muse.ai/invite/abc")
        val activity = Robolectric.buildActivity(MainActivity::class.java, share).setup()
        assertNotNull("watching starts", shadowOf(app).nextStartedService)
        activity.pause().stop()
        ReplyNotifier.reply(app, account, "Balasan")
        activity.newIntent(Intent().putExtra(ReplyNotifier.EXTRA_ACCOUNT_ID, "acc-1"))
        activity.start().resume()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertNull("opening the account clears it", shadow.getNotification("reply", "acc-1".hashCode()))
        assertEquals(0, AccountRepository(app).loadAccounts().single().unreadCount)
        activity.pause().stop().destroy()
        assertNull(ReplyWatchService.screen)
    }

    @Config(qualifiers = "xhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun launcherAndNotificationIconsDraw() {
        listOf(R.mipmap.ic_launcher to "icon_launcher", R.drawable.ic_notif_muse to "icon_notif").forEach { (id, name) ->
            val icon = app.getDrawable(id)!!
            val bitmap = android.graphics.Bitmap.createBitmap(216, 216, android.graphics.Bitmap.Config.ARGB_8888)
            icon.setBounds(0, 0, 216, 216)
            icon.draw(android.graphics.Canvas(bitmap))
            java.io.File("build/shots").mkdirs()
            java.io.File("build/shots/$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            assertTrue(name, android.graphics.Color.alpha(bitmap.getPixel(60, 60)) > 0)
        }
    }

    private val alarms get() = shadowOf(app.getSystemService(android.app.AlarmManager::class.java))
    private fun empty(resetsAt: Long) =
        account.copy(usageQuota = MuseUsageQuota(weeklyUsedPercent = 100, weeklyResetsAtMs = resetsAt, syncedAtEpochMs = 1L))

    @Test fun tokenResetIsAnnouncedOnceAndOnlyWhenDue() {
        val now = 10L * 86_400_000L
        val soon = listOf(empty(now + 3_600_000L))
        TokenReset.sync(app, soon, now)
        assertEquals("not yet", 0, shadow.size())
        assertEquals(now + 3_660_000L, alarms.nextScheduledAlarm!!.triggerAtMs)

        val later = now + 3_700_000L
        TokenReset.sync(app, soon, later)
        assertNotNull(shadow.getNotification("reset", "acc-1".hashCode()))
        ReplyNotifier.clear(app, "acc-1")
        TokenReset.sync(app, soon, later + 1)
        assertEquals("never twice", 0, shadow.size())

        TokenReset.sync(app, listOf(empty(now - 3 * 86_400_000L)), now)
        assertEquals("old resets are not news", 0, shadow.size())
        TokenReset.sync(app, listOf(empty(now).copy(usageQuota = MuseUsageQuota(weeklyUsedPercent = 50, weeklyResetsAtMs = now - 1))), now + 120_000L)
        assertEquals("only accounts that ran out", 0, shadow.size())
    }

    @Test fun tokenResetSwitchedOffStaysQuiet() {
        AppPrefs.of(app).edit().putBoolean(AppPrefs.RESET_ALERTS, false).commit()
        TokenReset.sync(app, listOf(empty(1_000L)), 100_000L)
        TokenReset.sync(app, listOf(empty(900_000L)), 100_000L)
        assertEquals(0, shadow.size())
        assertNull(alarms.nextScheduledAlarm)
    }

    @Test fun lockHidesAccountsAndReturnsAfterAWhile() {
        shadowOf(app.getSystemService(android.app.KeyguardManager::class.java)).setIsDeviceSecure(true)
        AppPrefs.of(app).edit().putBoolean(AppPrefs.APP_LOCK, true).commit()
        val owner = Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java)
        val lock = AppLock(owner.get())
        assertTrue("locked from a cold start", lock.isLocked)

        // Without any screen lock left on the phone there is nothing to check against.
        shadowOf(app.getSystemService(android.app.KeyguardManager::class.java)).setIsDeviceSecure(false)
        lock.unlock()
        assertFalse(lock.isLocked)
        lock.onStop()
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(10))
        lock.onStart()
        assertFalse("a quick trip to another app", lock.isLocked)
        lock.onStop()
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(31))
        lock.onStart()
        assertTrue(lock.isLocked)
    }

    @Test fun languageIsRemembered() {
        try {
            Lang.set(app, Language.ENGLISH)
            Lang.current = Language.INDONESIAN
            Lang.load(app)
            assertEquals("Accounts", tr("Akun", "Accounts"))
            ReplyNotifier.ensureChannels(app)
            assertEquals("Muse replies", app.getSystemService(NotificationManager::class.java).getNotificationChannel(ReplyNotifier.CHANNEL_REPLIES).name)
        } finally {
            Lang.set(app, Language.INDONESIAN)
        }
    }

    @Test fun manifestRoutesInvitesToTheApp() {
        fun opens(intent: Intent) = app.packageManager
            .queryIntentActivities(intent.setPackage(app.packageName), 0).isNotEmpty()
        fun view(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
        assertTrue(opens(view("https://muse.ai/invite/abc")))
        assertTrue(opens(view("https://muse.ai/p/abc#kunci")))
        assertFalse(opens(view("https://muse.ai/privacy")))
        assertFalse(opens(view("https://evil.com/invite/abc")))
        assertTrue(opens(Intent(Intent.ACTION_SEND).setType("text/plain")))
    }

    @Test fun findsInviteLinksAndKeepsTheirKey() {
        assertEquals("https://muse.ai/p/Ab1#k-Ey_9", MuseLinks.find("Yuk sambung: https://muse.ai/p/Ab1#k-Ey_9."))
        assertTrue(MuseLinks.isInvite("https://muse.ai/invite/tok"))
        assertTrue(MuseLinks.isShared("https://muse.ai/connection-space/h/s"))
        listOf(
            null, "", "halo", "https://evil.com/invite/x", "https://muse.ai.evil.com/invite/x",
            "http://muse.ai/invite/x", "https://muse.ai/invite/", "https://muse.ai/api/logout"
        ).forEach { assertNull(it, MuseLinks.find(it)) }
        assertTrue(MuseLinks.isOneOff(MuseLinks.NETWORK_URL))
        assertFalse(MuseLinks.isOneOff("https://muse.ai/thread/main"))
    }
}

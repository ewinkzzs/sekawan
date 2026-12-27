package com.museai.container

import com.museai.container.ui.AccountSort
import com.museai.container.ui.MuseAccount
import com.museai.container.ui.MuseUsageQuota
import com.museai.container.ui.formatRelativeTime
import com.museai.container.ui.lowQuotaSuggestion
import com.museai.container.ui.recommendAccount
import com.museai.container.ui.sortAccounts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private fun acc(id: String, used: Int?, expired: Boolean = false, label: String = id) = MuseAccount(
        id = id,
        label = label,
        sessionExpired = expired,
        usageQuota = used?.let { MuseUsageQuota(weeklyUsedPercent = it) }
    )

    @Test fun onlyRealMuseHostsAreTrusted() {
        listOf("https://muse.ai", "https://muse.ai/c/1?a=b|c#x", "https://www.muse.ai/").forEach {
            assertTrue(it, MuseOrigin.isMuseUrl(it))
        }
        listOf(
            "http://muse.ai/", "https://muse.ai.evil.com/", "https://evilmuse.ai/", "https://evil.com/?next=muse.ai",
            "https://evil.com/muse.ai", "https://muse.ai@evil.com/", "javascript:muse.ai", "", null
        ).forEach { assertFalse("$it", MuseOrigin.isMuseUrl(it)) }
    }

    @Test fun recommendsMostTokensButNeverExpiredOrEmpty() {
        val list = listOf(acc("a", 90), acc("b", 20), acc("c", 0, expired = true), acc("d", null), acc("e", 100))
        assertEquals("b", recommendAccount(list)?.id)
        assertNull(recommendAccount(listOf(acc("e", 100), acc("d", null))))
    }

    @Test fun suggestsSwitchOnlyWhenActiveIsLow() {
        val good = acc("good", 10)
        assertNull(lowQuotaSuggestion(acc("x", 50), listOf(good)))
        assertEquals("good", lowQuotaSuggestion(acc("x", 95), listOf(good))?.id)
        assertNull(lowQuotaSuggestion(acc("x", 95), listOf(acc("y", 90))))
    }

    @Test fun sorting() {
        val list = listOf(acc("1", 50, label = "Muse 10"), acc("2", null, label = "Muse 2"), acc("3", 5, label = "muse 1"))
        assertEquals(listOf("3", "1", "2"), sortAccounts(list, AccountSort.QUOTA).map { it.id })
        assertEquals(listOf("3", "2", "1"), sortAccounts(list, AccountSort.NAME).map { it.id })
    }

    @Test fun relativeTime() {
        val now = 10L * 86_400_000L
        assertEquals("belum pernah", formatRelativeTime(0, now))
        assertEquals("baru saja", formatRelativeTime(now + 5000, now))
        assertEquals("59 menit lalu", formatRelativeTime(now - 59 * 60_000L, now))
        assertEquals("2 hari lalu", formatRelativeTime(now - 49 * 3_600_000L, now))
    }

    @Test fun warmLimitFollowsRam() {
        val gb = 1024L * 1024L * 1024L
        assertEquals(listOf(2, 3, 4, 6), listOf(3L, 4L, 6L, 12L).map { maxWarmWebViews(it * gb, false) })
        assertEquals(2, maxWarmWebViews(12 * gb, true))
    }

    @Test fun avatarDecodeIsDownsampled() {
        assertEquals(1, AccountRepository.avatarSampleSize(300, 200, 256))
        assertEquals(32, AccountRepository.avatarSampleSize(12000, 9000, 256))
    }
}

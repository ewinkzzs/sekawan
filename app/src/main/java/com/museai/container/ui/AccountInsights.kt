package com.museai.container.ui

import com.museai.container.TokenReset
import com.museai.container.tr
import java.util.Locale

enum class AccountSort(val id: String) {
    QUOTA("quota"),
    RECENT("recent"),
    NAME("name");

    val label: String
        get() = when (this) {
            QUOTA -> tr("Sisa token", "Tokens left")
            RECENT -> tr("Terakhir dibuka", "Last opened")
            NAME -> tr("Nama", "Name")
        }

    companion object {
        fun fromId(id: String?): AccountSort = entries.firstOrNull { it.id == id } ?: QUOTA
    }
}

enum class ThemeMode(val id: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    val label: String
        get() = when (this) {
            SYSTEM -> tr("Ikuti sistem", "System")
            LIGHT -> tr("Terang", "Light")
            DARK -> tr("Gelap", "Dark")
        }

    companion object {
        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class QuotaLevel { UNKNOWN, OK, LOW, EMPTY }

/** Remaining weekly percentage, or null when it was never read. */
val MuseAccount.weeklyLeft: Int?
    get() = usageQuota?.weeklyUsedPercent?.let { (100 - it).coerceIn(0, 100) }

val MuseAccount.quotaLevel: QuotaLevel
    get() = when (val left = weeklyLeft) {
        null -> QuotaLevel.UNKNOWN
        0 -> QuotaLevel.EMPTY
        in 1..LOW_QUOTA_PERCENT -> QuotaLevel.LOW
        else -> QuotaLevel.OK
    }

const val LOW_QUOTA_PERCENT = 15
private const val STALE_QUOTA_MS = 24L * 60L * 60L * 1000L

fun MuseAccount.isQuotaStale(nowMs: Long): Boolean {
    val synced = usageQuota?.syncedAtEpochMs ?: return false
    return synced > 0L && nowMs - synced > STALE_QUOTA_MS
}

fun sortAccounts(accounts: List<MuseAccount>, sort: AccountSort): List<MuseAccount> = when (sort) {
    AccountSort.QUOTA -> accounts.sortedWith(
        compareBy<MuseAccount> { it.sessionExpired }
            .thenByDescending { it.weeklyLeft ?: -1 }
            .thenByDescending { it.lastOpenedEpochMs }
    )
    AccountSort.RECENT -> accounts.sortedByDescending { it.lastOpenedEpochMs }
    AccountSort.NAME -> accounts.sortedWith { a, b -> compareNatural(a.label, b.label) }
}

fun filterAccounts(accounts: List<MuseAccount>, query: String): List<MuseAccount> {
    val q = query.trim().lowercase(Locale.ROOT)
    if (q.isEmpty()) return accounts
    return accounts.filter {
        it.label.lowercase(Locale.ROOT).contains(q) ||
            it.detectedName?.lowercase(Locale.ROOT)?.contains(q) == true
    }
}

/** The signed-in account with the most weekly tokens left. Null when no account qualifies. */
fun recommendAccount(accounts: List<MuseAccount>, excludeId: String? = null): MuseAccount? =
    accounts
        .filter { it.id != excludeId && !it.sessionExpired && (it.weeklyLeft ?: 0) > 0 }
        .maxWithOrNull(compareBy<MuseAccount> { it.weeklyLeft ?: 0 }.thenBy { it.lastOpenedEpochMs })

fun formatRelativeTime(epochMs: Long, nowMs: Long): String {
    if (epochMs <= 0L) return tr("belum pernah", "never")
    val minutes = ((nowMs - epochMs) / 60_000L).coerceAtLeast(0L)
    return when {
        minutes < 1L -> tr("baru saja", "just now")
        minutes < 60L -> tr("$minutes menit lalu", "$minutes min ago")
        minutes < 24L * 60L -> tr("${minutes / 60L} jam lalu", "${minutes / 60L} h ago")
        else -> tr("${minutes / (24L * 60L)} hari lalu", "${minutes / (24L * 60L)} d ago")
    }
}

fun accountStatusLine(account: MuseAccount, nowMs: Long = System.currentTimeMillis()): String {
    val quota = account.usageQuota
    return when {
        account.sessionExpired -> tr("Sesi berakhir, perlu login ulang", "Session ended, sign in again")
        account.status == AccountStatus.NEW -> tr("Belum dibuka", "Not opened yet")
        quota == null || account.weeklyLeft == null -> tr("Token belum terbaca", "Tokens not read yet")
        TokenReset.hasPassed(account, nowMs) -> tr("Sudah reset, buka untuk membaca token", "Reset passed, open to read tokens")
        account.weeklyLeft == 0 && quota.additionalLeftText.isNotEmpty() -> tr("Weekly habis, tambahan ${quota.additionalLeftText}", "Weekly used up, extra ${quota.additionalLeftText}")
        quota.weeklyResetText.isNotEmpty() -> tr("Reset ${quota.weeklyResetText}", "Resets ${quota.weeklyResetText}")
        else -> tr("Token weekly tersisa", "Weekly tokens left")
    }
}

fun formatCompactDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    return when {
        hours > 0L -> tr("$hours j $minutes m", "$hours h $minutes m")
        minutes > 0L -> "$minutes m"
        else -> tr("$totalSeconds d", "$totalSeconds s")
    }
}

fun formatBytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return when {
        mb >= 1024.0 -> String.format(Locale.US, "%.1f GB", mb / 1024.0)
        mb >= 1.0 -> String.format(Locale.US, "%.0f MB", mb)
        else -> "${bytes / 1024L} KB"
    }
}

/** Natural order, so "Muse 2" sorts before "Muse 10". */
internal fun compareNatural(a: String, b: String): Int {
    val ta = NATURAL_TOKEN.findAll(a.lowercase(Locale.ROOT)).map { it.value }.toList()
    val tb = NATURAL_TOKEN.findAll(b.lowercase(Locale.ROOT)).map { it.value }.toList()
    for (i in 0 until minOf(ta.size, tb.size)) {
        val na = ta[i].toLongOrNull()
        val nb = tb[i].toLongOrNull()
        val c = if (na != null && nb != null) na.compareTo(nb) else ta[i].compareTo(tb[i])
        if (c != 0) return c
    }
    return ta.size - tb.size
}

private val NATURAL_TOKEN = Regex("\\d+|\\D+")

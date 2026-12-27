package com.museai.container.ui

import java.util.Locale

enum class AccountSort(val id: String, val label: String) {
    QUOTA("quota", "Sisa token"),
    RECENT("recent", "Terakhir dibuka"),
    NAME("name", "Nama");

    companion object {
        fun fromId(id: String?): AccountSort = entries.firstOrNull { it.id == id } ?: QUOTA
    }
}

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "Ikuti sistem"),
    LIGHT("light", "Terang"),
    DARK("dark", "Gelap");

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
    if (epochMs <= 0L) return "belum pernah"
    val minutes = ((nowMs - epochMs) / 60_000L).coerceAtLeast(0L)
    return when {
        minutes < 1L -> "baru saja"
        minutes < 60L -> "$minutes menit lalu"
        minutes < 24L * 60L -> "${minutes / 60L} jam lalu"
        else -> "${minutes / (24L * 60L)} hari lalu"
    }
}

fun accountStatusLine(account: MuseAccount): String {
    val quota = account.usageQuota
    return when {
        account.sessionExpired -> "Sesi berakhir, perlu login ulang"
        account.status == AccountStatus.NEW -> "Belum dibuka"
        quota == null || account.weeklyLeft == null -> "Token belum terbaca"
        account.weeklyLeft == 0 && quota.additionalLeftText.isNotEmpty() -> "Weekly habis, tambahan ${quota.additionalLeftText}"
        quota.weeklyResetText.isNotEmpty() -> "Reset ${quota.weeklyResetText}"
        else -> "Token weekly tersisa"
    }
}

fun formatCompactDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    return when {
        hours > 0L -> "$hours j $minutes m"
        minutes > 0L -> "$minutes m"
        else -> "$totalSeconds d"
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

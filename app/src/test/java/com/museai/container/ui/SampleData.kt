package com.museai.container.ui

object SampleData {
    const val NOW = 1_766_800_000_000L
    private fun quota(used: Int, reset: String, hours: Long, extra: String = "", extraUsed: Int? = null) = MuseUsageQuota(
        planName = "Pro", weeklyUsedPercent = used, weeklyResetText = reset, additionalUsedPercent = extraUsed,
        additionalLeftText = extra, additionalPermanent = extra.isNotEmpty(),
        syncedAtEpochMs = NOW - hours * 3_600_000L, syncedAtText = "27 Des, 09:12"
    )
    private fun acc(id: String, label: String, accent: AccentPreset, icon: AvatarIconPreset, used: Int?, reset: String = "", hoursAgo: Long = 2,
                    unread: Int = 0, expired: Boolean = false, status: AccountStatus = AccountStatus.ACTIVE, extra: String = "", extraUsed: Int? = null) =
        MuseAccount(id = id, label = label, status = status, accentId = accent.id, avatarIconId = icon.id, openCount = 12,
            totalSessionSeconds = 5400, lastOpenedEpochMs = NOW - hoursAgo * 3_600_000L, unreadCount = unread, sessionExpired = expired,
            usageQuota = used?.let { quota(it, reset, hoursAgo, extra, extraUsed) })

    val accounts = listOf(
        acc("1", "Studio A", AccentPreset.CYAN, AvatarIconPreset.INITIALS, 38, "Dec 30, 9:00 AM", 1, unread = 2),
        acc("2", "Klien Bandung", AccentPreset.TEAL, AvatarIconPreset.WORK, 9, "Jan 1, 7:30 AM", 5, extra = "1.2M left", extraUsed = 40),
        acc("3", "Riset", AccentPreset.LAVENDER, AvatarIconPreset.CODE, 92, "Dec 28, 1:00 PM", 0, unread = 1),
        acc("4", "Pribadi", AccentPreset.PINK, AvatarIconPreset.HEADPHONES, 100, "Dec 29, 8:00 PM", 26),
        acc("5", "Cadangan", AccentPreset.ORANGE, AvatarIconPreset.BOLT, 20, "Dec 31, 6:00 AM", 80, expired = true),
        acc("6", "Muse 6", AccentPreset.YELLOW, AvatarIconPreset.INITIALS, null, status = AccountStatus.NEW)
    )
    val telemetry = HomeTelemetry(deviceRamPercent = 61, museOnline = true, museLatencyMs = 84, profileStorageBytes = 214L * 1024 * 1024,
        appHeapUsedMb = 42, appHeapMaxMb = 256, lastUpdatedText = "10:01:22")
}

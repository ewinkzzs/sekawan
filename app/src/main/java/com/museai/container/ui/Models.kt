package com.museai.container.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.museai.container.tr

enum class AccountStatus { ACTIVE, NEW }

enum class HomeTab {
    ACCOUNTS, GROUP_ROOM, NETWORK, MONITOR, SETTINGS;

    val label: String
        get() = when (this) {
            ACCOUNTS -> tr("Akun", "Accounts")
            GROUP_ROOM -> tr("Grup", "Group")
            NETWORK -> "Network"
            MONITOR -> tr("Sesi", "Sessions")
            SETTINGS -> tr("Setelan", "Settings")
        }
}

enum class AccentPreset(
    val id: String,
    private val indonesian: String,
    private val english: String,
    val color: Color
) {
    ORANGE("emerald", "Oranye", "Orange", Color(0xFFC2410C)),
    TEAL("mint", "Hijau", "Green", Color(0xFF15803D)),
    CYAN("cyan", "Biru", "Blue", Color(0xFF2563EB)),
    LAVENDER("lavender", "Ungu", "Purple", Color(0xFF6D4AE6)),
    PINK("coral", "Merah muda", "Pink", Color(0xFFBE3A78)),
    YELLOW("amber", "Oker", "Ochre", Color(0xFF8F5600));

    val label: String get() = tr(indonesian, english)

    companion object {
        fun fromId(id: String): AccentPreset =
            entries.firstOrNull { it.id == id } ?: ORANGE
    }
}

enum class AvatarIconPreset(
    val id: String,
    private val indonesian: String,
    private val english: String
) {
    INITIALS("initials", "Inisial", "Initials"),
    PERSON("person", "Profil", "Profile"),
    HEADPHONES("headphones", "Audio", "Audio"),
    WORK("work", "Kerja", "Work"),
    CODE("code", "Kode", "Code"),
    FACE("face", "Santai", "Casual"),
    BOLT("bolt", "Cepat", "Fast");

    val label: String get() = tr(indonesian, english)

    companion object {
        fun fromId(id: String?): AvatarIconPreset =
            entries.firstOrNull { it.id == id } ?: INITIALS
    }
}

@Immutable
data class MuseUsageQuota(
    val planName: String = "",
    val weeklyUsedPercent: Int? = null,
    val weeklyResetText: String = "",
    /** Exact reset time when muse.ai reports one, otherwise 0. */
    val weeklyResetsAtMs: Long = 0L,
    val additionalUsedPercent: Int? = null,
    val additionalLeftText: String = "",
    val additionalPermanent: Boolean = false,
    val syncedAtEpochMs: Long = 0L,
    val syncedAtText: String = ""
)

@Immutable
data class MuseAccount(
    val id: String,
    val label: String,
    val status: AccountStatus = AccountStatus.NEW,
    val accentId: String = AccentPreset.ORANGE.id,
    val avatarPath: String? = null,
    val avatarIconId: String = AvatarIconPreset.INITIALS.id,
    val lastOpenedText: String = "Belum dibuka",
    val targetUrl: String = MUSE_BASE_URL,
    val openCount: Int = 0,
    val totalSessionSeconds: Long = 0L,
    val lastOpenedEpochMs: Long = 0L,
    val usageQuota: MuseUsageQuota? = null,
    val detectedName: String? = null,
    val vmState: String? = null,
    val vmName: String? = null,
    val sessionExpired: Boolean = false,
    val unreadCount: Int = 0,
    val pendingApprovalsCount: Int = 0,
    val scheduledTasks: List<String> = emptyList()
) {
    val accentColor: Color
        get() = AccentPreset.fromId(accentId).color

    val initials: String
        get() = label
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "M" }

    companion object {
        const val MUSE_BASE_URL = "https://muse.ai"
    }
}

@Immutable
data class DailyActivityPoint(
    val dayLabel: String,
    val count: Int
)

@Immutable
data class HomeTelemetry(
    val appHeapUsedMb: Int = 0,
    val appHeapMaxMb: Int = 1,
    val deviceRamUsedGb: Float = 0f,
    val deviceRamTotalGb: Float = 0f,
    val deviceRamPercent: Int = 0,
    val profileStorageBytes: Long = 0L,
    val deviceFreeGb: Float = 0f,
    val webViewVersion: String = "-",
    val multiProfileSupported: Boolean = true,
    val warmWebViewCount: Int = 0,
    val cookieProfileCount: Int = 0,
    val museOnline: Boolean? = null,
    val museLatencyMs: Long? = null,
    val museHttpStatus: Int? = null,
    val isProbing: Boolean = false,
    val lastUpdatedText: String = "-"
)

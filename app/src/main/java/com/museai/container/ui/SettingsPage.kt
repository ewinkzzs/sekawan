package com.museai.container.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.museai.container.Language
import com.museai.container.tr

data class UpdateUiState(
    val enabled: Boolean = false,
    val latestVersion: String? = null,
    val notes: String = "",
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val progress: Int = 0,
    val message: String? = null
)

data class NotificationState(
    val allowed: Boolean = true,
    val unrestrictedBattery: Boolean = true
)

@Composable
fun SettingsPage(state: HomeState, actions: HomeActions, onOpenGuide: () -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "title") { PageTitle(tr("Setelan", "Settings")) }
        if (state.update.latestVersion != null) {
            item(key = "version") { VersionCard(state, actions) }
        }
        item(key = "guide") {
            SectionCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = onOpenGuide)
                        .heightIn(min = 64.dp)
                        .padding(start = 18.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tr("Panduan", "Guide"), style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
                        Text(
                            tr("Akun, Network, SPV, dan Grup", "Accounts, Network, supervisor, and Group"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MuseColors.TextSecondary
                        )
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MuseColors.TextMuted)
                }
            }
        }
        item(key = "theme") {
            PickerCard(tr("Tampilan", "Appearance")) {
                SegmentedPicker(ThemeMode.entries, state.themeMode, { it.label }, actions.changeTheme)
            }
        }
        item(key = "monitor") {
            SectionCard {
                Column {
                    ToggleRow(
                        tr("Notifikasi balasan", "Reply notifications"),
                        tr(
                            "Akun yang terbuka di memori dipantau terus. Akun lain dicek tiap 15 menit. Matikan untuk hemat baterai.",
                            "Accounts open in memory are watched all the time. Others are checked every 15 minutes. Turn off to save battery."
                        ),
                        state.backgroundMonitor,
                        onChange = actions.changeBackgroundMonitor
                    )
                    RowDivider()
                    ToggleRow(
                        tr("Kabari saat token reset", "Tell me when tokens reset"),
                        tr("Untuk akun yang tokennya habis.", "For accounts that ran out."),
                        state.resetAlerts,
                        onChange = actions.changeResetAlerts
                    )
                    if (state.backgroundMonitor || state.resetAlerts) {
                        if (!state.notifications.allowed) {
                            SettingsAction(
                                tr("Izinkan notifikasi", "Allow notifications"),
                                tr("Android masih memblokirnya", "Android is still blocking them"),
                                actions.allowNotifications
                            )
                        } else {
                            if (!state.notifications.unrestrictedBattery) {
                                SettingsAction(
                                    tr("Izinkan jalan di latar", "Allow running in the background"),
                                    tr("Tanpa ini Android bisa menunda notifikasi", "Without this Android may delay notifications"),
                                    actions.allowBackground
                                )
                            }
                            SettingsAction(tr("Kirim notifikasi percobaan", "Send a test notification"), null, actions.testNotification)
                        }
                    }
                }
            }
        }
        item(key = "lock") {
            SectionCard {
                ToggleRow(
                    tr("Kunci sidik jari", "Fingerprint lock"),
                    tr(
                        "Sekawan terkunci setelah ditinggal 30 detik. Bisa juga dibuka dengan PIN HP.",
                        "Sekawan locks after 30 seconds away. The phone PIN works too."
                    ),
                    state.appLock,
                    onChange = actions.changeAppLock
                )
            }
        }
        item(key = "office") {
            SectionCard {
                ToggleRow(
                    tr("Kantor virtual", "Virtual office"),
                    tr(
                        "Lihat tiap akun di mejanya, di tab Sesi. Saat mati, kantor tidak dijalankan sama sekali.",
                        "See each account at its desk in the Sessions tab. When off, it does not run at all."
                    ),
                    state.officeEnabled,
                    onChange = actions.changeOffice
                )
            }
        }
        item(key = "privacy") {
            SectionCard {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Data dan privasi", "Data and privacy"), style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
                    Text(
                        tr(
                            "Login tiap akun tersimpan terpisah di HP ini dan tidak ikut dicadangkan ke cloud.",
                            "Each account's sign-in is stored separately on this phone and is not backed up to the cloud."
                        ) + " " + if (state.groupIsLocal) {
                            tr(
                                "Obrolan grup disimpan di HP, dan pesannya hanya dikirim ke muse.ai lewat akun yang kamu pilih.",
                                "Group chats stay on the phone, and their messages only go to muse.ai through the accounts you pick."
                            )
                        } else {
                            tr(
                                "Obrolan grup disimpan di server grup yang diatur saat aplikasi ini dibuat.",
                                "Group chats are stored on the group server set when this app was built."
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MuseColors.TextSecondary
                    )
                }
            }
        }
        item(key = "language") {
            SectionCard {
                Row(
                    modifier = Modifier.padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        tr("Bahasa", "Language"),
                        style = MaterialTheme.typography.titleMedium,
                        color = MuseColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    SegmentedPicker(
                        Language.entries, state.language, { it.label }, actions.changeLanguage,
                        modifier = Modifier.weight(2f)
                    )
                }
            }
        }
        if (state.update.latestVersion == null) {
            item(key = "version") { VersionCard(state, actions) }
        }
    }
}

@Composable
private fun PickerCard(title: String, picker: @Composable () -> Unit) {
    SectionCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
            picker()
        }
    }
}

@Composable
internal fun ToggleRow(title: String, note: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
            Text(note, style = MaterialTheme.typography.bodyMedium, color = MuseColors.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MuseColors.Accent,
                checkedThumbColor = MuseColors.InkOnAccent,
                uncheckedTrackColor = MuseColors.SurfaceSoft,
                uncheckedThumbColor = MuseColors.TextMuted,
                uncheckedBorderColor = MuseColors.TextMuted
            )
        )
    }
}

@Composable
private fun RowDivider() = HorizontalDivider(color = MuseColors.BorderSubtle, modifier = Modifier.padding(horizontal = 18.dp))

/** A row that leads somewhere. A note means something still needs the user's attention. */
@Composable
private fun SettingsAction(title: String, attention: String?, onClick: () -> Unit) {
    RowDivider()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(start = 18.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
            if (attention != null) {
                Text(attention, style = MaterialTheme.typography.bodyMedium, color = MuseColors.StatusWarnText)
            }
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MuseColors.TextMuted)
    }
}

@Composable
private fun VersionCard(state: HomeState, actions: HomeActions) {
    SectionCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Sekawan ${state.installedVersion}", style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
            Text(
                tr(
                    "Bukan aplikasi resmi Meta.",
                    "Not an official Meta app."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MuseColors.TextSecondary
            )
            if (state.update.enabled) UpdateSection(state.update, actions.checkUpdate, actions.installUpdate)
        }
    }
}

@Composable
private fun UpdateSection(update: UpdateUiState, onCheck: () -> Unit, onInstall: () -> Unit) {
    val message = update.message
    if (message != null) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MuseColors.TextSecondary)
    }
    if (update.latestVersion != null && update.notes.isNotBlank()) {
        HorizontalDivider(color = MuseColors.BorderSubtle)
        Text(
            update.notes.take(1200),
            style = MaterialTheme.typography.bodyMedium,
            color = MuseColors.TextSecondary
        )
    }
    if (update.isDownloading) {
        LinearProgressIndicator(
            progress = { update.progress / 100f },
            color = MuseColors.Accent,
            trackColor = MuseColors.SurfaceMuted,
            modifier = Modifier.fillMaxWidth()
        )
    }
    PillButton(
        onClick = if (update.latestVersion != null) onInstall else onCheck,
        enabled = !update.isChecking && !update.isDownloading,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            when {
                update.isDownloading -> tr("Mengunduh ${update.progress}%", "Downloading ${update.progress}%")
                update.isChecking -> tr("Memeriksa", "Checking")
                update.latestVersion != null -> tr("Pasang versi ${update.latestVersion}", "Install version ${update.latestVersion}")
                else -> tr("Periksa pembaruan", "Check for updates")
            },
            style = MaterialTheme.typography.labelLarge
        )
    }
}

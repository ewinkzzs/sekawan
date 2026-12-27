package com.museai.container.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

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
fun SettingsPage(
    themeMode: ThemeMode,
    backgroundMonitor: Boolean,
    notifications: NotificationState,
    installedVersion: String,
    groupIsLocal: Boolean,
    update: UpdateUiState,
    onThemeChange: (ThemeMode) -> Unit,
    onBackgroundMonitorChange: (Boolean) -> Unit,
    onAllowNotifications: () -> Unit,
    onAllowBackground: () -> Unit,
    onTestNotification: () -> Unit,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "title") { PageTitle("Setelan") }
        item(key = "theme") {
            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Tampilan", style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
                    ThemePicker(themeMode, onThemeChange)
                }
            }
        }
        item(key = "monitor") {
            SectionCard {
                Column {
                Row(
                    modifier = Modifier
                        .toggleable(
                            value = backgroundMonitor,
                            role = Role.Switch,
                            onValueChange = onBackgroundMonitorChange
                        )
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Notifikasi balasan", style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
                        Text(
                            "Akun yang terbuka di memori dipantau terus. Akun lain dicek tiap 15 menit. Matikan untuk hemat baterai.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MuseColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = backgroundMonitor,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MuseColors.Accent,
                            checkedThumbColor = MuseColors.InkOnAccent
                        )
                    )
                }
                if (backgroundMonitor) {
                    if (!notifications.allowed) {
                        SettingsAction("Izinkan notifikasi", "Android masih memblokirnya", onAllowNotifications, true)
                    } else {
                        if (!notifications.unrestrictedBattery) {
                            SettingsAction(
                                "Izinkan jalan di latar",
                                "Tanpa ini Android bisa menunda notifikasi",
                                onAllowBackground,
                                true
                            )
                        }
                        SettingsAction("Kirim notifikasi percobaan", null, onTestNotification, false)
                    }
                }
                }
            }
        }
        item(key = "privacy") {
            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Data dan privasi", style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
                    Text(
                        "Login tiap akun tersimpan terpisah di HP ini dan tidak ikut dicadangkan ke cloud. " +
                            if (groupIsLocal) {
                                "Obrolan grup disimpan di HP, dan pesannya hanya dikirim ke muse.ai lewat akun yang kamu pilih."
                            } else {
                                "Obrolan grup disimpan di server grup yang diatur saat aplikasi ini dibuat."
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MuseColors.TextSecondary
                    )
                }
            }
        }
        item(key = "version") {
            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sekawan $installedVersion", style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
                    Text(
                        "Berdasarkan Muse Multi karya peraja, lisensi MIT. Bukan aplikasi resmi Meta.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MuseColors.TextSecondary
                    )
                    if (update.enabled) UpdateSection(update, onCheckUpdate, onInstallUpdate)
                }
            }
        }
    }
}

@Composable
private fun SettingsAction(title: String, note: String?, onClick: () -> Unit, attention: Boolean) {
    HorizontalDivider(color = MuseColors.BorderSubtle, modifier = Modifier.padding(horizontal = 16.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MuseColors.AccentText)
        if (note != null) {
            Text(
                note,
                style = MaterialTheme.typography.bodyMedium,
                color = if (attention) MuseColors.StatusWarnText else MuseColors.TextSecondary
            )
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
                update.isDownloading -> "Mengunduh ${update.progress}%"
                update.isChecking -> "Memeriksa"
                update.latestVersion != null -> "Pasang versi ${update.latestVersion}"
                else -> "Periksa pembaruan"
            },
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun ThemePicker(selected: ThemeMode, onChange: (ThemeMode) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MuseColors.SurfaceSoft)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ThemeMode.entries.forEach { mode ->
            val on = mode == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (on) MuseColors.AccentSoft else Color.Transparent)
                    .selectable(selected = on, role = Role.RadioButton, onClick = { onChange(mode) })
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    mode.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) MuseColors.AccentText else MuseColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

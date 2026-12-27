package com.museai.container.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Muse Network per account: its connections live on muse.ai, invites arrive as links. */
@Composable
fun NetworkPage(
    accounts: List<MuseAccount>,
    onOpenNetwork: (MuseAccount) -> Unit,
    onPasteInvite: () -> Unit,
    onAddAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "title") { PageTitle("Network") }
        item(key = "invite") {
            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Dapat undangan?", style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
                    Text(
                        "Salin tautannya lalu tempel di sini, atau bagikan langsung ke Sekawan. Kamu pilih akun mana yang menerimanya.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MuseColors.TextSecondary
                    )
                    PillButton(
                        onClick = if (accounts.isEmpty()) onAddAccount else onPasteInvite,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Text(
                            if (accounts.isEmpty()) "Tambah akun dulu" else "Tempel undangan",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
        if (accounts.isNotEmpty()) {
            item(key = "accounts") {
                SectionCard {
                    Column(modifier = Modifier.padding(vertical = 12.dp)) {
                        Text(
                            "Network tiap akun",
                            style = MaterialTheme.typography.titleMedium,
                            color = MuseColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Text(
                            "Undang orang, ikuti percakapan antar-Muse, dan atur apa yang boleh dibagikan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MuseColors.TextSecondary,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp)
                        )
                        accounts.forEach { AccountChoiceRow(it, onOpenNetwork) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountChoiceRow(account: MuseAccount, onSelect: (MuseAccount) -> Unit) {
    Surface(onClick = { onSelect(account) }, color = Color.Transparent) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AccountAvatar(account, size = 40.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    account.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MuseColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val (note, color) = when {
                    account.sessionExpired -> "Perlu login ulang" to MuseColors.StatusDanger
                    account.pendingApprovalsCount > 0 ->
                        "${account.pendingApprovalsCount} menunggu persetujuan" to MuseColors.StatusWarnText
                    else -> null to MuseColors.TextSecondary
                }
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = color)
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                null,
                tint = MuseColors.TextMuted,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/** Asks which account should open a link that came from outside the app. */
@Composable
fun LinkAccountContent(isInvite: Boolean, accounts: List<MuseAccount>, onSelect: (MuseAccount) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        Text(
            if (isInvite) "Terima undangan dengan akun mana?" else "Buka tautan dengan akun mana?",
            style = MaterialTheme.typography.headlineSmall,
            color = MuseColors.TextPrimary,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Text(
            if (isInvite) {
                "Halaman undangan terbuka di akun itu. Belum ada yang tersambung sampai kamu menyetujuinya di sana."
            } else {
                "Tautan muse.ai terbuka di akun yang kamu pilih."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MuseColors.TextSecondary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
        )
        accounts.forEach { AccountChoiceRow(it, onSelect) }
    }
}

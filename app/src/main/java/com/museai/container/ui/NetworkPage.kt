package com.museai.container.ui

import com.museai.container.tr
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
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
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
    onOpenGuide: () -> Unit,
    spv: SpvUiState,
    spvActions: SpvActions,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "title") { PageTitle("Network") {
                HeaderIconButton(
                    Icons.AutoMirrored.Rounded.HelpOutline,
                    tr("Cara memakai Network", "How to use Network"),
                    onOpenGuide,
                    container = MuseColors.SurfaceWhite
                )
            } }
        item(key = "invite") {
            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Dapat undangan?", "Got an invite?"), style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
                    Text(
                        tr("Salin tautannya lalu tempel di sini, atau bagikan langsung ke Sekawan. Kamu pilih akun mana yang menerimanya.", "Copy the link and paste it here, or share it straight to Sekawan. You choose which account accepts it."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MuseColors.TextSecondary
                    )
                    PillButton(
                        onClick = if (accounts.isEmpty()) onAddAccount else onPasteInvite,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Text(
                            if (accounts.isEmpty()) tr("Tambah akun dulu", "Add an account first") else tr("Tempel undangan", "Paste invite"),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
        if (spv.showCard && (accounts.size > 1 || spv.team != null)) {
            item(key = "spv") { SpvCard(accounts, spv, spvActions) }
        }
        if (accounts.isNotEmpty()) {
            item(key = "accounts") {
                SectionCard {
                    Column(modifier = Modifier.padding(vertical = 12.dp)) {
                        Text(
                            tr("Network tiap akun", "Network per account"),
                            style = MaterialTheme.typography.titleMedium,
                            color = MuseColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Text(
                            tr("Undang orang, ikuti percakapan antar-Muse, dan atur apa yang boleh dibagikan.", "Invite people, follow Muse-to-Muse conversations, and control what may be shared."),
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
    Surface(
        onClick = { onSelect(account) },
        color = Color.Transparent,
        modifier = Modifier.guideMark("network:${account.id}")
    ) {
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
                    account.sessionExpired -> tr("Perlu login ulang", "Sign in again") to MuseColors.StatusDanger
                    account.pendingApprovalsCount > 0 ->
                        tr("${account.pendingApprovalsCount} menunggu persetujuan", "${account.pendingApprovalsCount} waiting for approval") to MuseColors.StatusWarnText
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
            if (isInvite) tr("Terima undangan dengan akun mana?", "Which account accepts this invite?") else tr("Buka tautan dengan akun mana?", "Which account opens this link?"),
            style = MaterialTheme.typography.headlineSmall,
            color = MuseColors.TextPrimary,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Text(
            if (isInvite) {
                tr("Halaman undangan terbuka di akun itu. Belum ada yang tersambung sampai kamu menyetujuinya di sana.", "The invite page opens in that account. Nothing is connected until you approve it there.")
            } else {
                tr("Tautan muse.ai terbuka di akun yang kamu pilih.", "The muse.ai link opens in the account you choose.")
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MuseColors.TextSecondary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
        )
        accounts.forEach { AccountChoiceRow(it, onSelect) }
    }
}

package com.museai.container.ui

import com.museai.container.tr
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MuseSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MuseColors.SurfaceWhite,
        contentColor = MuseColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) { content() }
}

@Composable
fun AccountDetailContent(
    account: MuseAccount,
    isWarm: Boolean,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onPickPhoto: () -> Unit,
    onSync: () -> Unit,
    onNetwork: () -> Unit,
    onCloseTab: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit,
    nowMs: Long = System.currentTimeMillis()
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AccountAvatar(account, size = 56.dp, showLiveDot = isWarm)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    account.label,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MuseColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    account.detectedName ?: tr("Dibuka ${formatRelativeTime(account.lastOpenedEpochMs, nowMs)}", "Opened ${formatRelativeTime(account.lastOpenedEpochMs, nowMs)}"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MuseColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        QuotaPanel(account, nowMs, Modifier.padding(horizontal = 20.dp, vertical = 16.dp))

        PillButton(
            onClick = onOpen,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) { Text(if (account.sessionExpired) tr("Login ulang", "Sign in again") else tr("Buka akun", "Open account"), style = MaterialTheme.typography.labelLarge) }

        Column(modifier = Modifier.padding(top = 12.dp)) {
            SheetAction(
                Icons.Rounded.Sync,
                if (isWarm) tr("Baca ulang sisa token", "Refresh tokens left") else tr("Buka dan baca sisa token", "Open and read tokens left"),
                onSync
            )
            SheetAction(Icons.Rounded.Hub, tr("Buka Muse Network", "Open Muse Network"), onNetwork)
            SheetAction(Icons.Rounded.Edit, tr("Ubah nama, ikon, dan warna", "Edit name, icon, and color"), onEdit)
            SheetAction(Icons.Rounded.PhotoLibrary, tr("Pilih foto dari galeri", "Choose a photo"), onPickPhoto)
            if (isWarm) SheetAction(Icons.Rounded.Memory, tr("Tutup dari memori, login tetap ada", "Close from memory, stay signed in"), onCloseTab)
            HorizontalDivider(color = MuseColors.BorderSubtle, modifier = Modifier.padding(vertical = 6.dp))
            SheetAction(Icons.Rounded.RestartAlt, tr("Keluar dan bersihkan sesi", "Sign out and clear session"), onReset, MuseColors.StatusDanger)
            SheetAction(Icons.Rounded.DeleteOutline, tr("Hapus akun dari HP ini", "Delete account from this phone"), onDelete, MuseColors.StatusDanger)
        }
    }
}

@Composable
private fun QuotaPanel(account: MuseAccount, nowMs: Long, modifier: Modifier = Modifier) {
    val quota = account.usageQuota
    val left = account.weeklyLeft
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MuseColors.SurfaceSoft,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (quota == null || left == null) {
                Text(tr("Token belum terbaca", "Tokens not read yet"), style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
                Text(
                    tr("Buka akun ini dan login ke muse.ai. Sisa token terbaca otomatis setelah halaman termuat.", "Open this account and sign in to muse.ai. Tokens are read once the page has loaded."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MuseColors.TextSecondary
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (quota.planName.isEmpty()) "Weekly" else tr("Weekly, paket ${quota.planName}", "Weekly, ${quota.planName} plan"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MuseColors.TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (left == 0) tr("Habis", "Empty") else tr("Sisa $left%", "$left% left"),
                        style = MaterialTheme.typography.titleMedium,
                        color = MuseColors.TextPrimary
                    )
                }
                QuotaBar(left, quotaColor(account.quotaLevel), height = 10.dp)
                if (quota.weeklyResetText.isNotEmpty()) {
                    Text(
                        tr("Reset ${quota.weeklyResetText}", "Resets ${quota.weeklyResetText}"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MuseColors.TextSecondary
                    )
                }
                val extraLeft = quota.additionalUsedPercent?.let { (100 - it).coerceIn(0, 100) }
                if (extraLeft != null || quota.additionalLeftText.isNotEmpty()) {
                    Row(modifier = Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (quota.additionalPermanent) tr("Tambahan, tidak hangus", "Extra, never expires") else tr("Tambahan", "Extra"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MuseColors.TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            quota.additionalLeftText.ifEmpty { tr("Sisa $extraLeft%", "$extraLeft% left") },
                            style = MaterialTheme.typography.titleMedium,
                            color = MuseColors.TextPrimary
                        )
                    }
                    if (extraLeft != null) QuotaBar(extraLeft, MuseColors.StatusInfo, height = 10.dp)
                }
                if (quota.syncedAtEpochMs > 0L) {
                    val stale = account.isQuotaStale(nowMs)
                    Text(
                        tr("Dibaca ${formatRelativeTime(quota.syncedAtEpochMs, nowMs)}", "Read ${formatRelativeTime(quota.syncedAtEpochMs, nowMs)}") +
                            if (stale) tr(", mungkin sudah berubah", ", may have changed") else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (stale) MuseColors.StatusWarnText else MuseColors.TextMuted,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SheetAction(icon: ImageVector, label: String, onClick: () -> Unit, tint: Color = MuseColors.TextPrimary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

/** Account switcher shown from the workspace, ordered by tokens left. */
@Composable
fun SwitcherContent(
    accounts: List<MuseAccount>,
    activeId: String,
    warmAccountIds: Set<String>,
    onSelect: (MuseAccount) -> Unit,
    onOpenGroup: () -> Unit,
    onHome: () -> Unit
) {
    val ordered = remember(accounts) { sortAccounts(accounts, AccountSort.QUOTA) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = 12.dp)
    ) {
        Text(
            tr("Pindah akun", "Switch account"),
            style = MaterialTheme.typography.headlineSmall,
            color = MuseColors.TextPrimary,
            modifier = Modifier.padding(start = 24.dp, bottom = 8.dp)
        )
        ordered.forEach { account ->
            val current = account.id == activeId
            Surface(
                onClick = { onSelect(account) },
                color = if (current) MuseColors.AccentSoft else Color.Transparent,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 64.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AccountAvatar(account, size = 40.dp, showLiveDot = account.id in warmAccountIds)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            account.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MuseColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (current) tr("Sedang dibuka", "Open now") else accountStatusLine(account),
                            style = MaterialTheme.typography.bodySmall,
                            color = MuseColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    UnreadBadge(account.unreadCount)
                    account.weeklyLeft?.takeIf { !account.sessionExpired }?.let { left ->
                        Text(
                            if (left == 0) tr("Habis", "Empty") else "$left%",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (account.quotaLevel == QuotaLevel.OK) {
                                MuseColors.TextPrimary
                            } else {
                                quotaColor(account.quotaLevel)
                            }
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MuseColors.BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
        SheetAction(Icons.Rounded.Groups, tr("Buka obrolan grup", "Open group chat"), onOpenGroup)
        SheetAction(Icons.Rounded.Home, tr("Ke daftar akun", "Back to accounts"), onHome)
    }
}

package com.museai.container.ui

import com.museai.container.tr
import android.content.Context
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.museai.container.MuseWebViewManager

@Composable
fun WebViewWorkspaceScreen(
    activeAccount: MuseAccount,
    allAccounts: List<MuseAccount>,
    warmAccountIds: Set<String>,
    loadFailed: Boolean,
    renderEpoch: Int,
    webViewFactory: (Context, MuseAccount, (Int) -> Unit) -> WebView,
    onBackToAccounts: () -> Unit,
    onOpenGroupRoom: () -> Unit,
    onSwitchAccount: (MuseAccount) -> Unit,
    onSyncUsage: (WebView) -> Unit,
    onWebAction: (String) -> Unit,
    onWebViewDetached: (String) -> Unit = {},
    takeStartUrl: (String) -> String? = { null },
    modifier: Modifier = Modifier
) {
    var loadProgress by remember(activeAccount.id) { mutableIntStateOf(0) }
    var currentWebView by remember(activeAccount.id) { mutableStateOf<WebView?>(null) }
    var showSwitcher by remember(activeAccount.id) { mutableStateOf(false) }
    var hintDismissed by remember(activeAccount.id) { mutableStateOf(false) }
    val latestOnDetached by rememberUpdatedState(onWebViewDetached)
    val suggestion = remember(allAccounts, activeAccount) { lowQuotaSuggestion(activeAccount, allAccounts) }

    BackHandler {
        val webView = currentWebView
        if (webView != null && webView.canGoBack()) webView.goBack() else onBackToAccounts()
    }

    // Moves the finished layer only; the page itself is not laid out or drawn again for it.
    val entrance = remember { Animatable(1f) }
    LaunchedEffect(Unit) { entrance.animateTo(0f, tween(200)) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { translationY = entrance.value * 32.dp.toPx() }
            .background(MuseColors.SurfaceWhite)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        WorkspaceBar(
            account = activeAccount,
            otherUnread = allAccounts.sumOf { if (it.id == activeAccount.id) 0 else it.unreadCount },
            onBack = onBackToAccounts,
            onSwitch = { showSwitcher = true },
            onReload = { currentWebView?.reload() },
            onSync = { currentWebView?.let(onSyncUsage) },
            onReturnToChat = {
                currentWebView?.let { it.loadUrl(MuseWebViewManager.resolveInitialUrl(it.context, activeAccount)) }
            },
            onOpenNetwork = { currentWebView?.loadUrl(com.museai.container.MuseLinks.NETWORK_URL) },
            onWebAction = onWebAction
        )
        if (loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                color = MuseColors.Accent,
                trackColor = MuseColors.SurfaceWhite,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
        } else {
            HorizontalDivider(color = MuseColors.BorderSubtle, thickness = 2.dp)
        }
        if (suggestion != null && !hintDismissed) {
            LowQuotaHint(
                activeAccount,
                suggestion,
                onSwitch = { onSwitchAccount(suggestion) },
                onDismiss = { hintDismissed = true }
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            key(activeAccount.id, renderEpoch) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        webViewFactory(ctx, activeAccount) { loadProgress = it }.apply {
                            val startUrl = takeStartUrl(activeAccount.id)
                            if (startUrl != null) {
                                loadUrl(startUrl)
                            } else if (url.isNullOrBlank() || url == "about:blank") {
                                loadUrl(MuseWebViewManager.resolveInitialUrl(ctx, activeAccount))
                            }
                            currentWebView = this
                        }
                    },
                    update = { webView ->
                        currentWebView = webView
                        webView.resumeTimers()
                        webView.onResume()
                    },
                    onRelease = { webView ->
                        // The warm WebView moves to an always-attached hidden host so Chromium keeps streaming.
                        (webView.parent as? ViewGroup)?.removeView(webView)
                        latestOnDetached(activeAccount.id)
                    }
                )
            }
            if (loadFailed) LoadErrorPanel(onRetry = { currentWebView?.reload() })
        }
    }

    if (showSwitcher) {
        MuseSheet(onDismiss = { showSwitcher = false }) {
            SwitcherContent(
                accounts = allAccounts,
                activeId = activeAccount.id,
                warmAccountIds = warmAccountIds,
                onSelect = {
                    showSwitcher = false
                    if (it.id != activeAccount.id) onSwitchAccount(it)
                },
                onOpenGroup = { showSwitcher = false; onOpenGroupRoom() },
                onHome = { showSwitcher = false; onBackToAccounts() }
            )
        }
    }
}

/** Another account worth switching to, only when the open one is nearly out of tokens. */
fun lowQuotaSuggestion(active: MuseAccount, all: List<MuseAccount>): MuseAccount? {
    if (active.quotaLevel != QuotaLevel.LOW && active.quotaLevel != QuotaLevel.EMPTY) return null
    return recommendAccount(all, excludeId = active.id)?.takeIf { (it.weeklyLeft ?: 0) > LOW_QUOTA_PERCENT }
}

@Composable
fun WorkspaceBar(
    account: MuseAccount,
    otherUnread: Int,
    onBack: () -> Unit,
    onSwitch: () -> Unit,
    onReload: () -> Unit,
    onSync: () -> Unit,
    onReturnToChat: () -> Unit,
    onOpenNetwork: () -> Unit,
    onWebAction: (String) -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MuseColors.SurfaceWhite)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HeaderIconButton(Icons.AutoMirrored.Rounded.ArrowBack, tr("Ke daftar akun", "Back to accounts"), onBack)
        Surface(
            onClick = onSwitch,
            shape = CircleShape,
            color = MuseColors.SurfaceSoft,
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = tr("Pindah akun, sekarang ${account.label}", "Switch account, now ${account.label}") }
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .padding(start = 8.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AccountAvatar(account, size = 32.dp)
                Text(
                    account.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MuseColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                account.weeklyLeft?.let { left ->
                    Text(
                        if (left == 0) tr("Habis", "Empty") else "$left%",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (account.quotaLevel == QuotaLevel.OK) MuseColors.TextSecondary else quotaColor(account.quotaLevel)
                    )
                }
                UnreadBadge(otherUnread)
                Icon(Icons.Rounded.ExpandMore, null, tint = MuseColors.TextMuted, modifier = Modifier.size(20.dp))
            }
        }
        Box {
            HeaderIconButton(Icons.Rounded.MoreVert, tr("Menu lainnya", "More options"), { menuOpen = true })
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = MuseColors.SurfaceWhite
            ) {
                val entry: @Composable (String, () -> Unit) -> Unit = { label, action ->
                    DropdownMenuItem(
                        text = { Text(label, color = MuseColors.TextPrimary) },
                        onClick = {
                            menuOpen = false
                            action()
                        }
                    )
                }
                entry(tr("Daftar chat Muse", "Muse chat list")) { onWebAction("hatch-chat-switcher-trigger") }
                entry(tr("Cari di Muse", "Search in Muse")) { onWebAction("hatch-nav-search") }
                entry("Muse Network", onOpenNetwork)
                entry(tr("Pengaturan Muse", "Muse settings")) { onWebAction("hatch-dock-more") }
                HorizontalDivider(color = MuseColors.BorderSubtle)
                entry(tr("Kembali ke chat terakhir", "Back to the last chat"), onReturnToChat)
                entry(tr("Baca ulang sisa token", "Refresh tokens left"), onSync)
                entry(tr("Muat ulang halaman", "Reload page"), onReload)
            }
        }
    }
}

@Composable
fun LowQuotaHint(active: MuseAccount, other: MuseAccount, onSwitch: () -> Unit, onDismiss: () -> Unit) {
    val left = active.weeklyLeft ?: 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MuseColors.StatusWarnBg)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            (if (left == 0) tr("Token habis.", "Out of tokens.") else tr("Token tinggal $left%.", "Only $left% of tokens left.")) + tr(" ${other.label} masih ${other.weeklyLeft}%.", " ${other.label} still has ${other.weeklyLeft}%."),
            style = MaterialTheme.typography.bodyMedium,
            color = MuseColors.StatusWarnText,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp)
        )
        TextButton(onClick = onSwitch) { Text(tr("Pindah", "Switch"), color = MuseColors.StatusWarnText) }
        TextButton(onClick = onDismiss) { Text(tr("Tutup", "Close"), color = MuseColors.StatusWarnText) }
    }
}

@Composable
fun LoadErrorPanel(onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MuseColors.CanvasBg)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        Icon(Icons.Rounded.CloudOff, null, tint = MuseColors.TextMuted, modifier = Modifier.size(48.dp))
        Text(tr("muse.ai tidak bisa dimuat", "muse.ai could not load"), style = MaterialTheme.typography.headlineSmall, color = MuseColors.TextPrimary)
        Text(
            tr("Periksa koneksi internet, lalu coba lagi. Login kamu tetap tersimpan.", "Check your internet connection, then try again. You are still signed in."),
            style = MaterialTheme.typography.bodyMedium,
            color = MuseColors.TextSecondary,
            textAlign = TextAlign.Center
        )
        PillButton(onClick = onRetry) { Text(tr("Coba lagi", "Try again"), style = MaterialTheme.typography.labelLarge) }
    }
}

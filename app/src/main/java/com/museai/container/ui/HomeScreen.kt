package com.museai.container.ui

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class HomeState(
    val accounts: List<MuseAccount>,
    val tab: HomeTab = HomeTab.ACCOUNTS,
    val sort: AccountSort = AccountSort.QUOTA,
    val warmAccountIds: Set<String> = emptySet(),
    val maxWarm: Int = 6,
    val telemetry: HomeTelemetry = HomeTelemetry(),
    val activity: List<DailyActivityPoint> = emptyList(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val backgroundMonitor: Boolean = true,
    val notifications: NotificationState = NotificationState(),
    val installedVersion: String = "",
    val groupIsLocal: Boolean = true,
    val update: UpdateUiState = UpdateUiState()
)

/** Everything the home screens can ask the activity to do. */
class HomeActions(
    val selectTab: (HomeTab) -> Unit = {},
    val changeSort: (AccountSort) -> Unit = {},
    val openAccount: (MuseAccount) -> Unit = {},
    val addAccount: () -> Unit = {},
    val editAccount: (MuseAccount, label: String, accentId: String, iconId: String, clearPhoto: Boolean) -> Unit =
        { _, _, _, _, _ -> },
    val pickPhoto: (MuseAccount) -> Unit = {},
    val syncQuota: (MuseAccount) -> Unit = {},
    val resetSession: (MuseAccount) -> Unit = {},
    val deleteAccount: (MuseAccount) -> Unit = {},
    val closeTab: (MuseAccount) -> Unit = {},
    val closeAllTabs: () -> Unit = {},
    val refresh: () -> Unit = {},
    val changeTheme: (ThemeMode) -> Unit = {},
    val changeBackgroundMonitor: (Boolean) -> Unit = {},
    val allowNotifications: () -> Unit = {},
    val allowBackground: () -> Unit = {},
    val testNotification: () -> Unit = {},
    val openNetwork: (MuseAccount) -> Unit = {},
    val pasteInvite: () -> Unit = {},
    val checkUpdate: () -> Unit = {},
    val installUpdate: () -> Unit = {}
)

private enum class AccountDialog { DETAIL, EDIT, RESET, DELETE }

@Composable
fun HomeScreen(
    state: HomeState,
    actions: HomeActions,
    groupRoomContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    var dialog by rememberSaveable { mutableStateOf<AccountDialog?>(null) }
    var targetId by rememberSaveable { mutableStateOf<String?>(null) }
    val close = { dialog = null }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MuseColors.CanvasBg)
    ) {
        Box(modifier = Modifier.weight(1f)) {
            Crossfade(targetState = state.tab, animationSpec = tween(140), label = "tab") { tab ->
                when (tab) {
                    HomeTab.ACCOUNTS -> AccountsPage(
                        accounts = state.accounts,
                        sort = state.sort,
                        warmAccountIds = state.warmAccountIds,
                        updateVersion = state.update.latestVersion,
                        onSortChange = actions.changeSort,
                        onOpenAccount = actions.openAccount,
                        onShowDetail = {
                            targetId = it.id
                            dialog = AccountDialog.DETAIL
                        },
                        onAddAccount = actions.addAccount,
                        onOpenUpdate = { actions.selectTab(HomeTab.SETTINGS) }
                    )
                    HomeTab.GROUP_ROOM -> groupRoomContent()
                    HomeTab.NETWORK -> NetworkPage(
                        accounts = state.accounts,
                        onOpenNetwork = actions.openNetwork,
                        onPasteInvite = actions.pasteInvite,
                        onAddAccount = actions.addAccount
                    )
                    HomeTab.MONITOR -> SessionsPage(
                        accounts = state.accounts,
                        telemetry = state.telemetry,
                        activity = state.activity,
                        warmAccountIds = state.warmAccountIds,
                        maxWarm = state.maxWarm,
                        onRefresh = actions.refresh,
                        onOpenAccount = actions.openAccount,
                        onCloseWarmTab = actions.closeTab,
                        onCloseAllWarmTabs = actions.closeAllTabs
                    )
                    HomeTab.SETTINGS -> SettingsPage(
                        themeMode = state.themeMode,
                        backgroundMonitor = state.backgroundMonitor,
                        notifications = state.notifications,
                        installedVersion = state.installedVersion,
                        groupIsLocal = state.groupIsLocal,
                        update = state.update,
                        onThemeChange = actions.changeTheme,
                        onBackgroundMonitorChange = actions.changeBackgroundMonitor,
                        onAllowNotifications = actions.allowNotifications,
                        onAllowBackground = actions.allowBackground,
                        onTestNotification = actions.testNotification,
                        onCheckUpdate = actions.checkUpdate,
                        onInstallUpdate = actions.installUpdate
                    )
                }
            }
        }
        MuseNavigationBar(state, actions.selectTab)
    }

    val target = state.accounts.firstOrNull { it.id == targetId } ?: return
    when (dialog) {
        AccountDialog.DETAIL -> MuseSheet(close) {
            AccountDetailContent(
                account = target,
                isWarm = target.id in state.warmAccountIds,
                onOpen = { close(); actions.openAccount(target) },
                onEdit = { dialog = AccountDialog.EDIT },
                onPickPhoto = { close(); actions.pickPhoto(target) },
                onSync = { close(); actions.syncQuota(target) },
                onNetwork = { close(); actions.openNetwork(target) },
                onCloseTab = { close(); actions.closeTab(target) },
                onReset = { dialog = AccountDialog.RESET },
                onDelete = { dialog = AccountDialog.DELETE }
            )
        }
        AccountDialog.EDIT -> MuseSheet(close) {
            AccountEditorContent("Ubah akun", "Simpan", target) { label, accent, icon, clearPhoto ->
                close()
                actions.editAccount(target, label, accent, icon, clearPhoto)
            }
        }
        AccountDialog.RESET -> ConfirmDialog(
            title = "Keluar dari ${target.label}?",
            message = "Login dan data muse.ai akun ini di HP dibersihkan. Kamu perlu login lagi untuk memakainya.",
            confirmLabel = "Keluar",
            onDismiss = close,
            onConfirm = { close(); actions.resetSession(target) }
        )
        AccountDialog.DELETE -> ConfirmDialog(
            title = "Hapus ${target.label}?",
            message = "Akun dan loginnya dihapus dari HP ini dan tidak bisa dikembalikan. Akun muse.ai kamu sendiri tidak terpengaruh.",
            confirmLabel = "Hapus",
            onDismiss = close,
            onConfirm = { close(); actions.deleteAccount(target) }
        )
        null -> Unit
    }
}

@Composable
private fun MuseNavigationBar(state: HomeState, onSelect: (HomeTab) -> Unit) {
    NavigationBar(containerColor = MuseColors.SurfaceWhite, tonalElevation = 0.dp) {
        HomeTab.entries.forEach { tab ->
            val badge = when (tab) {
                HomeTab.ACCOUNTS -> state.accounts.sumOf { it.unreadCount }
                HomeTab.NETWORK -> state.accounts.sumOf { it.pendingApprovalsCount }
                HomeTab.SETTINGS -> if (state.update.latestVersion != null) 1 else 0
                else -> 0
            }
            NavigationBarItem(
                selected = tab == state.tab,
                onClick = { onSelect(tab) },
                icon = {
                    BadgedBox(badge = {
                        if (badge > 0) {
                            Badge(containerColor = MuseColors.StatusDanger, contentColor = MuseColors.InkOnDanger) {
                                Text(if (badge > 99) "99+" else "$badge")
                            }
                        }
                    }) {
                        Icon(
                            when (tab) {
                                HomeTab.ACCOUNTS -> Icons.Rounded.People
                                HomeTab.GROUP_ROOM -> Icons.Rounded.Forum
                                HomeTab.NETWORK -> Icons.Rounded.Hub
                                HomeTab.MONITOR -> Icons.Rounded.Layers
                                HomeTab.SETTINGS -> Icons.Rounded.Settings
                            },
                            contentDescription = null
                        )
                    }
                },
                label = {
                    // Five labels share one row, so growth stops at 1.3x to keep each on one line.
                    val scale = LocalDensity.current.fontScale
                    Text(
                        tab.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp * (minOf(scale, 1.3f) / scale)),
                        maxLines = 1,
                        softWrap = false
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MuseColors.AccentText,
                    selectedTextColor = MuseColors.TextPrimary,
                    indicatorColor = MuseColors.AccentSoft,
                    unselectedIconColor = MuseColors.TextMuted,
                    unselectedTextColor = MuseColors.TextMuted
                )
            )
        }
    }
}

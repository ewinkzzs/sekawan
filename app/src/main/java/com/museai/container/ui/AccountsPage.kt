package com.museai.container.ui

import com.museai.container.tr
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalDensity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.museai.container.R
import com.museai.container.TokenReset

private const val SEARCH_THRESHOLD = 6

@Composable
fun AccountsPage(
    accounts: List<MuseAccount>,
    sort: AccountSort,
    warmAccountIds: Set<String>,
    updateVersion: String?,
    onSortChange: (AccountSort) -> Unit,
    onOpenAccount: (MuseAccount) -> Unit,
    onShowDetail: (MuseAccount) -> Unit,
    onAddAccount: () -> Unit,
    onOpenUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val closeSearch = {
        searching = false
        query = ""
    }
    BackHandler(enabled = searching) { closeSearch() }

    val visible = remember(accounts, sort, query) { sortAccounts(filterAccounts(accounts, query), sort) }
    val recommended = remember(accounts) { recommendAccount(accounts) }
    val readyCount = remember(accounts) {
        accounts.count { !it.sessionExpired && (it.weeklyLeft ?: 0) > 0 }
    }
    val fullSpan: (androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan) =
        { GridItemSpan(maxLineSpan) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 330.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header", span = fullSpan) {
                if (searching) {
                    SearchField(query = query, onQueryChange = { query = it }, onClose = closeSearch)
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(start = 8.dp, top = 12.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tr("Akun", "Accounts"),
                                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp, lineHeight = 34.sp),
                                color = MuseColors.TextPrimary
                            )
                            if (accounts.isNotEmpty()) {
                                Text(
                                    tr("$readyCount dari ${accounts.size} akun masih punya token", "$readyCount of ${accounts.size} accounts have tokens left"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MuseColors.TextSecondary
                                )
                            }
                        }
                        if (updateVersion != null) {
                            HeaderIconButton(
                                Icons.Rounded.SystemUpdate,
                                tr("Versi $updateVersion tersedia", "Version $updateVersion available"),
                                onOpenUpdate,
                                MuseColors.InkOnAccent,
                                MuseColors.Accent
                            )
                        }
                        if (accounts.size >= SEARCH_THRESHOLD) {
                            HeaderIconButton(Icons.Rounded.Search, tr("Cari akun", "Search accounts"), { searching = true }, container = MuseColors.SurfaceWhite)
                        }
                    }
                }
            }

            if (accounts.isEmpty()) {
                item(key = "empty", span = fullSpan) { EmptyAccounts(onAddAccount) }
            } else {
                if (recommended != null && !searching && accounts.size > 1) {
                    item(key = "recommended", span = fullSpan) {
                        RecommendedCard(recommended, onOpen = { onOpenAccount(recommended) })
                    }
                }
                item(key = "list_header", span = fullSpan) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (query.isBlank()) tr("Semua akun", "All accounts") else tr("${visible.size} hasil", "${visible.size} results"),
                            style = MaterialTheme.typography.titleMedium,
                            color = MuseColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        SortMenu(sort, onSortChange)
                    }
                }
                items(visible, key = { it.id }, contentType = { "account" }) { account ->
                    AccountRow(
                        account = account,
                        isWarm = account.id in warmAccountIds,
                        onOpen = { onOpenAccount(account) },
                        onMore = { onShowDetail(account) },
                        modifier = Modifier.animateItem()
                    )
                }
                if (visible.isEmpty()) {
                    item(key = "no_result", span = fullSpan) {
                        Text(
                            tr("Tidak ada akun bernama \"$query\".", "No account named \"$query\"."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MuseColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp)
                        )
                    }
                }
            }
        }

        if (accounts.isNotEmpty()) {
            Surface(
                onClick = onAddAccount,
                shape = RoundedCornerShape(22.dp),
                color = MuseColors.Accent,
                contentColor = MuseColors.InkOnAccent,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .guideMark("add")
            ) {
                Box(modifier = Modifier.size(60.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, tr("Tambah akun", "Add account"), modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}

@Composable
private fun RecommendedCard(account: MuseAccount, onOpen: () -> Unit) {
    val left = account.weeklyLeft ?: 0
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(28.dp),
        color = MuseColors.Hero,
        contentColor = MuseColors.OnHero,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(tr("Token terbanyak", "Most tokens left"), style = MaterialTheme.typography.bodyMedium, color = MuseColors.OnHeroSoft)
                    Text(
                        account.label,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    "$left%",
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 44.sp, lineHeight = 48.sp)
                )
            }
            QuotaBar(left, MuseColors.HeroBar, height = 8.dp, track = Color.White.copy(alpha = 0.18f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    accountStatusLine(account),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MuseColors.OnHeroSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(shape = CircleShape, color = Color.White, contentColor = Color(0xFF1B1D21)) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(tr("Buka", "Open"), style = MaterialTheme.typography.labelLarge)
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AccountRow(
    account: MuseAccount,
    isWarm: Boolean,
    onOpen: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val left = account.weeklyLeft.takeUnless { TokenReset.hasPassed(account, System.currentTimeMillis()) }
    val level = account.quotaLevel
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MuseColors.SurfaceWhite,
        modifier = modifier.fillMaxWidth().guideMark("open:${account.id}")
    ) {
        Row(
            modifier = Modifier
                .combinedClickable(
                    onClickLabel = tr("Buka ${account.label}", "Open ${account.label}"),
                    onLongClickLabel = tr("Kelola ${account.label}", "Manage ${account.label}"),
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onMore()
                    },
                    onClick = onOpen
                )
                .heightIn(min = 84.dp)
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AccountAvatar(account = account, size = 44.dp, showLiveDot = isWarm)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        account.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MuseColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    UnreadBadge(account.unreadCount)
                }
                Text(
                    accountStatusLine(account),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = if (account.sessionExpired) MuseColors.StatusDanger else MuseColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (left != null && !account.sessionExpired) {
                    QuotaBar(left, quotaColor(level), modifier = Modifier.padding(top = 2.dp))
                }
            }
            if (left != null && !account.sessionExpired) {
                Text(
                    if (left == 0) tr("Habis", "Empty") else "$left%",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = if (level == QuotaLevel.OK) MuseColors.TextPrimary else quotaColor(level),
                    textAlign = TextAlign.End,
                    // Same width on every row, so the bars can be compared by length.
                    modifier = Modifier.padding(start = 12.dp).widthIn(min = with(LocalDensity.current) { 52.sp.toDp() })
                )
            }
            Box(Modifier.guideMark("manage:${account.id}")) {
                HeaderIconButton(
                    Icons.Rounded.MoreVert,
                    tr("Kelola ${account.label}", "Manage ${account.label}"),
                    onMore,
                    MuseColors.TextMuted
                )
            }
        }
    }
}

@Composable
private fun SortMenu(sort: AccountSort, onSortChange: (AccountSort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(onClick = { expanded = true }, shape = CircleShape, color = Color.Transparent) {
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = tr("Urutkan", "Sort"),
                    tint = MuseColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(sort.label, style = MaterialTheme.typography.labelLarge, color = MuseColors.TextSecondary)
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MuseColors.SurfaceWhite
        ) {
            AccountSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label, color = MuseColors.TextPrimary) },
                    trailingIcon = {
                        if (option == sort) Icon(Icons.Rounded.Check, tr("Dipilih", "Selected"), tint = MuseColors.Accent)
                    },
                    onClick = {
                        expanded = false
                        onSortChange(option)
                    }
                )
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = { Text(tr("Cari nama akun", "Search by name"), color = MuseColors.TextMuted) },
        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = MuseColors.TextMuted) },
        trailingIcon = { HeaderIconButton(Icons.Rounded.Close, tr("Tutup pencarian", "Close search"), onClose) },
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 12.dp, bottom = 6.dp)
            .clip(RoundedCornerShape(24.dp))
            .focusRequester(focus)
    )
}

@Composable
private fun EmptyAccounts(onAdd: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(
            painterResource(R.drawable.ic_muse_mascots),
            contentDescription = null,
            modifier = Modifier.size(width = 220.dp, height = 112.dp)
        )
        Text(tr("Belum ada akun", "No accounts yet"), style = MaterialTheme.typography.headlineSmall, color = MuseColors.TextPrimary)
        Text(
            tr("Tiap akun punya login sendiri yang tidak saling tercampur.", "Each account keeps its own sign-in, fully separate."),
            style = MaterialTheme.typography.bodyMedium,
            color = MuseColors.TextSecondary,
            textAlign = TextAlign.Center
        )
        PillButton(onClick = onAdd, modifier = Modifier.padding(top = 8.dp)) {
            Icon(Icons.Rounded.Add, null)
            Text(tr("Tambah akun pertama", "Add your first account"), style = MaterialTheme.typography.labelLarge)
        }
    }
}

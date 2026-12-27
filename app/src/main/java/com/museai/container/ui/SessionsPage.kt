package com.museai.container.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PageTitle(title: String, action: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = 64.dp)
            .padding(start = 4.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp, lineHeight = 34.sp),
            color = MuseColors.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        action()
    }
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MuseColors.SurfaceWhite,
        border = BorderStroke(1.dp, MuseColors.BorderSubtle),
        modifier = modifier.fillMaxWidth()
    ) { content() }
}

@Composable
fun SessionsPage(
    accounts: List<MuseAccount>,
    telemetry: HomeTelemetry,
    activity: List<DailyActivityPoint>,
    warmAccountIds: Set<String>,
    maxWarm: Int,
    onRefresh: () -> Unit,
    onOpenAccount: (MuseAccount) -> Unit,
    onCloseWarmTab: (MuseAccount) -> Unit,
    onCloseAllWarmTabs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val warm = remember(accounts, warmAccountIds) { accounts.filter { it.id in warmAccountIds } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "title") {
            PageTitle("Sesi") { HeaderIconButton(Icons.Rounded.Refresh, "Periksa ulang", onRefresh) }
        }
        item(key = "connection") {
            val (label, color) = when {
                telemetry.isProbing -> "Memeriksa muse.ai" to MuseColors.TextMuted
                telemetry.museOnline == true -> "muse.ai terhubung" to MuseColors.StatusLive
                telemetry.museOnline == false -> "muse.ai tidak terjangkau" to MuseColors.StatusDanger
                else -> "Koneksi belum diperiksa" to MuseColors.TextMuted
            }
            SectionCard {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                    Text(
                        label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MuseColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (telemetry.museOnline == true && telemetry.museLatencyMs != null) {
                        Text(
                            "${telemetry.museLatencyMs} ms",
                            style = MaterialTheme.typography.titleMedium,
                            color = MuseColors.TextSecondary
                        )
                    }
                }
            }
        }
        item(key = "warm") {
            SectionCard {
                Column(modifier = Modifier.padding(vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Terbuka di memori", style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
                            Text(
                                "${warm.size} dari maksimal $maxWarm untuk HP ini",
                                style = MaterialTheme.typography.bodySmall,
                                color = MuseColors.TextSecondary
                            )
                        }
                        if (warm.isNotEmpty()) {
                            TextButton(onClick = onCloseAllWarmTabs) {
                                Text("Tutup semua", color = MuseColors.StatusDanger)
                            }
                        }
                    }
                    if (warm.isEmpty()) {
                        Text(
                            "Akun yang dibuka tetap siap di sini, jadi pindah akun tidak perlu memuat ulang.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MuseColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    warm.forEach { account ->
                        Surface(onClick = { onOpenAccount(account) }, color = Color.Transparent) {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 60.dp)
                                    .padding(start = 16.dp, end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AccountAvatar(account, size = 36.dp, showLiveDot = true)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        account.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MuseColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "Dipakai ${formatCompactDuration(account.totalSessionSeconds)} total",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MuseColors.TextSecondary
                                    )
                                }
                                UnreadBadge(account.unreadCount)
                                TextButton(onClick = { onCloseWarmTab(account) }) {
                                    Text("Tutup", color = MuseColors.TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
        item(key = "device") {
            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row {
                        Text(
                            "RAM HP terpakai",
                            style = MaterialTheme.typography.titleMedium,
                            color = MuseColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${telemetry.deviceRamPercent}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = MuseColors.TextPrimary
                        )
                    }
                    QuotaBar(
                        telemetry.deviceRamPercent,
                        if (telemetry.deviceRamPercent >= 85) MuseColors.StatusWarn else MuseColors.StatusInfo,
                        height = 8.dp
                    )
                    Text(
                        "Data semua akun memakai ${formatBytes(telemetry.profileStorageBytes)} penyimpanan",
                        style = MaterialTheme.typography.bodySmall,
                        color = MuseColors.TextSecondary
                    )
                }
            }
        }
        if (activity.any { it.count > 0 }) {
            item(key = "activity") { ActivityCard(activity) }
        }
    }
}

@Composable
private fun ActivityCard(activity: List<DailyActivityPoint>) {
    val max = activity.maxOf { it.count }.coerceAtLeast(1)
    SectionCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Akun dibuka, 7 hari terakhir", style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                activity.forEach { point ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics(mergeDescendants = true) {
                                contentDescription = "${point.dayLabel}, ${point.count} kali"
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("${point.count}", style = MaterialTheme.typography.labelMedium, color = MuseColors.TextSecondary)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.7f)
                                    .fillMaxHeight((point.count / max.toFloat()).coerceAtLeast(0.04f))
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                    .background(if (point.count > 0) MuseColors.Accent else MuseColors.SurfaceMuted)
                            )
                        }
                        Text(point.dayLabel, style = MaterialTheme.typography.labelMedium, color = MuseColors.TextSecondary)
                    }
                }
            }
        }
    }
}

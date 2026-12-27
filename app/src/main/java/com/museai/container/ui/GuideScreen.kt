package com.museai.container.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.SupervisorAccount
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.museai.container.tr
import kotlinx.coroutines.launch

private val LocalGuideMark = compositionLocalOf<String?> { null }

/** Outlines this element when a guide step points at it. Does nothing in the real app. */
@Composable
internal fun Modifier.guideMark(id: String): Modifier {
    if (LocalGuideMark.current != id) return this
    val color = MuseColors.StatusDanger
    return drawWithContent {
        drawContent()
        val inset = 2.dp.toPx()
        drawRoundRect(
            color,
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2, size.height - inset * 2),
            cornerRadius = CornerRadius(20.dp.toPx()),
            style = Stroke(4.dp.toPx())
        )
    }
}

/**
 * Help the user asks for, one short task at a time. [topic] null shows the list.
 * The example screens are the app's own pages with made-up accounts, so they can never fall behind the app.
 */
@Composable
internal fun GuideScreen(
    topic: GuideTopic?,
    onTopic: (GuideTopic) -> Unit,
    onBack: () -> Unit,
    onOpenTab: (HomeTab) -> Unit
) {
    BackHandler(onBack = onBack)
    Surface(color = MuseColors.CanvasBg, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(start = 4.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeaderIconButton(Icons.AutoMirrored.Rounded.ArrowBack, tr("Kembali", "Back"), onBack)
                Text(
                    topic?.title ?: tr("Panduan", "Guide"),
                    style = MaterialTheme.typography.titleLarge,
                    color = MuseColors.TextPrimary,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .semantics { heading() }
                )
            }
            if (topic == null) TopicList(onTopic) else TopicSteps(topic, onOpenTab)
        }
    }
}

private val GuideTopic.icon: ImageVector
    get() = when (this) {
        GuideTopic.START -> Icons.Rounded.People
        GuideTopic.NETWORK -> Icons.Rounded.Hub
        GuideTopic.SPV -> Icons.Rounded.SupervisorAccount
        GuideTopic.GROUP -> Icons.Rounded.Forum
    }

@Composable
private fun TopicList(onTopic: (GuideTopic) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                GuideTopic.entries.forEach { topic ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onTopic(topic) }
                            .heightIn(min = 68.dp)
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(topic.icon, null, tint = MuseColors.TextPrimary, modifier = Modifier.size(24.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(topic.title, style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
                            val count = topic.steps.size
                            Text(
                                tr("$count langkah", "$count steps"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MuseColors.TextSecondary
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MuseColors.TextMuted)
                    }
                }
            }
        }
        Text(
            tr(
                "Langkah Network mengikuti panduan resmi Meta, Desember 2026. Semua akun di contoh layar adalah data contoh.",
                "The Network steps follow Meta's official guide from December 2026. Every account in the example screens is made up."
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MuseColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TopicSteps(topic: GuideTopic, onOpenTab: (HomeTab) -> Unit) {
    val steps = remember(topic) { topic.steps }
    val pager = rememberPagerState { steps.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == steps.lastIndex

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clearAndSetSemantics {
                    contentDescription = tr("Langkah ${pager.currentPage + 1} dari ${steps.size}", "Step ${pager.currentPage + 1} of ${steps.size}")
                },
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            steps.indices.forEach { index ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (index <= pager.currentPage) MuseColors.Accent else MuseColors.SurfaceMuted)
                )
            }
        }
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f)
        ) { page -> StepPage(page + 1, steps[page]) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (pager.currentPage > 0) {
                TextButton(
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(tr("Sebelumnya", "Previous"), style = MaterialTheme.typography.labelLarge, color = MuseColors.TextSecondary) }
            }
            PillButton(
                onClick = {
                    if (last) onOpenTab(topic.tab) else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (last) topic.actionLabel else tr("Lanjut", "Next"), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun StepPage(number: Int, step: GuideStep) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        val maxWidth = maxWidth
        val previewHeight = (maxHeight * 0.64f).coerceIn(220.dp, 460.dp)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when {
                step.prompt != null -> PromptCard(step.prompt)
                step.scene == GuideScene.BOTH_CONFIRM -> ConnectionPicture()
                else -> ScenePreview(step.scene, Modifier.width(minOf(maxWidth, previewHeight * 0.68f)).height(previewHeight))
            }
            Text(
                "$number. ${step.title}",
                style = MaterialTheme.typography.titleLarge,
                color = MuseColors.TextPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .semantics { heading() }
            )
            Text(
                step.body,
                style = MaterialTheme.typography.bodyLarge,
                color = MuseColors.TextSecondary,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** A real page of the app, drawn smaller. It cannot be touched, focused, or read aloud. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScenePreview(scene: GuideScene, modifier: Modifier) {
    val shape = RoundedCornerShape(28.dp)
    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .background(MuseColors.CanvasBg)
            .border(1.dp, MuseColors.TextMuted.copy(alpha = 0.4f), shape)
            .clearAndSetSemantics { contentDescription = tr("Contoh layar", "Example screen") }
    ) {
        val density = LocalDensity.current
        val scale = maxWidth / 400.dp
        CompositionLocalProvider(
            LocalDensity provides Density(density.density * scale, fontScale = 1f),
            LocalGuideMark provides scene.mark
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .consumeWindowInsets(WindowInsets.safeDrawing)
                    .focusProperties { canFocus = false }
            ) { Scene(scene) }
        }
        // Lies above the page, so taps never reach it while swipes still turn the step.
        Box(Modifier.matchParentSize().pointerInput(Unit) {})
    }
}

@Composable
private fun Scene(scene: GuideScene) {
    val team = GuideSamples.team
    val withSpv = GuideSamples.teamWithSpv
    when (scene) {
        GuideScene.ADD_ACCOUNT, GuideScene.OPEN_ACCOUNT, GuideScene.MANAGE_ACCOUNT -> SampleHome(team, HomeTab.ACCOUNTS)
        GuideScene.NETWORK_ACCOUNT, GuideScene.NETWORK_WATCH -> SampleHome(team, HomeTab.NETWORK)
        GuideScene.SPV_START -> SampleHome(withSpv, HomeTab.NETWORK, SpvUiState())
        GuideScene.SPV_PEOPLE -> SpvContent(SpvPage.PEOPLE, withSpv, GuideSamples.spvPeople, SpvActions())
        GuideScene.SPV_CONNECT -> SpvContent(SpvPage.CONNECT, withSpv, GuideSamples.spvHalf, SpvActions())
        GuideScene.SPV_RULES -> SpvContent(SpvPage.RULES, withSpv, GuideSamples.spvHalf, SpvActions())
        GuideScene.GROUP_SPV -> SampleHome(withSpv, HomeTab.GROUP_ROOM) { GroupSample(withSpv, GuideSamples.report(), supervisorId = "spv") }
        GuideScene.ACCEPT_INVITE -> Column(
            Modifier
                .fillMaxSize()
                .background(MuseColors.SurfaceWhite)
                .padding(top = 28.dp)
        ) { LinkAccountContent(isInvite = true, accounts = team, onSelect = {}) }
        GuideScene.GROUP -> SampleHome(team, HomeTab.GROUP_ROOM) { GroupSample(team, GuideSamples.messages(relay = false)) }
        GuideScene.GROUP_RELAY -> SampleHome(withSpv, HomeTab.GROUP_ROOM) { GroupSample(withSpv, GuideSamples.messages(relay = true)) }
        GuideScene.CHAT, GuideScene.BOTH_CONFIRM -> Unit
    }
}

@Composable
private fun SampleHome(
    accounts: List<MuseAccount>,
    tab: HomeTab,
    // Left out where a step points at an account below it, which would no longer fit in the picture.
    spv: SpvUiState = SpvUiState(showCard = false),
    group: @Composable () -> Unit = {}
) =
    HomeScreen(remember(accounts, tab) { HomeState(accounts, tab, spv = spv) }, remember { HomeActions() }, group)

@Composable
private fun ConnectionPicture() {
    val (left, right) = GuideSamples.pair
    SectionCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 28.dp)
                .clearAndSetSemantics { contentDescription = tr("Dua akun, keduanya sudah setuju", "Two accounts, both confirmed") },
            verticalAlignment = Alignment.CenterVertically
        ) {
            ConfirmedAccount(left, Modifier.weight(1f))
            Box(Modifier.padding(bottom = 56.dp).width(40.dp).height(3.dp).clip(CircleShape).background(MuseColors.StatusLive))
            ConfirmedAccount(right, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ConfirmedAccount(account: MuseAccount, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AccountAvatar(account, size = 56.dp)
        Text(account.label, style = MaterialTheme.typography.titleSmall, color = MuseColors.TextPrimary, textAlign = TextAlign.Center)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Rounded.Check, null, tint = MuseColors.StatusLive, modifier = Modifier.size(18.dp))
            Text(tr("Setuju", "Confirmed"), style = MaterialTheme.typography.bodySmall, color = MuseColors.TextSecondary)
        }
    }
}

@Composable
private fun PromptCard(prompt: String) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(prompt) { mutableStateOf(false) }
    SectionCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr("Tulis di chat Muse", "Write in the Muse chat"), style = MaterialTheme.typography.bodyMedium, color = MuseColors.TextSecondary)
            Surface(shape = RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp), color = MuseColors.UserBubble) {
                Text(
                    prompt,
                    style = MaterialTheme.typography.bodyLarge,
                    color = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                )
            }
            PillButton(
                onClick = {
                    clipboard.setText(AnnotatedString(prompt))
                    copied = true
                },
                container = MuseColors.SurfaceSoft,
                contentColor = MuseColors.TextPrimary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy, null, modifier = Modifier.size(20.dp))
                Text(if (copied) tr("Tersalin", "Copied") else tr("Salin", "Copy"), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

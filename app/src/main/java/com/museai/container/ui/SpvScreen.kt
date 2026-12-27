package com.museai.container.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SupervisorAccount
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.museai.container.SpvMember
import com.museai.container.SpvRules
import com.museai.container.SpvStep
import com.museai.container.SpvTeam
import com.museai.container.tr

enum class SpvPage { PEOPLE, CONNECT, RULES }

data class SpvUiState(
    val team: SpvTeam? = null,
    /** The setup page on screen, or null when setup is closed. */
    val page: SpvPage? = null,
    val signedInIds: Set<String> = emptySet(),
    val busyId: String? = null,
    val busyText: String? = null,
    val errors: Map<String, String> = emptyMap(),
    val showCard: Boolean = true
)

class SpvActions(
    val openPage: (SpvPage?) -> Unit = {},
    val setPeople: (supervisorId: String, memberIds: List<String>) -> Unit = { _, _ -> },
    val setRules: (SpvRules) -> Unit = {},
    val sendRules: () -> Unit = {},
    val createInvite: (String) -> Unit = {},
    val pasteInvite: (String) -> Unit = {},
    val openInvite: (String) -> Unit = {},
    val accepted: (String) -> Unit = {},
    val openSupervisorNetwork: () -> Unit = {},
    val confirmed: (String) -> Unit = {},
    val test: (String) -> Unit = {},
    val markConnected: (String) -> Unit = {},
    val restart: (String) -> Unit = {},
    val cancel: () -> Unit = {},
    val disband: () -> Unit = {},
    val giveTask: () -> Unit = {}
)

@Composable
internal fun SpvScreen(accounts: List<MuseAccount>, state: SpvUiState, actions: SpvActions) {
    val page = state.page ?: return
    BackHandler { actions.openPage(page.previous) }
    SpvContent(page, accounts, state, actions)
}

private val SpvPage.previous: SpvPage? get() = SpvPage.entries.getOrNull(ordinal - 1)

/** Setup without the back handling, so the guide can show the same pages. */
@Composable
internal fun SpvContent(page: SpvPage, accounts: List<MuseAccount>, state: SpvUiState, actions: SpvActions) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MuseColors.CanvasBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(start = 4.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeaderIconButton(Icons.AutoMirrored.Rounded.ArrowBack, tr("Kembali", "Back"), { actions.openPage(page.previous) })
            Text(
                when (page) {
                    SpvPage.PEOPLE -> tr("Pilih tim", "Choose the team")
                    SpvPage.CONNECT -> tr("Hubungkan", "Connect")
                    SpvPage.RULES -> tr("Atur izin", "Set permissions")
                },
                style = MaterialTheme.typography.titleLarge,
                color = MuseColors.TextPrimary,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp)
                    .semantics { heading() }
            )
            Text(
                tr("${page.ordinal + 1} dari 3", "${page.ordinal + 1} of 3"),
                style = MaterialTheme.typography.bodyMedium,
                color = MuseColors.TextSecondary
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clearAndSetSemantics { },
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SpvPage.entries.forEach {
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (it <= page) MuseColors.Accent else MuseColors.SurfaceMuted)
                )
            }
        }
        val team = state.team
        when {
            page == SpvPage.PEOPLE || team == null -> PeoplePage(accounts, state, actions)
            page == SpvPage.CONNECT -> ConnectPage(accounts, team, state, actions)
            else -> RulesPage(accounts, team, state, actions)
        }
    }
}

@Composable
private fun ColumnScope.PageBody(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
private fun Footer(text: String, enabled: Boolean = true, quiet: Boolean = false, onClick: () -> Unit) {
    PillButton(
        onClick = onClick,
        enabled = enabled,
        container = if (quiet) MuseColors.SurfaceMuted else MuseColors.Accent,
        contentColor = if (quiet) MuseColors.TextPrimary else MuseColors.InkOnAccent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
private fun CardTitle(title: String, note: String) {
    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
        Text(note, style = MaterialTheme.typography.bodyMedium, color = MuseColors.TextSecondary)
    }
}

@Composable
private fun PersonRow(account: MuseAccount, note: String, modifier: Modifier = Modifier, noteColor: androidx.compose.ui.graphics.Color = MuseColors.TextSecondary, end: @Composable () -> Unit) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AccountAvatar(account, size = 40.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(account.label, style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(note, style = MaterialTheme.typography.bodySmall, color = noteColor)
        }
        end()
    }
}

@Composable
private fun PeoplePage(accounts: List<MuseAccount>, state: SpvUiState, actions: SpvActions) = Column(Modifier.fillMaxSize()) {
    val sorted = remember(accounts) { sortAccounts(accounts, AccountSort.QUOTA) }
    fun ready(account: MuseAccount) = account.id in state.signedInIds && !account.sessionExpired
    fun note(account: MuseAccount): String = when {
        !ready(account) -> tr("Login dulu di tab Akun", "Sign in from the Accounts tab first")
        account.weeklyLeft == 0 -> tr("Token habis", "Out of tokens")
        account.weeklyLeft != null -> tr("Sisa token ${account.weeklyLeft}%", "${account.weeklyLeft}% of tokens left")
        else -> tr("Sisa token belum dibaca", "Tokens not read yet")
    }

    var supervisorId by rememberSaveable { mutableStateOf(state.team?.supervisorId ?: sorted.firstOrNull(::ready)?.id) }
    var memberIds by rememberSaveable {
        mutableStateOf(
            state.team?.members?.map { it.accountId }
                ?: sorted.filter { ready(it) && it.weeklyLeft != 0 && it.id != supervisorId }.map { it.id }
        )
    }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val chosen = accounts.filter { it.id in memberIds && it.id != supervisorId }

    PageBody {
        SectionCard {
            Column(Modifier.padding(vertical = 14.dp)) {
                CardTitle(tr("Siapa SPV-nya?", "Who is the supervisor?"), tr("SPV membagi tugas dan paling banyak memakai token.", "It hands out the work and uses the most tokens."))
                val shown = if (showAll) sorted else (sorted.take(2) + sorted.filter { it.id == supervisorId }).distinct()
                shown.forEach { account ->
                    val on = account.id == supervisorId
                    PersonRow(
                        account,
                        note(account),
                        Modifier.selectable(selected = on, enabled = ready(account), role = Role.RadioButton) { supervisorId = account.id }
                    ) {
                        RadioButton(on, null, enabled = ready(account), colors = RadioButtonDefaults.colors(MuseColors.Accent, MuseColors.TextMuted))
                    }
                }
                val hidden = sorted.size - shown.size
                if (hidden > 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { showAll = true }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr("Lihat $hidden akun lain", "Show $hidden more"), style = MaterialTheme.typography.labelLarge, color = MuseColors.TextPrimary, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.ExpandMore, null, tint = MuseColors.TextSecondary)
                    }
                }
                val old = state.team
                if (old != null && old.supervisorId != supervisorId && old.connectedIds.isNotEmpty()) {
                    Text(
                        tr("Mengganti SPV berarti timnya perlu dihubungkan lagi.", "With a new supervisor, the team has to be connected again."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MuseColors.StatusWarnText,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }
        }
        SectionCard {
            Column(Modifier.padding(vertical = 14.dp)) {
                CardTitle(tr("Siapa timnya?", "Who is on the team?"), tr("Akun yang boleh diberi tugas oleh SPV.", "Accounts the supervisor may give work to."))
                sorted.filter { it.id != supervisorId }.forEach { account ->
                    val on = account.id in memberIds
                    // Someone already on the team can always be taken off again.
                    val enabled = ready(account) || on
                    PersonRow(
                        account,
                        note(account),
                        Modifier.toggleable(value = on, enabled = enabled, role = Role.Checkbox) { memberIds = if (it) memberIds + account.id else memberIds - account.id }
                    ) {
                        Checkbox(on, null, enabled = enabled, colors = CheckboxDefaults.colors(MuseColors.Accent, MuseColors.TextMuted, MuseColors.InkOnAccent))
                    }
                }
            }
        }
    }
    val supervisor = supervisorId
    Footer(
        if (chosen.isEmpty()) tr("Pilih minimal 1 akun tim", "Choose at least 1 team account") else tr("Lanjut dengan ${chosen.size} akun", "Continue with ${chosen.size} accounts"),
        enabled = supervisor != null && chosen.isNotEmpty()
    ) {
        actions.setPeople(supervisor!!, chosen.map { it.id })
        actions.openPage(SpvPage.CONNECT)
    }
}

@Composable
private fun ConnectPage(accounts: List<MuseAccount>, team: SpvTeam, state: SpvUiState, actions: SpvActions) = Column(Modifier.fillMaxSize()) {
    val supervisor = accounts.firstOrNull { it.id == team.supervisorId } ?: return@Column
    val people = team.members.mapNotNull { member -> accounts.firstOrNull { it.id == member.accountId }?.let { member to it } }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val current = people.firstOrNull { it.first.accountId == (state.busyId ?: openId) && !it.first.isConnected }
        ?: people.firstOrNull { !it.first.isConnected }
    PageBody {
        if (current != null) {
            SectionCard {
                Column(Modifier.padding(vertical = 10.dp)) {
                    PersonRow(current.second, tr("Akun ke-${people.indexOf(current) + 1} dari ${people.size}", "Account ${people.indexOf(current) + 1} of ${people.size}")) {}
                    MemberSteps(current.first, current.second, supervisor, state, actions)
                }
            }
        }
        val rest = people.filter { it != current }
        if (rest.isNotEmpty()) {
            SectionCard {
                Column(Modifier.padding(vertical = 6.dp)) {
                    rest.forEach { (member, account) ->
                        if (member.isConnected) {
                            PersonRow(account, tr("Terhubung", "Connected"), noteColor = MuseColors.StatusLive) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = MuseColors.StatusLive)
                            }
                        } else {
                            PersonRow(
                                account,
                                if (member.step == SpvStep.INVITE) tr("Belum diundang", "Not invited yet") else tr("Belum selesai", "Not finished"),
                                Modifier.clickable(enabled = state.busyId == null, role = Role.Button) { openId = account.id }
                            ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MuseColors.TextMuted) }
                        }
                    }
                }
            }
        }
    }
    val connected = team.connectedIds.size
    if (connected > 0) {
        Footer(tr("Atur izin untuk $connected akun", "Set permissions for $connected accounts"), enabled = state.busyId == null, quiet = current != null) { actions.openPage(SpvPage.RULES) }
    } else {
        Footer(tr("Lanjut nanti", "Continue later"), quiet = true) { actions.openPage(null) }
    }
}

@Composable
private fun MemberSteps(member: SpvMember, account: MuseAccount, supervisor: MuseAccount, state: SpvUiState, actions: SpvActions) {
    val id = member.accountId
    val busy = state.busyId == id
    val error = state.errors[id]
    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        StepRow(
            1, SpvStep.INVITE, member.step,
            if (member.step > SpvStep.INVITE) tr("Undangan siap", "Invite ready") else tr("Buat undangan", "Create the invite"),
            tr("Sekawan meminta ${supervisor.label} membuat tautannya. Memakai sedikit token.", "Sekawan asks ${supervisor.label} to create the link. This uses a few tokens.")
        ) {
            StepButtons(
                busy, state.busyText, error, actions.cancel,
                tr("Buat undangan", "Create invite") to { actions.createInvite(id) },
                tr("Tempel tautan", "Paste link") to { actions.pasteInvite(id) },
                if (error != null) tr("Buka Network SPV", "Open supervisor's Network") to actions.openSupervisorNetwork else null
            )
        }
        StepRow(
            2, SpvStep.ACCEPT, member.step,
            tr("Setujui di ${account.label}", "Approve in ${account.label}"),
            tr("Halaman resmi muse.ai terbuka di akun ini. Kamu yang menekan setuju, lalu kembali ke sini.", "The official muse.ai page opens in this account. You press approve there, then come back.")
        ) {
            StepButtons(
                busy, state.busyText, error, actions.cancel,
                tr("Buka undangan", "Open invite") to { actions.openInvite(id) },
                tr("Sudah saya setujui", "I approved it") to { actions.accepted(id) }
            )
        }
        StepRow(
            3, SpvStep.CONFIRM, member.step,
            tr("Setujui di ${supervisor.label}", "Approve in ${supervisor.label}"),
            tr("Meta meminta kedua akun setuju. Lewati kalau tidak ada yang perlu disetujui.", "Meta asks both accounts to approve. Skip this if nothing is waiting there.")
        ) {
            StepButtons(
                busy, state.busyText, error, actions.cancel,
                tr("Buka Network SPV", "Open supervisor's Network") to actions.openSupervisorNetwork,
                tr("Sudah saya setujui", "I approved it") to { actions.confirmed(id) }
            )
        }
        StepRow(
            4, SpvStep.TEST, member.step,
            tr("Tes koneksi", "Test the connection"),
            tr("${supervisor.label} menyapa ${account.label} lewat Network. Kalau dibalas, akun ini terhubung.", "${supervisor.label} greets ${account.label} through Network. An answer means it is connected.")
        ) {
            StepButtons(
                busy, state.busyText, error, actions.cancel,
                (if (error == null) tr("Tes sekarang", "Test now") else tr("Tes lagi", "Test again")) to { actions.test(id) },
                tr("Lewati tes, sudah terhubung", "Skip, it is connected") to { actions.markConnected(id) }
            )
        }
        if (member.step > SpvStep.INVITE && !busy) {
            TextButton(onClick = { actions.restart(id) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("Ulangi dari awal", "Start over"), style = MaterialTheme.typography.labelLarge, color = MuseColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun StepRow(number: Int, step: SpvStep, current: SpvStep, title: String, note: String, actions: @Composable () -> Unit) {
    val done = current > step
    val now = current == step
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (done) MuseColors.StatusLive else if (now) MuseColors.Accent else MuseColors.SurfaceMuted)
                .then(if (done) Modifier.semantics { contentDescription = tr("Selesai", "Done") } else Modifier),
            contentAlignment = Alignment.Center
        ) {
            if (done) Icon(Icons.Rounded.Check, null, tint = MuseColors.SurfaceWhite, modifier = Modifier.size(18.dp))
            else Text("$number", style = MaterialTheme.typography.labelMedium, color = if (now) MuseColors.InkOnAccent else MuseColors.TextPrimary)
        }
        Column(modifier = Modifier.weight(1f).padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (now || done) MuseColors.TextPrimary else MuseColors.TextSecondary)
            if (now) {
                Text(note, style = MaterialTheme.typography.bodyMedium, color = MuseColors.TextSecondary)
                actions()
            }
        }
    }
}

@Composable
private fun StepButtons(
    busy: Boolean,
    busyText: String?,
    error: String?,
    onCancel: () -> Unit,
    main: Pair<String, () -> Unit>,
    vararg others: Pair<String, () -> Unit>?
) {
    if (busy) {
        BusyRow(busyText, onCancel)
        return
    }
    if (error != null) {
        Text(error, style = MaterialTheme.typography.bodyMedium, color = MuseColors.StatusDanger, modifier = Modifier.padding(top = 4.dp))
    }
    PillButton(onClick = main.second, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(main.first, style = MaterialTheme.typography.labelLarge) }
    others.filterNotNull().forEach { (text, action) ->
        PillButton(
            onClick = action,
            container = MuseColors.SurfaceSoft,
            contentColor = MuseColors.TextPrimary,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) { Text(text, style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
private fun BusyRow(text: String?, onCancel: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MuseColors.Accent)
        Text(
            text ?: tr("Sedang bekerja...", "Working..."),
            style = MaterialTheme.typography.bodyMedium,
            color = MuseColors.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Batal", "Cancel"), color = MuseColors.StatusDanger) }
    }
}

@Composable
private fun RulesPage(accounts: List<MuseAccount>, team: SpvTeam, state: SpvUiState, actions: SpvActions) = Column(Modifier.fillMaxSize()) {
    val rules = team.rules
    val supervisor = accounts.firstOrNull { it.id == team.supervisorId }?.label.orEmpty()
    val busy = state.busyId != null
    val waiting = team.members.count { it.isConnected && !it.rulesSent }
    PageBody {
        SectionCard {
            Column(Modifier.padding(top = 14.dp)) {
                Text(tr("Boleh tanpa bertanya", "Allowed without asking"), style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary, modifier = Modifier.padding(horizontal = 18.dp))
                ToggleRow(tr("Menerima tugas dari SPV", "Take tasks from the supervisor"), tr("Tim langsung mengerjakan.", "The team starts right away."), rules.takeTasks, enabled = !busy) { actions.setRules(rules.copy(takeTasks = it)) }
                ToggleRow(tr("Melaporkan hasil", "Report results"), tr("Kemajuan, hasil, dan kendala.", "Progress, results, and problems."), rules.report, enabled = !busy) { actions.setRules(rules.copy(report = it)) }
                ToggleRow(tr("Berbagi file hasil kerja", "Share work files"), tr("Hanya file untuk tugas itu.", "Only files made for that task."), rules.shareFiles, enabled = !busy) { actions.setRules(rules.copy(shareFiles = it)) }
            }
        }
        SectionCard {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("Selalu tanya kamu dulu", "Always ask you first"), style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
                Text(
                    tr("Mengirim pesan, membeli, menghapus, dan membagikan data pribadi. Ini instruksi untuk Muse, bukan kunci, jadi tetap periksa sesekali.", "Sending messages, buying, deleting, and sharing private data. This is an instruction to Muse, not a lock, so still check now and then."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MuseColors.TextSecondary
                )
            }
        }
        SectionCard {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr("Pesan yang dikirim ke tim", "Message sent to the team"), style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
                Surface(shape = RoundedCornerShape(16.dp), color = MuseColors.SurfaceSoft) {
                    Text(rules.message(supervisor), style = MaterialTheme.typography.bodyMedium, color = MuseColors.TextPrimary, modifier = Modifier.fillMaxWidth().padding(14.dp))
                }
                OutlinedTextField(
                    value = rules.extra,
                    onValueChange = { if (it.length <= 400) actions.setRules(rules.copy(extra = it)) },
                    enabled = !busy,
                    label = { Text(tr("Aturan tambahan (boleh kosong)", "Extra rule (optional)")) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        state.errors.forEach { (id, message) ->
            val name = accounts.firstOrNull { it.id == id }?.label ?: return@forEach
            Text("$name: $message", style = MaterialTheme.typography.bodyMedium, color = MuseColors.StatusDanger, modifier = Modifier.padding(horizontal = 8.dp))
        }
    }
    when {
        busy -> Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) { BusyRow(state.busyText, actions.cancel) }
        waiting > 0 -> Footer(tr("Kirim izin ke $waiting akun", "Send to $waiting accounts"), onClick = actions.sendRules)
        else -> Footer(tr("Selesai", "Done")) { actions.openPage(null) }
    }
}

/** The supervisor part of the Network page: an offer first, the team once it exists. */
@Composable
internal fun SpvCard(accounts: List<MuseAccount>, state: SpvUiState, actions: SpvActions) {
    val team = state.team
    val supervisor = accounts.firstOrNull { it.id == team?.supervisorId }
    if (team == null || supervisor == null) {
        SectionCard(Modifier.guideMark("spv")) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { actions.openPage(SpvPage.PEOPLE) }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.SupervisorAccount, null, tint = MuseColors.TextPrimary, modifier = Modifier.size(28.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(tr("Jadikan satu akun SPV", "Make one account the supervisor"), style = MaterialTheme.typography.titleMedium, color = MuseColors.TextPrimary)
                    Text(tr("Kamu memberi satu tugas, SPV membaginya ke akun lain.", "You give one task, it shares the work with the others."), style = MaterialTheme.typography.bodyMedium, color = MuseColors.TextSecondary)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MuseColors.TextMuted)
            }
        }
        return
    }

    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    if (confirm) {
        ConfirmDialog(
            title = tr("Bubarkan tim SPV?", "Disband the team?"),
            message = tr("Hanya pengaturan di Sekawan yang dihapus. Koneksi di muse.ai tetap ada sampai kamu memutusnya di halaman Network tiap akun.", "Only the setup in Sekawan is removed. The connections on muse.ai stay until you end them on each account's Network page."),
            confirmLabel = tr("Bubarkan", "Disband"),
            onDismiss = { confirm = false },
            onConfirm = { confirm = false; actions.disband() }
        )
    }
    SectionCard {
        Column(Modifier.padding(vertical = 12.dp)) {
            val count = team.members.size
            PersonRow(supervisor, tr("SPV untuk $count akun, ${team.connectedIds.size} terhubung", "Supervises $count accounts, ${team.connectedIds.size} connected")) {
                Box {
                    HeaderIconButton(Icons.Rounded.MoreVert, tr("Menu tim SPV", "Team menu"), { menu = true })
                    DropdownMenu(menu, { menu = false }, containerColor = MuseColors.SurfaceWhite) {
                        val item: @Composable (String, androidx.compose.ui.graphics.Color, () -> Unit) -> Unit = { text, color, action ->
                            DropdownMenuItem(text = { Text(text, color = color) }, onClick = { menu = false; action() })
                        }
                        item(tr("Ubah SPV atau tim", "Change the team"), MuseColors.TextPrimary) { actions.openPage(SpvPage.PEOPLE) }
                        item(tr("Atur izin", "Set permissions"), MuseColors.TextPrimary) { actions.openPage(SpvPage.RULES) }
                        item(tr("Bubarkan tim", "Disband the team"), MuseColors.StatusDanger) { confirm = true }
                    }
                }
            }
            PillButton(onClick = actions.giveTask, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(tr("Beri tugas", "Give a task"), style = MaterialTheme.typography.labelLarge)
            }
            HorizontalDivider(color = MuseColors.BorderSubtle, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            team.members.forEach { member ->
                val account = accounts.firstOrNull { it.id == member.accountId } ?: return@forEach
                val (note, color) = when {
                    !member.isConnected -> tr("Belum terhubung, lanjutkan", "Not connected, continue") to MuseColors.StatusWarnText
                    !member.rulesSent -> tr("Terhubung, izin belum dikirim", "Connected, permissions not sent") to MuseColors.StatusWarnText
                    member.testedAtMs > 0L -> tr("Terhubung, dites ${formatRelativeTime(member.testedAtMs, System.currentTimeMillis())}", "Connected, tested ${formatRelativeTime(member.testedAtMs, System.currentTimeMillis())}") to MuseColors.StatusLive
                    else -> tr("Terhubung", "Connected") to MuseColors.StatusLive
                }
                PersonRow(
                    account, note,
                    Modifier.clickable(role = Role.Button) { actions.openPage(if (member.isConnected) SpvPage.RULES else SpvPage.CONNECT) },
                    color
                ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MuseColors.TextMuted) }
            }
        }
    }
}

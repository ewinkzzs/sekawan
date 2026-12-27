package com.museai.container

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** [links] are the addresses behind the links in the reply; their visible text is often shortened. */
internal data class MuseAnswer(val text: String, val links: List<String> = emptyList())

/**
 * Sets the team up by asking the supervisor's own Muse for the parts it can do.
 * It never approves a connection: that stays with the user, on muse.ai.
 */
internal class SpvSetup(
    private val scope: CoroutineScope,
    initial: SpvTeam?,
    private val save: (SpvTeam?) -> Unit,
    private val label: (String) -> String,
    private val ask: suspend (accountId: String, prompt: String) -> Result<MuseAnswer>,
    private val now: () -> Long = System::currentTimeMillis
) {
    var team by mutableStateOf(initial)
        private set
    /** Account being worked on. One at a time, because every step talks to the same supervisor. */
    var busyId by mutableStateOf<String?>(null)
        private set
    var errors by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    private var job: Job? = null

    private fun update(new: SpvTeam?) {
        team = new
        save(new)
    }

    private fun step(accountId: String, transform: (SpvMember) -> SpvMember) {
        errors = errors - accountId
        team?.let { update(it.change(accountId, transform)) }
    }

    fun setPeople(supervisorId: String, memberIds: List<String>) {
        cancel()
        errors = emptyMap()
        update((team ?: SpvTeam(supervisorId, emptyList())).withPeople(supervisorId, memberIds))
    }

    fun setRules(rules: SpvRules) {
        team?.let { update(it.withRules(rules)) }
    }

    fun disband() {
        cancel()
        errors = emptyMap()
        update(null)
    }

    fun forget(accountId: String) = changePeople(accountId) { it.without(accountId) }

    fun recheck(accountId: String) = changePeople(accountId) { it.recheck(accountId) }

    private fun changePeople(accountId: String, change: (SpvTeam) -> SpvTeam?) {
        val current = team ?: return
        if (accountId != current.supervisorId && current.member(accountId) == null) return
        cancel()
        update(change(current))
    }

    fun cancel() {
        job?.cancel()
        job = null
        busyId = null
    }

    fun useInvite(accountId: String, link: String) = step(accountId) { it.copy(step = SpvStep.ACCEPT, inviteLink = link) }
    fun accepted(accountId: String) = step(accountId) { it.copy(step = SpvStep.CONFIRM) }
    fun confirmed(accountId: String) = step(accountId) { it.copy(step = SpvStep.TEST) }
    fun restart(accountId: String) = step(accountId) { SpvMember(accountId) }

    /** The user can see on muse.ai what this app cannot. */
    fun markConnected(accountId: String) = connected(accountId, testedAt = 0L)

    private fun connected(accountId: String, testedAt: Long) =
        step(accountId) { it.copy(step = SpvStep.CONNECTED, inviteLink = "", testedAtMs = testedAt) }

    fun createInvite(accountId: String) = work(accountId) { supervisor ->
        val name = label(accountId)
        ask(
            supervisor,
            tr(
                "Buatkan tautan undangan Muse Network baru untuk menghubungkan Muse ini dengan akun saya yang lain, yaitu $name. Tulis tautannya lengkap di jawabanmu.",
                "Create a new Muse Network invite link to connect this Muse with another account of mine, $name. Write the full link in your answer."
            )
        ).fold(
            onSuccess = { answer ->
                val link = answer.links.firstOrNull(MuseLinks::isInvite) ?: MuseLinks.find(answer.text)?.takeIf(MuseLinks::isInvite)
                if (link != null) useInvite(accountId, link)
                else fail(accountId, tr("SPV menjawab tanpa tautan. Buat tautannya di halaman Network SPV, salin, lalu tempel di sini.", "The supervisor answered without a link. Create it on the supervisor's Network page, copy it, then paste it here."))
            },
            onFailure = { fail(accountId, it.message) }
        )
    }

    fun test(accountId: String) = work(accountId) { supervisor ->
        val name = label(accountId)
        ask(
            supervisor,
            tr(
                "Tes koneksi Muse Network. Kirim sapaan singkat ke Muse milik akun saya yang bernama $name, lalu tunggu balasannya. Kalau dia membalas, tutup jawabanmu dengan $PASS. Kalau tidak bisa, tutup dengan $FAIL dan sebut alasannya sebelum itu.",
                "Muse Network connection test. Send a short greeting to the Muse of my account named $name and wait for its answer. If it answers, end your reply with $PASS. If not, end with $FAIL and give the reason before that."
            )
        ).fold(
            onSuccess = { answer ->
                // The last marker counts: a reply may repeat the question before it answers.
                val pass = answer.text.lastIndexOf(PASS)
                val fail = answer.text.lastIndexOf(FAIL)
                if (pass > fail) connected(accountId, now())
                else fail(accountId, answer.text.replace(FAIL, "").replace(PASS, "").trim().take(220).ifEmpty { tr("SPV tidak mendapat balasan.", "The supervisor got no answer.") })
            },
            onFailure = { fail(accountId, it.message) }
        )
    }

    /** Tells each connected account what it may do for the supervisor. Accounts already told are skipped. */
    fun sendRules(onDone: (sent: Int) -> Unit = {}) {
        val current = team ?: return
        if (busyId != null) return
        val waiting = current.members.filter { it.isConnected && !it.rulesSent }.map { it.accountId }
        if (waiting.isEmpty()) return
        val text = current.rules.message(label(current.supervisorId))
        run {
            var sent = 0
            for (id in waiting) {
                busyId = id
                errors = errors - id
                ask(id, text).onSuccess {
                    step(id) { it.copy(rulesSent = true) }
                    sent++
                }.onFailure { fail(id, it.message) }
            }
            onDone(sent)
        }
    }

    private fun work(accountId: String, block: suspend (supervisorId: String) -> Unit) {
        val supervisor = team?.supervisorId ?: return
        if (busyId != null || team?.member(accountId) == null) return
        busyId = accountId
        errors = errors - accountId
        run { block(supervisor) }
    }

    private fun run(block: suspend () -> Unit) {
        val new = scope.launch(start = CoroutineStart.LAZY) {
            try {
                block()
            } finally {
                // Also when the group cancels it. A newer job may have taken over by then.
                if (job === coroutineContext[Job]) busyId = null
            }
        }
        job = new
        new.start()
    }

    private fun fail(accountId: String, message: String?) {
        errors = errors + (accountId to (message ?: tr("Belum berhasil. Coba lagi.", "That did not work. Try again.")))
    }

    internal companion object {
        const val PASS = "SEKAWAN-OK"
        const val FAIL = "SEKAWAN-GAGAL"
    }
}

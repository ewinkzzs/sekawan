package com.museai.container

import android.content.Context
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

/** How far one team account has come towards a working connection with the supervisor. */
enum class SpvStep { INVITE, ACCEPT, CONFIRM, TEST, CONNECTED }

@Immutable
data class SpvMember(
    val accountId: String,
    val step: SpvStep = SpvStep.INVITE,
    val inviteLink: String = "",
    /** 0 when the user marked it connected without a test. */
    val testedAtMs: Long = 0L,
    val rulesSent: Boolean = false
) {
    val isConnected: Boolean get() = step == SpvStep.CONNECTED
}

@Immutable
data class SpvRules(
    val takeTasks: Boolean = true,
    val report: Boolean = true,
    val shareFiles: Boolean = false,
    val extra: String = ""
) {
    /** What every team account is told. The part about asking first is always there. */
    fun message(supervisor: String): String {
        val allowed = buildList {
            if (takeTasks) add(tr("menerima dan mengerjakan tugas", "take on tasks"))
            if (report) add(tr("melaporkan kemajuan, hasil, dan kendala", "report progress, results, and problems"))
            if (shareFiles) add(tr("membagikan file hasil tugas itu", "share the files made for that task"))
        }
        return buildString {
            append(
                if (allowed.isEmpty()) {
                    tr("Untuk koneksi Network dengan $supervisor, tanya saya dulu sebelum menerima tugas atau membagikan apa pun.", "For the Network connection with $supervisor, ask me before taking tasks or sharing anything.")
                } else {
                    tr("Untuk koneksi Network dengan $supervisor, kamu boleh tanpa bertanya: ${allowed.joinToString("; ")}.", "For the Network connection with $supervisor, you may do this without asking: ${allowed.joinToString("; ")}.")
                }
            )
            append(' ')
            append(tr("Selalu tanya saya dulu sebelum mengirim pesan, membeli, menghapus, atau membagikan data pribadi dan kata sandi.", "Always ask me before you send messages, buy, delete, or share private data and passwords."))
            if (extra.isNotBlank()) append(' ').append(extra.trim())
        }
    }
}

/** One account that hands work to others through Muse Network. Meta has no such role; this app keeps it. */
@Immutable
data class SpvTeam(
    val supervisorId: String,
    val members: List<SpvMember>,
    val rules: SpvRules = SpvRules()
) {
    val connectedIds: Set<String> get() = members.filter { it.isConnected }.mapTo(LinkedHashSet()) { it.accountId }

    fun member(accountId: String): SpvMember? = members.firstOrNull { it.accountId == accountId }

    fun change(accountId: String, transform: (SpvMember) -> SpvMember): SpvTeam =
        copy(members = members.map { if (it.accountId == accountId) transform(it) else it })

    /** The same supervisor keeps the connections already made; a new one starts over. */
    fun withPeople(supervisor: String, memberIds: List<String>): SpvTeam = SpvTeam(
        supervisorId = supervisor,
        members = memberIds.filter { it != supervisor }.distinct().map { id ->
            member(id)?.takeIf { supervisor == supervisorId } ?: SpvMember(id)
        },
        rules = rules
    )

    fun withRules(new: SpvRules): SpvTeam =
        if (new == rules) this else copy(rules = new, members = members.map { it.copy(rulesSent = false) })

    /** Null when nothing useful is left. */
    fun without(accountId: String): SpvTeam? = when {
        accountId == supervisorId -> null
        else -> copy(members = members.filterNot { it.accountId == accountId }).takeIf { it.members.isNotEmpty() }
    }

    /** After a sign-out another Muse account may be signed in, so the old connection has to prove itself again. */
    fun recheck(accountId: String): SpvTeam = copy(
        members = members.map {
            if (accountId != supervisorId && it.accountId != accountId) it
            else it.copy(step = if (it.isConnected) SpvStep.TEST else it.step, testedAtMs = 0L, rulesSent = false)
        }
    )

    fun toJson(): String = JSONObject()
        .put("supervisor", supervisorId)
        .put("takeTasks", rules.takeTasks)
        .put("report", rules.report)
        .put("shareFiles", rules.shareFiles)
        .put("extra", rules.extra)
        .put("members", JSONArray(members.map {
            JSONObject()
                .put("id", it.accountId)
                .put("step", it.step.name)
                .put("link", it.inviteLink)
                .put("testedAt", it.testedAtMs)
                .put("rulesSent", it.rulesSent)
        }))
        .toString()

    companion object {
        fun fromJson(raw: String?): SpvTeam? = runCatching {
            val o = JSONObject(raw!!)
            val list = o.getJSONArray("members")
            SpvTeam(
                supervisorId = o.getString("supervisor"),
                members = (0 until list.length()).map { i ->
                    val m = list.getJSONObject(i)
                    SpvMember(
                        accountId = m.getString("id"),
                        step = SpvStep.entries.firstOrNull { it.name == m.optString("step") } ?: SpvStep.INVITE,
                        inviteLink = m.optString("link"),
                        testedAtMs = m.optLong("testedAt"),
                        rulesSent = m.optBoolean("rulesSent")
                    )
                },
                rules = SpvRules(
                    takeTasks = o.optBoolean("takeTasks", true),
                    report = o.optBoolean("report", true),
                    shareFiles = o.optBoolean("shareFiles"),
                    extra = o.optString("extra")
                )
            )
        }.getOrNull()
    }
}

internal class SpvStore(context: Context) {
    private val prefs = AppPrefs.of(context)

    /** Accounts deleted while the app was closed are dropped. */
    fun load(accountIds: Set<String>): SpvTeam? {
        val saved = SpvTeam.fromJson(prefs.getString(AppPrefs.SPV_TEAM, null)) ?: return null
        val missing = (saved.members.map { it.accountId } + saved.supervisorId).filterNot { it in accountIds }
        return missing.fold(saved as SpvTeam?) { team, id -> team?.without(id) }
    }

    fun save(team: SpvTeam?) {
        prefs.edit().apply { if (team == null) remove(AppPrefs.SPV_TEAM) else putString(AppPrefs.SPV_TEAM, team.toJson()) }.apply()
    }
}

/** One line of a supervisor's report about one team account. */
@Immutable
data class SpvStatus(val name: String, val state: State, val note: String) {
    enum class State { DONE, WORKING, WAITING, FAILED }
}

/** The supervisor is asked for lines like "STATUS | Riset | selesai | Harga pesaing". */
internal object SpvReport {
    private val line = Regex("""^[\s\-*•|]*\**STATUS\**\s*\|\s*([^|]+?)\s*\|\s*([^|]+?)\s*(?:\|\s*(.*?)\s*\|?\s*)?$""", RegexOption.IGNORE_CASE)

    fun parse(text: String): Pair<String, List<SpvStatus>> {
        val rows = mutableListOf<SpvStatus>()
        val rest = text.lines().filter { raw ->
            val match = line.find(raw) ?: return@filter true
            // An unknown word stays in the text instead of being shown as something it may not mean.
            val state = state(match.groupValues[2]) ?: return@filter true
            rows += SpvStatus(match.groupValues[1].trim('*', '@', ' '), state, match.groupValues[3].trim('*', ' '))
            false
        }
        return rest.joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim() to rows
    }

    private fun state(raw: String): SpvStatus.State? = when (raw.trim('*', ' ', '.').lowercase()) {
        "selesai", "done" -> SpvStatus.State.DONE
        "dikerjakan", "working" -> SpvStatus.State.WORKING
        "menunggu", "waiting" -> SpvStatus.State.WAITING
        "gagal", "failed" -> SpvStatus.State.FAILED
        else -> null
    }
}

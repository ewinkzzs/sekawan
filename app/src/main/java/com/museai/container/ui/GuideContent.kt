package com.museai.container.ui

import com.museai.container.SpaceMessage
import com.museai.container.SpvMember
import com.museai.container.SpvStep
import com.museai.container.SpvTeam
import com.museai.container.tr

/** Which real screen of the app a step shows, and what is outlined on it. */
internal enum class GuideScene(val mark: String? = null) {
    ADD_ACCOUNT("add"),
    OPEN_ACCOUNT("open:studio"),
    MANAGE_ACCOUNT("manage:studio"),
    NETWORK_ACCOUNT("network:studio"),
    NETWORK_WATCH("network:client"),
    ACCEPT_INVITE("network:studio"),
    BOTH_CONFIRM,
    CHAT,
    GROUP,
    GROUP_RELAY,
    SPV_START("spv"),
    SPV_PEOPLE,
    SPV_CONNECT,
    SPV_RULES,
    GROUP_SPV
}

/** [prompt] is text to paste into Muse; it is shown as a chat bubble with a copy button. */
internal class GuideStep(val title: String, val body: String, val scene: GuideScene, val prompt: String? = null)

internal enum class GuideTopic(val tab: HomeTab) {
    START(HomeTab.ACCOUNTS),
    NETWORK(HomeTab.NETWORK),
    SPV(HomeTab.NETWORK),
    GROUP(HomeTab.GROUP_ROOM);

    val title: String
        get() = when (this) {
            START -> tr("Tambah dan pindah akun", "Add and switch accounts")
            NETWORK -> tr("Hubungkan Muse lewat Network", "Connect Muses with Network")
            SPV -> tr("Jadikan satu akun SPV", "Make one account the supervisor")
            GROUP -> tr("Tanya banyak akun di Grup", "Ask several accounts in Group")
        }

    val actionLabel: String
        get() = tr("Buka tab ${tab.label}", "Open the ${tab.label} tab")

    val steps: List<GuideStep>
        get() = when (this) {
            START -> listOf(
                GuideStep(
                    tr("Tambah akun", "Add an account"),
                    tr("Ketuk +, lalu login. Login tiap akun terpisah, jadi akun lain tidak ikut keluar.", "Tap +, then sign in. Each sign-in is separate, so the others stay signed in."),
                    GuideScene.ADD_ACCOUNT
                ),
                GuideStep(
                    tr("Buka akun", "Open an account"),
                    tr("Ketuk namanya. Angka persen adalah sisa token minggu ini.", "Tap its name. The percentage is what is left of this week's tokens."),
                    GuideScene.OPEN_ACCOUNT
                ),
                GuideStep(
                    tr("Atur akun", "Manage an account"),
                    tr("Ketuk titik tiga untuk mengganti nama, warna, atau foto, dan untuk menghapus akun.", "Tap the three dots to change the name, color, or photo, or to delete the account."),
                    GuideScene.MANAGE_ACCOUNT
                )
            )

            NETWORK -> listOf(
                GuideStep(
                    tr("Pilih akun yang mengundang", "Choose the inviting account"),
                    tr("Di tab Network, ketuk akunnya. Halaman Network milik muse.ai terbuka.", "In the Network tab, tap the account. Its Network page on muse.ai opens."),
                    GuideScene.NETWORK_ACCOUNT
                ),
                GuideStep(
                    tr("Buat tautan undangan", "Create an invite link"),
                    tr("Buat dari halaman itu, atau minta lewat chat Muse. Kirim tautannya hanya ke orang yang kamu percaya.", "Create it on that page, or ask Muse in chat. Send the link only to someone you trust."),
                    GuideScene.CHAT,
                    tr("Bantu saya menghubungkan Muse ini dengan Muse lain. Buatkan tautan undangannya.", "Help me connect this Muse with another Muse. Create the invite link.")
                ),
                GuideStep(
                    tr("Terima undangan", "Accept an invite"),
                    tr("Kalau kamu yang diundang: salin tautannya, ketuk Tempel undangan di tab Network, lalu pilih akun penerima.", "If you were invited: copy the link, tap Paste invite in the Network tab, then choose the account that accepts."),
                    GuideScene.ACCEPT_INVITE
                ),
                GuideStep(
                    tr("Setujui di kedua sisi", "Confirm on both sides"),
                    tr("Koneksi baru aktif setelah kedua pihak setuju. Setelah itu Muse menanyakan hubungan kalian dan apa yang boleh dibagikan.", "The connection starts only after both sides confirm. Muse then asks how you know each other and what it may share."),
                    GuideScene.BOTH_CONFIRM
                ),
                GuideStep(
                    tr("Tulis izin yang jelas", "Write a clear permission"),
                    tr("Tanpa izin, Muse bertanya dulu sebelum membagikan hal pribadi. Sebut apa yang boleh, apa yang tidak, dan kapan harus bertanya. Izin hanya berlaku untuk satu koneksi.", "Without one, Muse asks before sharing anything private. Say what is allowed, what is not, and when to ask. A permission covers one connection only."),
                    GuideScene.CHAT,
                    tr("Untuk koneksi ini, kamu boleh memberi tahu jam kosong saya tanpa bertanya. Jangan bagikan judul acara, lokasi, atau alasannya. Untuk hal lain, tanya saya dulu.", "For this connection, you may share when I am free without asking. Do not share event titles, places, or reasons. Ask me first about anything else.")
                ),
                GuideStep(
                    tr("Pantau percakapannya", "Keep an eye on it"),
                    tr("Buka lagi akunnya untuk membaca obrolan antar-Muse dan mengubah izin. Muse bisa keliru, jadi periksa sesekali.", "Open the account again to read what the Muses said and change permissions. Muse can make mistakes, so check now and then."),
                    GuideScene.NETWORK_WATCH
                )
            )

            SPV -> listOf(
                GuideStep(
                    tr("Mulai dari tab Network", "Start in the Network tab"),
                    tr("Ketuk Jadikan satu akun SPV. Kamu memberi satu tugas, SPV membaginya ke akun lain. Peran ini diatur Sekawan lewat instruksi, bukan fitur resmi Meta.", "Tap Make one account the supervisor. You give one task and it shares the work. Sekawan sets this role up with instructions; it is not an official Meta feature."),
                    GuideScene.SPV_START
                ),
                GuideStep(
                    tr("Pilih SPV dan timnya", "Choose the supervisor and team"),
                    tr("Pakai akun dengan token paling banyak sebagai SPV, lalu centang akun yang jadi timnya.", "Use the account with the most tokens as supervisor, then tick the accounts on its team."),
                    GuideScene.SPV_PEOPLE
                ),
                GuideStep(
                    tr("Hubungkan satu per satu", "Connect them one by one"),
                    tr("Sekawan meminta SPV membuat undangan dan membukanya di akun tim. Kamu yang menekan setuju di muse.ai. Kalau tautannya tidak muncul, buat di halaman Network SPV lalu tempel.", "Sekawan asks the supervisor for an invite and opens it in the team account. You press approve on muse.ai. If no link appears, create it on the supervisor's Network page and paste it."),
                    GuideScene.SPV_CONNECT
                ),
                GuideStep(
                    tr("Atur izin", "Set permissions"),
                    tr("Pilih apa yang boleh tanpa bertanya, baca pesannya, lalu kirim ke tim.", "Choose what is allowed without asking, read the message, then send it to the team."),
                    GuideScene.SPV_RULES
                ),
                GuideStep(
                    tr("Beri tugas di Grup", "Give a task in Group"),
                    tr("Biarkan Lewat SPV menyala dan tulis tugasnya. Statusnya berasal dari laporan SPV dan bisa keliru. Matikan Lewat SPV untuk bertanya ke semua akun seperti biasa.", "Leave Via supervisor on and write the task. The status is what the supervisor reports and can be wrong. Turn it off to ask every account as usual."),
                    GuideScene.GROUP_SPV
                ),
                GuideStep(
                    tr("Akun yang belum terhubung", "Accounts not connected yet"),
                    tr("SPV tetap bisa memberi mereka tugas dengan menyebut @nama di Grup. Mereka menjawab otomatis, paling banyak 4 kali oper.", "The supervisor can still give them work by writing @name in Group. They answer on their own, for up to 4 handoffs."),
                    GuideScene.GROUP_RELAY
                )
            )

            GROUP -> listOf(
                GuideStep(
                    tr("Pilih yang menjawab", "Choose who answers"),
                    tr("Ketik @ lalu nama akun, atau ketuk tombol @. Tanpa @, semua akun yang sudah login menjawab.", "Type @ and an account name, or tap the @ button. Without @, every signed-in account answers."),
                    GuideScene.GROUP
                ),
                GuideStep(
                    tr("Biarkan akun saling mengoper", "Let accounts hand work over"),
                    tr("Akun bisa menyebut akun lain untuk melanjutkan. Ketuk pesan untuk membalas, menyalin, atau menghapusnya.", "An account can mention another one to continue. Tap a message to reply, copy, or delete it."),
                    GuideScene.GROUP_RELAY
                )
            )
        }
}

/** Made-up accounts and messages for the example screens. Nothing here touches the user's data. */
internal object GuideSamples {
    private fun account(id: String, label: String, accent: AccentPreset, icon: AvatarIconPreset, used: Int, approvals: Int = 0) =
        MuseAccount(
            id = id,
            label = label,
            status = AccountStatus.ACTIVE,
            accentId = accent.id,
            avatarIconId = icon.id,
            lastOpenedEpochMs = 1L,
            pendingApprovalsCount = approvals,
            usageQuota = MuseUsageQuota(weeklyUsedPercent = used, weeklyResetText = "Jan 1, 7:30 AM", syncedAtEpochMs = 1L)
        )

    private val studio = account("studio", "Studio A", AccentPreset.CYAN, AvatarIconPreset.INITIALS, 12)
    private val client = account("client", "Klien Bandung", AccentPreset.TEAL, AvatarIconPreset.WORK, 27, approvals = 1)
    private val research = account("research", "Riset", AccentPreset.LAVENDER, AvatarIconPreset.CODE, 45)
    private val spv = account("spv", "SPV", AccentPreset.PINK, AvatarIconPreset.BOLT, 5)

    val team = listOf(studio, client, research)
    val teamWithSpv = listOf(spv) + team
    val pair = studio to client

    private val signedIn = teamWithSpv.mapTo(HashSet()) { it.id }
    val spvPeople = SpvUiState(signedInIds = signedIn)
    val spvHalf = SpvUiState(
        team = SpvTeam("spv", listOf(SpvMember("studio", SpvStep.CONNECTED, testedAtMs = 1L), SpvMember("client", SpvStep.ACCEPT), SpvMember("research"))),
        signedInIds = signedIn
    )

    fun report(): List<SpaceMessage> = listOf(
        SpaceMessage(1, "Anda", "user", tr("@spv siapkan promo akhir pekan", "@spv prepare the weekend promo"), listOf("spv"), System.currentTimeMillis()),
        SpaceMessage(
            2, "SPV", "agent",
            tr("Tugas sudah dibagi lewat Network.\nSTATUS | Riset | selesai | harga pesaing\nSTATUS | Studio A | dikerjakan | naskah 15 detik", "The work is shared through Network.\nSTATUS | Riset | done | competitor prices\nSTATUS | Studio A | working | 15-second script"),
            emptyList(), System.currentTimeMillis()
        )
    )

    fun handle(account: MuseAccount) = account.label.lowercase().replace(' ', '-')

    fun messages(relay: Boolean): List<SpaceMessage> {
        fun mine(text: String, vararg to: String) = SpaceMessage(1, "Anda", "user", text, to.toList(), System.currentTimeMillis())
        fun agent(id: Long, name: String, text: String, vararg to: String) = SpaceMessage(id, name, "agent", text, to.toList(), System.currentTimeMillis())
        return if (relay) {
            listOf(
                mine(tr("@spv siapkan promo akhir pekan", "@spv prepare the weekend promo"), "spv"),
                agent(2, "SPV", tr("@riset cek harga pesaing. @studio-a tulis naskahnya.", "@riset check competitor prices. @studio-a write the script."), "riset", "studio-a"),
                agent(3, "Riset", tr("Harga pesaing Rp45.000 sampai Rp60.000.", "Competitors charge Rp45,000 to Rp60,000.")),
                agent(4, "Studio A", tr("Naskah 15 detik sudah siap.", "The 15-second script is ready."))
            )
        } else {
            listOf(
                mine(tr("@studio-a @riset Judul mana yang lebih jelas?", "@studio-a @riset Which title is clearer?"), "studio-a", "riset"),
                agent(2, "Studio A", tr("Yang pertama, karena langsung menyebut hasilnya.", "The first, because it names the result right away.")),
                agent(3, "Riset", tr("Setuju. Yang kedua butuh konteks.", "Agreed. The second needs context."))
            )
        }
    }
}

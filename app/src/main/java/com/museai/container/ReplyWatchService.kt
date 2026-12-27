package com.museai.container

import android.app.ActivityManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.museai.container.ui.MuseAccount
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Keeps the process alive so loaded accounts go on receiving replies, and checks every other logged-in
 * account in turn. muse.ai can only push to Meta's own app, so this app has to look for itself.
 */
class ReplyWatchService : Service() {
    /** The open activity, which owns the account list while it exists. */
    internal interface Screen {
        val loadedAccountIds: Set<String>
        fun updateAccount(accountId: String, change: (MuseAccount) -> MuseAccount)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var started = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Always go to the foreground first: Android kills an app that stops before doing so.
        try {
            ServiceCompat.startForeground(
                this,
                ReplyNotifier.WATCH_NOTIFICATION_ID,
                ReplyNotifier.watching(this),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } catch (_: IllegalStateException) {
            // Android refused a start from the background. The next time the app opens it starts again.
            stopSelf()
            return START_NOT_STICKY
        }
        if (!isWanted(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!started) {
            started = true
            scope.launch {
                while (true) {
                    delay(CHECK_INTERVAL_MS)
                    checkClosedAccounts()
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun checkClosedAccounts() {
        val repository = AccountRepository(this)
        val poller = ReplyPoller(this)
        val seen = SeenReplies(this)
        val accounts = repository.loadAccounts()
        val withLogin = MuseWebViewManager().accountsWithCookies(accounts.map { it.id })
        for (account in accounts) {
            val loaded = screen?.loadedAccountIds.orEmpty()
            if (!shouldPoll(account, withLogin, loaded)) continue
            if (isMemoryLow()) return
            val snapshot = runCatching { poller.poll(account.id) }.getOrNull() ?: continue
            // Opened by the user while this check ran: they are looking at it.
            if (account.id in screen?.loadedAccountIds.orEmpty()) continue
            val isNew = seen.record(account.id, snapshot)
            val approvals = snapshot.approvals ?: account.pendingApprovalsCount
            if (isNew || approvals != account.pendingApprovalsCount) {
                update(repository, account.id) {
                    it.copy(unreadCount = it.unreadCount + if (isNew) 1 else 0, pendingApprovalsCount = approvals)
                }
            }
            if (isNew) ReplyNotifier.reply(this, account, snapshot.text.take(PREVIEW_LENGTH))
            if (approvals > account.pendingApprovalsCount) ReplyNotifier.approval(this, account, approvals)
        }
    }

    private fun update(repository: AccountRepository, accountId: String, change: (MuseAccount) -> MuseAccount) {
        val current = screen
        if (current != null) {
            current.updateAccount(accountId, change)
        } else {
            repository.saveAccounts(repository.loadAccounts().map { if (it.id == accountId) change(it) else it })
        }
    }

    private fun isMemoryLow(): Boolean {
        val info = ActivityManager.MemoryInfo()
        getSystemService(ActivityManager::class.java).getMemoryInfo(info)
        return info.lowMemory
    }

    companion object {
        const val PREVIEW_LENGTH = 240
        private const val CHECK_INTERVAL_MS = 15 * 60_000L
        internal var screen: Screen? = null

        internal fun shouldPoll(account: MuseAccount, withLogin: Set<String>, loaded: Set<String>): Boolean =
            account.id in withLogin && account.id !in loaded && !account.sessionExpired

        fun isWanted(context: Context): Boolean =
            AppPrefs.of(context).getBoolean(AppPrefs.BACKGROUND_MONITOR, true) &&
                ReplyNotifier.canNotify(context) &&
                AccountRepository(context).loadAccounts().any { it.openCount > 0 }

        /** Starts or stops the service to match the current setting, permission and accounts. */
        fun sync(context: Context) {
            val intent = Intent(context, ReplyWatchService::class.java)
            if (isWanted(context)) {
                runCatching { ContextCompat.startForegroundService(context, intent) }
            } else {
                context.stopService(intent)
            }
        }
    }
}

/** Resumes watching after a restart or an app update. */
class ReplyWatchBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            ReplyWatchService.sync(context)
            // Alarms are lost on both occasions.
            TokenReset.sync(context, AccountRepository(context).loadAccounts())
        }
    }
}

internal object AppPrefs {
    const val SORT = "account_sort"
    const val THEME = "theme_mode"
    const val LANGUAGE = "language"
    const val OFFICE = "virtual_office"
    const val SPV_TEAM = "spv_team"
    const val VIA_SPV = "group_via_spv"
    const val APP_LOCK = "app_lock"
    const val RESET_ALERTS = "token_reset_alerts"
    const val RESETS_ANNOUNCED = "token_resets_announced"
    const val BACKGROUND_MONITOR = "bg_monitor_enabled"
    const val ASKED_NOTIFICATIONS = "asked_notifications"

    fun of(context: Context): android.content.SharedPreferences =
        context.getSharedPreferences("muse_app_prefs", Context.MODE_PRIVATE)
}

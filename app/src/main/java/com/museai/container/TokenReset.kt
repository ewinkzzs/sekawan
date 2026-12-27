package com.museai.container

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.museai.container.ui.MuseAccount
import com.museai.container.ui.MuseUsageQuota
import com.museai.container.ui.weeklyLeft
import java.util.Calendar
import java.util.Locale

/** Tells the user once when an account that ran out of weekly tokens has passed its reset time. */
internal object TokenReset {
    private const val DAY_MS = 86_400_000L

    /** Muse shows minutes at best, so wait one more before saying the reset has happened. */
    private const val MARGIN_MS = 60_000L

    /** When the weekly tokens come back, or null when muse.ai did not say it in a form that can be trusted. */
    fun resetTime(quota: MuseUsageQuota): Long? =
        if (quota.weeklyResetsAtMs > 0L) quota.weeklyResetsAtMs else parse(quota.weeklyResetText, quota.syncedAtEpochMs)

    fun hasPassed(account: MuseAccount, nowMs: Long): Boolean {
        val quota = account.usageQuota ?: return false
        return account.weeklyLeft == 0 && (resetTime(quota) ?: return false) + MARGIN_MS <= nowMs
    }

    internal fun parse(text: String, readAtMs: Long): Long? {
        if (readAtMs <= 0L) return null
        IN_DURATION.find(text)?.let { match ->
            val amount = match.groupValues[1].toLong()
            return readAtMs + amount * when (match.groupValues[2].lowercase(Locale.ROOT).first()) {
                'm' -> 60_000L
                'h' -> 3_600_000L
                else -> DAY_MS
            }
        }
        val match = MONTH_DAY.find(text) ?: return null
        val month = MONTHS.indexOf(match.groupValues[1].lowercase(Locale.ROOT)).takeIf { it >= 0 } ?: return null
        val day = match.groupValues[2].toInt().takeIf { it in 1..31 } ?: return null
        val clock = CLOCK.find(text.substring(match.range.last + 1))
        var hour = 23
        var minute = 59
        if (clock != null) {
            hour = clock.groupValues[1].toInt()
            minute = clock.groupValues[2].ifEmpty { "0" }.toInt()
            when ((clock.groupValues[3] + clock.groupValues[4]).lowercase(Locale.ROOT)) {
                "am" -> if (hour == 12) hour = 0
                "pm" -> if (hour < 12) hour += 12
            }
            if (hour > 23 || minute > 59) return null
        }
        val calendar = Calendar.getInstance().apply {
            timeInMillis = readAtMs
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // The text has no year: a January reset read in December belongs to the next one.
        if (calendar.timeInMillis < readAtMs - 30 * DAY_MS) calendar.add(Calendar.YEAR, 1)
        return calendar.timeInMillis
    }

    /** Announces what is due and sets one alarm for the next reset. Safe to call at any time. */
    fun sync(context: Context, accounts: List<MuseAccount>, nowMs: Long = System.currentTimeMillis()) {
        val prefs = AppPrefs.of(context)
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val alarm = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, TokenResetReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarms.cancel(alarm)
        if (!prefs.getBoolean(AppPrefs.RESET_ALERTS, true)) return

        val empty = accounts.mapNotNull { account ->
            val quota = account.usageQuota ?: return@mapNotNull null
            if (account.weeklyLeft != 0 || account.sessionExpired) return@mapNotNull null
            resetTime(quota)?.let { account to it + MARGIN_MS }
        }
        val announced = prefs.getStringSet(AppPrefs.RESETS_ANNOUNCED, emptySet()).orEmpty()
        val keys = empty.associate { (account, at) -> account.id to "${account.id}:$at" }
        val now = mutableSetOf<String>()
        // A reset older than a day is no longer news.
        empty.filter { (_, at) -> at in (nowMs - DAY_MS)..nowMs }.forEach { (account, _) ->
            val key = keys.getValue(account.id)
            if (key in announced) {
                now += key
            } else if (ReplyNotifier.canNotify(context)) {
                ReplyNotifier.tokensReset(context, account)
                now += key
            }
        }
        if (now != announced) prefs.edit().putStringSet(AppPrefs.RESETS_ANNOUNCED, now).apply()

        val next = empty.map { it.second }.filter { it > nowMs }.minOrNull() ?: return
        // Inexact on purpose: it needs no special permission and lets the phone keep sleeping.
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm)
    }

    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val MONTH_DAY = Regex("(?i)\\b(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\.?\\s+(\\d{1,2})\\b")
    private val CLOCK = Regex("(?i)\\b(\\d{1,2})(?::(\\d{2})(?:\\s*(am|pm)\\b)?|\\s*(am|pm)\\b)")
    private val IN_DURATION = Regex("(?i)\\bin\\s+(\\d{1,3})\\s*(minutes?|mins?|hours?|hrs?|days?)\\b")
}

class TokenResetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        TokenReset.sync(context, AccountRepository(context).loadAccounts())
    }
}

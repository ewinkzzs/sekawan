package com.museai.container

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.museai.container.ui.MuseAccount

/** Android notifications for replies and approval requests, one per account. */
internal object ReplyNotifier {
    const val EXTRA_ACCOUNT_ID = "extra_account_id"
    const val WATCH_NOTIFICATION_ID = 1
    const val CHANNEL_REPLIES = "muse_replies"
    const val CHANNEL_APPROVALS = "muse_approvals"
    const val CHANNEL_WATCH = "muse_watch"
    private const val TAG_REPLY = "reply"
    private const val TAG_APPROVAL = "approval"

    fun canNotify(context: Context): Boolean {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_REPLIES, "Balasan Muse", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(CHANNEL_APPROVALS, "Butuh persetujuan", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(CHANNEL_WATCH, "Pemantauan aktif", NotificationManager.IMPORTANCE_MIN).apply {
                    setShowBadge(false)
                }
            )
        )
    }

    fun reply(context: Context, account: MuseAccount, preview: String) =
        post(context, TAG_REPLY, CHANNEL_REPLIES, account, preview.trim().ifEmpty { "Ada balasan baru" })

    fun approval(context: Context, account: MuseAccount, count: Int) {
        if (count > 0) post(context, TAG_APPROVAL, CHANNEL_APPROVALS, account, "$count hal menunggu persetujuanmu")
    }

    fun clear(context: Context, accountId: String) {
        val manager = NotificationManagerCompat.from(context)
        manager.cancel(TAG_REPLY, accountId.hashCode())
        manager.cancel(TAG_APPROVAL, accountId.hashCode())
    }

    fun watching(context: Context): Notification {
        ensureChannels(context)
        return NotificationCompat.Builder(context, CHANNEL_WATCH)
            .setSmallIcon(R.drawable.ic_notif_muse)
            .setContentTitle("Memantau balasan Muse")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setContentIntent(openIntent(context, null))
            .build()
    }

    private fun post(context: Context, tag: String, channel: String, account: MuseAccount, text: String) {
        if (!canNotify(context)) return
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notif_muse)
            .setLargeIcon(avatar(account))
            .setColor(account.accentColor.toArgb())
            .setContentTitle(account.label)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(openIntent(context, account.id))
            .build()
        // The permission can be withdrawn between the check and the post.
        try {
            NotificationManagerCompat.from(context).notify(tag, account.id.hashCode(), notification)
        } catch (_: SecurityException) {
        }
    }

    private fun openIntent(context: Context, accountId: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(EXTRA_ACCOUNT_ID, accountId)
        return PendingIntent.getActivity(
            context,
            accountId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun avatar(account: MuseAccount): Bitmap {
        val size = 128
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val half = size / 2f
        val photo = account.avatarPath?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
        if (photo != null) {
            val scaled = Bitmap.createScaledBitmap(photo, size, size, true)
            paint.shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            canvas.drawCircle(half, half, half, paint)
            return out
        }
        paint.color = account.accentColor.toArgb()
        canvas.drawCircle(half, half, half, paint)
        paint.color = android.graphics.Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = size * 0.4f
        paint.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText(account.initials, half, half - (paint.ascent() + paint.descent()) / 2f, paint)
        return out
    }
}

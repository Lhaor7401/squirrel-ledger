package com.squirrel.ledger.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.squirrel.ledger.R
import com.squirrel.ledger.parse.PayParser
import com.squirrel.ledger.ui.AddActivity
import com.squirrel.ledger.util.Fmt

/** 抓到一笔就发一条本地通知，点开直接进确认页。不依赖悬浮窗权限。 */
object Notifier {
    private const val CHANNEL_ID = "pending_txn"

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID, "待确认账单", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "自动识别到支付后，提醒你确认分类"
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun showPending(context: Context, txnId: Long, parsed: PayParser.Parsed) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val intent = Intent(context, AddActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AddActivity.EXTRA_TXN_ID, txnId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            txnId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (parsed.type == 1) {
            "记一笔收入 ¥" + Fmt.money(parsed.amountCents)
        } else {
            "记一笔支出 ¥" + Fmt.money(parsed.amountCents)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(title)
            .setContentText(parsed.merchant + " · 点击确认分类")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(txnId.toInt(), notification)
        } catch (_: SecurityException) {
            // 权限被收回时静默失败，账单仍已入库
        }
    }
}

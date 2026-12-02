package com.squirrel.ledger.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.squirrel.ledger.data.Db
import com.squirrel.ledger.data.Txn
import com.squirrel.ledger.parse.PayParser
import com.squirrel.ledger.util.Prefs

/**
 * 只白名单读取支付宝、微信、云闪付、几家银行的通知，其他 App 的通知内容一律不落库。
 */
class PayListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val context = applicationContext
        if (!Prefs.autoCapture(context)) return

        val pkg = sbn.packageName ?: return
        if (!PayParser.SUPPORTED.containsKey(pkg)) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val pieces = listOf(
            Notification.EXTRA_TEXT,
            Notification.EXTRA_BIG_TEXT,
            Notification.EXTRA_SUB_TEXT
        ).mapNotNull { extras.getCharSequence(it)?.toString() }
            .joinToString(" ")
            .trim()
        if (pieces.isEmpty()) return

        val parsed = PayParser.parse(pkg, title, pieces) ?: return
        val db = Db.get(context)

        val hash = "$pkg|${parsed.amountCents}|${parsed.merchant}".hashCode().toString()
        if (db.hasRecentDuplicate(hash)) return

        val now = System.currentTimeMillis()
        val id = db.insert(
            Txn(
                amount = parsed.amountCents,
                type = parsed.type,
                category = parsed.category,
                merchant = parsed.merchant,
                source = parsed.sourceName,
                note = "",
                time = now,
                status = 0,
                raw = (title + " " + pieces).take(200)
            )
        )
        if (id > 0) {
            Notifier.showPending(context, id, parsed)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = Unit
}

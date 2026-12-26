package com.Lia.assistant.action

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotificationAgentService : NotificationListenerService() {
    data class Entry(
        val id: String,
        val packageName: String,
        val appLabel: String,
        val sender: String,
        val message: String,
        val timestamp: Long,
        val replyAction: Notification.Action?
    )

    companion object {
        private const val MAX_ITEMS = 30
        private val items = ArrayDeque<Entry>()

        private val APP_LABELS = mapOf(
            "com.whatsapp" to "WhatsApp",
            "com.whatsapp.w4b" to "WhatsApp Business",
            "com.instagram.android" to "Instagram",
            "org.telegram.messenger" to "Telegram",
            "com.google.android.apps.messaging" to "Messages",
            "com.samsung.android.messaging" to "Messages"
        )

        fun isEnabled(ctx: Context): Boolean {
            val enabled = Settings.Secure.getString(
                ctx.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val me = ComponentName(ctx, NotificationAgentService::class.java).flattenToString()
            return enabled.split(':').any { it.equals(me, ignoreCase = true) }
        }

        @Synchronized
        fun getRecent(filter: String = "", limit: Int = 10): List<Entry> {
            val f = filter.trim().lowercase()
            val list = if (f.isEmpty()) {
                items.toList()
            } else {
                items.filter {
                    it.sender.lowercase().contains(f) ||
                        it.appLabel.lowercase().contains(f) ||
                        it.message.lowercase().contains(f)
                }
            }
            return list.takeLast(limit).reversed()
        }

        @Synchronized
        fun reply(ctx: Context, targetSenderOrApp: String, replyText: String): String {
            val q = targetSenderOrApp.trim().lowercase()
            val entry = items.lastOrNull {
                it.replyAction != null && (
                    q.isEmpty() ||
                        it.sender.lowercase().contains(q) ||
                        it.appLabel.lowercase().contains(q)
                    )
            } ?: return "no_replyable_notification_found"

            val action = entry.replyAction ?: return "no_reply_action"
            val remoteInputs = action.remoteInputs ?: return "no_remote_input"
            if (remoteInputs.isEmpty()) return "no_remote_input"

            return try {
                val intent = Intent()
                val bundle = Bundle()
                for (ri in remoteInputs) {
                    bundle.putCharSequence(ri.resultKey, replyText)
                }
                RemoteInput.addResultsToIntent(remoteInputs, intent, bundle)
                action.actionIntent.send(ctx, 0, intent)
                "replied_to_${entry.sender}"
            } catch (_: PendingIntent.CanceledException) {
                "reply_intent_canceled"
            } catch (_: Exception) {
                "reply_failed"
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName ?: return
        val notif = sbn.notification ?: return
        val extras = notif.extras ?: return

        val appLabel = APP_LABELS[pkg] ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()

        // Skip empty or self notifications
        if (pkg == packageName) return
        if (title.isEmpty() && text.isEmpty()) return

        // Find direct reply action if available
        val replyAction = notif.actions?.firstOrNull { act ->
            val inputs = act.remoteInputs
            inputs != null && inputs.isNotEmpty()
        }

        // Prioritize messaging apps and replyable notifications
        if (!APP_LABELS.containsKey(pkg) && replyAction == null) return

        val entry = Entry(
            id = sbn.key ?: "${pkg}_${sbn.postTime}",
            packageName = pkg,
            appLabel = appLabel,
            sender = title.ifBlank { appLabel },
            message = text,
            timestamp = sbn.postTime,
            replyAction = replyAction
        )

        synchronized(NotificationAgentService) {
            items.removeAll { it.sender == entry.sender && it.packageName == entry.packageName && it.message == entry.message }
            items.addLast(entry)
            while (items.size > MAX_ITEMS) items.removeFirst()
        }
    }
}

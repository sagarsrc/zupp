package com.zupp.gestures.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.zupp.gestures.data.NotificationBadges

/**
 * Optional notification-access service used only to compute per-app notification dots.
 * It never reads notification text; only package names and counts are kept in memory.
 */
class ZuppNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        publish()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        publish()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        publish()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        try {
            requestRebind(android.content.ComponentName(this, ZuppNotificationListener::class.java))
        } catch (_: RuntimeException) {
            // Best effort.
        }
    }

    private fun publish() {
        val counts = HashMap<String, Int>()
        val active = try {
            activeNotifications
        } catch (_: RuntimeException) {
            null
        } ?: return
        for (sbn in active) {
            val notification = sbn.notification ?: continue
            if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) continue
            if (notification.flags and Notification.FLAG_ONGOING_EVENT != 0) continue
            if (sbn.packageName == packageName) continue
            counts[sbn.packageName] = (counts[sbn.packageName] ?: 0) + 1
        }
        NotificationBadges.set(counts)
    }
}

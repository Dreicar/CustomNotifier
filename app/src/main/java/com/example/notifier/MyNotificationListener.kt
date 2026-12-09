package com.example.notifier

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class MyNotificationListener : NotificationListenerService() {
    private val prefs by lazy { getSharedPreferences("vib_prefs", Context.MODE_PRIVATE) }
    private val gate = NotificationGate()
    private val profiles by lazy { ProfileStore(prefs) }
    private var lastVibration = -10_000L

    companion object {
        @Volatile var connected = false
            private set
        fun reconnect(context: Context): Boolean = try {
            requestRebind(ComponentName(context, MyNotificationListener::class.java))
            true
        } catch (_: SecurityException) { false }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        connected = true
        gate.clear()
        // Do not replay notifications already present when access is granted or restored.
        try { activeNotifications?.forEach { gate.changed(it.key, signature(it.notification), true) } }
        catch (_: SecurityException) { /* Permission may have been revoked concurrently. */ }
        prefs.edit().putString("last_result", "listener_ready").apply()
    }

    override fun onListenerDisconnected() {
        connected = false
        super.onListenerDisconnected()
        reconnect(this)
    }

    override fun onDestroy() {
        connected = false
        super.onDestroy()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) { gate.remove(sbn.key) }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val observed = prefs.getStringSet("observed_apps", emptySet())?.toSet() ?: emptySet()
        if (sbn.packageName !in observed && observed.size < 200) {
            prefs.edit().putStringSet("observed_apps", observed + sbn.packageName).apply()
        }
        val notification = sbn.notification
        val isNewContent = gate.changed(sbn.key, signature(notification),
            notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
        prefs.edit().putLong("last_event_time", System.currentTimeMillis())
            .putString("last_package", sbn.packageName)
            .putInt("event_count", prefs.getInt("event_count", 0) + 1).apply()

        val reason = when {
            !prefs.getBoolean("enabled", true) -> "disabled"
            !isNewContent -> "duplicate"
            notification.flags and Notification.FLAG_GROUP_SUMMARY != 0 -> "summary"
            sbn.isOngoing -> "ongoing"
            else -> null
        }
        if (reason != null) { result(reason); return }
        if (!profiles.selection().includes(sbn.packageName)) {
            result("not_selected"); return
        }
        val ranking = Ranking()
        if (currentRanking.getRanking(sbn.key, ranking) && ranking.importance == 0) {
            result("blocked"); return
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastVibration < 750L) { result("burst"); return }
        try {
            val pattern = profiles.effective(sbn.packageName).waveform()
            val outcome = VibrationPlayer.play(this, pattern)
            if (outcome == "sent") lastVibration = now
            result(outcome)
        } catch (e: IllegalArgumentException) {
            result("invalid:${e.message}")
        } catch (_: SecurityException) {
            result("denied_permission")
        }
    }

    private fun result(message: String) { prefs.edit().putString("last_result", message).apply() }

    @Suppress("DEPRECATION")
    private fun signature(n: Notification): Int {
        val extras = n.extras
        // MessagingStyle bundles must be read by value: Bundle.toString includes object identity.
        val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.map {
            val bundle = it as? android.os.Bundle
            listOf(bundle?.getCharSequence("text")?.toString(), bundle?.getLong("time"))
        }
        return listOf(
            extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString("\n"),
            messages, n.number
        ).hashCode()
    }
}

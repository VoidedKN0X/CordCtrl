package com.vknxworks.cordctrl.notify

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import com.vknxworks.cordctrl.container

/**
 * "Run in the background": Discord has no push service for other apps, so CordCtrl keeps its own Gateway connection
 * open while you're away, which Android only allows from a foreground service (its notification sits quietly at the
 * bottom of the shade). The connection's only regular wake-up is Discord's heartbeat (about every 41 s); no wake
 * lock is held, and a dropped connection resumes when the network comes back. Runs only while the switch and
 * notifications are on and you're signed in.
 */
class BackgroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        goForeground()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground()
        val c = container
        if (!c.keepsRunning()) {
            stopSelf()
            return START_NOT_STICKY
        }
        c.mainHandler.post { c.ensureSession() }
        return START_STICKY
    }

    private fun goForeground() {
        runCatching { startForeground(Notifier.SERVICE_ID, container.notifier.serviceNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) }
            .onFailure { stopSelf() }
    }
}

/** After a restart (or an update), the background connection comes back while it's turned on. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        context.container.applyBackground()
    }
}

/** "Mark as read" on a message notification. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != MARK_READ) return
        val channel = intent.getLongExtra(EXTRA_CHANNEL, 0L)
        if (channel == 0L) return
        val c = context.container
        c.notifier.withdraw(channel)
        c.session.value?.ack(channel)
    }

    companion object {
        const val MARK_READ = "com.vknxworks.cordctrl.MARK_READ"
        const val EXTRA_CHANNEL = "channel"
    }
}

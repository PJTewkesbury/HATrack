package com.petert.hatrack

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON" -> {}
            else -> return
        }
        val prefs = Prefs.get(context)
        if (!prefs.getBoolean(Prefs.KEY_ENABLED, false)) return
        val state = prefs.getString(Prefs.KEY_STATE, "still")
        val minutes = (if (state == "moving")
            prefs.getInt(Prefs.KEY_FAST_INTERVAL, 15)
        else
            prefs.getInt(Prefs.KEY_INTERVAL, 60)).toLong()
        Scheduler.schedule(context, minutes)
        try { Motion.register(context) } catch (_: Throwable) {}
        if (prefs.getBoolean(Prefs.KEY_IBEACON, false)) {
            try {
                androidx.core.content.ContextCompat.startForegroundService(
                    context, android.content.Intent(context, BeaconService::class.java)
                )
            } catch (_: Throwable) {}
        }
        AppLog.add(context, "boot: rescheduled slow=${minutes}m state=$state")
    }
}

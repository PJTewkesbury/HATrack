package com.petert.hatrack

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity

class MotionReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Motion.BROADCAST_ACTION) return
        if (!ActivityTransitionResult.hasResult(intent)) return
        val result = ActivityTransitionResult.extractResult(intent) ?: return

        val prefs = Prefs.get(ctx)
        if (!prefs.getBoolean(Prefs.KEY_ENABLED, false)) return

        var changed = false
        var fireNow = false
        for (ev in result.transitionEvents) {
            val enter = ev.transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER
            when (ev.activityType) {
                DetectedActivity.STILL -> if (enter) {
                    prefs.edit().putString(Prefs.KEY_STATE, "still").apply(); changed = true
                }
                DetectedActivity.WALKING,
                DetectedActivity.RUNNING,
                DetectedActivity.IN_VEHICLE,
                DetectedActivity.ON_BICYCLE -> if (enter) {
                    prefs.edit().putString(Prefs.KEY_STATE, "moving").apply()
                    changed = true; fireNow = true
                }
            }
        }

        if (changed) {
            val slow = prefs.getInt(Prefs.KEY_INTERVAL, 60).toLong()
            val fast = prefs.getInt(Prefs.KEY_FAST_INTERVAL, 15).toLong()
            val state = prefs.getString(Prefs.KEY_STATE, "still")
            Scheduler.schedule(ctx, if (state == "moving") fast else slow)
            AppLog.add(ctx, "transition → $state")
        }
        if (fireNow) {
            WorkManager.getInstance(ctx).enqueue(OneTimeWorkRequestBuilder<LocationWorker>().build())
        }
    }
}

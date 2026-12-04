package com.petert.hatrack

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.DetectedActivity

/**
 * Register for OS-batched activity-transition broadcasts. Fires when the phone
 * starts / stops moving — much cheaper than polling GPS or running a sensor listener.
 */
object Motion {

    private const val ACTION = "com.petert.hatrack.ACTION_ACTIVITY_TRANSITION"
    private const val REQ_CODE = 7421

    private fun pendingIntent(ctx: Context): PendingIntent {
        val i = Intent(ACTION).setPackage(ctx.packageName)
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (android.os.Build.VERSION.SDK_INT >= 31) flags = flags or PendingIntent.FLAG_MUTABLE
        return PendingIntent.getBroadcast(ctx, REQ_CODE, i, flags)
    }

    @SuppressLint("MissingPermission")
    fun register(ctx: Context) {
        val transitions = listOf(
            tx(DetectedActivity.STILL, ActivityTransition.ACTIVITY_TRANSITION_ENTER),
            tx(DetectedActivity.STILL, ActivityTransition.ACTIVITY_TRANSITION_EXIT),
            tx(DetectedActivity.WALKING, ActivityTransition.ACTIVITY_TRANSITION_ENTER),
            tx(DetectedActivity.RUNNING, ActivityTransition.ACTIVITY_TRANSITION_ENTER),
            tx(DetectedActivity.IN_VEHICLE, ActivityTransition.ACTIVITY_TRANSITION_ENTER),
            tx(DetectedActivity.ON_BICYCLE, ActivityTransition.ACTIVITY_TRANSITION_ENTER),
        )
        val req = ActivityTransitionRequest(transitions)
        ActivityRecognition.getClient(ctx).requestActivityTransitionUpdates(req, pendingIntent(ctx))
    }

    @SuppressLint("MissingPermission")
    fun unregister(ctx: Context) {
        ActivityRecognition.getClient(ctx).removeActivityTransitionUpdates(pendingIntent(ctx))
    }

    private fun tx(activity: Int, type: Int) = ActivityTransition.Builder()
        .setActivityType(activity).setActivityTransition(type).build()

    const val BROADCAST_ACTION = ACTION
}

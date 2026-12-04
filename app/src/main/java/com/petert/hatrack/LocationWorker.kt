package com.petert.hatrack

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class LocationWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val prefs = Prefs.get(applicationContext)
        if (!prefs.getBoolean(Prefs.KEY_ENABLED, false)) return Result.success()
        val url = prefs.getString(Prefs.KEY_URL, null) ?: return Result.success()
        val device = prefs.getString(Prefs.KEY_DEVICE, "phone") ?: "phone"
        val pin = prefs.getString(Prefs.KEY_PINNED_CERT, "")
        if (!hasLocationPermission()) {
            AppLog.add(applicationContext, "no location permission")
            return Result.failure()
        }

        // One-time: register sensors with HA
        if (!prefs.getBoolean(Prefs.KEY_SENSORS_REGISTERED, false)) {
            var okAll = true
            for (body in Payload.registerSensors()) {
                val r = Http.post(url, body, pin)
                if (r.code !in 200..299) okAll = false
            }
            if (okAll) prefs.edit().putBoolean(Prefs.KEY_SENSORS_REGISTERED, true).apply()
        }

        val loc = currentLocation() ?: lastLocation()
        if (loc == null) {
            AppLog.add(applicationContext, "no fix available")
            return Result.retry()
        }

        val body = Payload.updateLocation(applicationContext, device, loc, zone = null)
        val sensorsBody = Payload.updateSensors(applicationContext)

        // Flush outbox FIFO first
        val queued = Outbox.drain(applicationContext)
        var requeued = 0
        for (q in queued) {
            val r = Http.post(url, q, pin)
            if (r.code !in 200..299) { Outbox.enqueue(applicationContext, q); requeued++ }
        }

        val locRes = Http.post(url, body, pin)
        val sensRes = Http.post(url, sensorsBody, pin)

        val locOk = locRes.code in 200..299
        if (!locOk) Outbox.enqueue(applicationContext, body)
        if (sensRes.code !in 200..299) Outbox.enqueue(applicationContext, sensorsBody)

        AppLog.add(
            applicationContext,
            "fix ±${loc.accuracy.toInt()}m → loc=${locRes.code} sens=${sensRes.code} queued=${Outbox.size(applicationContext)} requeued=$requeued"
        )
        return if (locOk) Result.success() else Result.retry()
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(): Location? = suspendCancellableCoroutine { cont ->
        val client = LocationServices.getFusedLocationProviderClient(applicationContext)
        val cts = CancellationTokenSource()
        cont.invokeOnCancellation { cts.cancel() }
        client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
            .addOnSuccessListener { cont.resume(it) }
            .addOnFailureListener { cont.resume(null) }
    }

    @SuppressLint("MissingPermission")
    private suspend fun lastLocation(): Location? = suspendCancellableCoroutine { cont ->
        val client = LocationServices.getFusedLocationProviderClient(applicationContext)
        client.lastLocation
            .addOnSuccessListener { loc ->
                val fresh = loc != null && (System.currentTimeMillis() - loc.time) < 10 * 60_000
                cont.resume(if (fresh) loc else null)
            }
            .addOnFailureListener { cont.resume(null) }
    }
}

package com.petert.hatrack

import android.content.Context

object Prefs {
    private const val FILE = "hatrack"

    const val KEY_URL = "url"
    const val KEY_DEVICE = "device"
    const val KEY_INTERVAL = "interval"            // slow heartbeat (minutes)
    const val KEY_FAST_INTERVAL = "fast_interval"  // interval while moving (minutes)
    const val KEY_ENABLED = "enabled"

    const val KEY_STATE = "motion_state"           // "still" | "moving"
    const val KEY_SENSORS_REGISTERED = "sensors_reg"
    const val KEY_PINNED_CERT = "pinned_cert_pem"  // raw PEM, empty = system trust
    const val KEY_IBEACON = "ibeacon_enabled"
    const val KEY_IBEACON_UUID = "ibeacon_uuid"
    const val KEY_IBEACON_MAJOR = "ibeacon_major"
    const val KEY_IBEACON_MINOR = "ibeacon_minor"

    fun get(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}

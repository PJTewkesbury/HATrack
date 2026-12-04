package com.petert.hatrack

import android.content.Context
import android.location.Location
import org.json.JSONArray
import org.json.JSONObject

/**
 * Builds payloads compatible with Home Assistant's mobile_app webhook.
 * See: https://developers.home-assistant.io/docs/api/native-app-integration/sending-data
 */
object Payload {

    fun updateLocation(ctx: Context, device: String, loc: Location, zone: String?): String {
        val sensors = Sensors.snapshot(ctx)
        val data = JSONObject()
            .put("gps", JSONArray().put(loc.latitude).put(loc.longitude))
            .put("gps_accuracy", loc.accuracy.toInt())
            .put("battery", sensors.batteryLevel)
            .put("speed", if (loc.hasSpeed()) loc.speed else 0)
            .put("altitude", if (loc.hasAltitude()) loc.altitude else 0)
            .put("course", if (loc.hasBearing()) loc.bearing else 0)
            .put("vertical_accuracy", if (loc.hasVerticalAccuracy()) loc.verticalAccuracyMeters.toInt() else 0)
            .put("location_name", zone ?: JSONObject.NULL)
            .put("device_id", device)
        return JSONObject().put("type", "update_location").put("data", data).toString()
    }

    fun registerSensors(): List<String> {
        return listOf(
            sensorRegister("battery_level", "Battery Level", "sensor",
                deviceClass = "battery", unit = "%", icon = "mdi:battery", stateClass = "measurement"),
            sensorRegister("battery_state", "Battery State", "sensor",
                deviceClass = null, unit = null, icon = "mdi:battery-heart-variant"),
            sensorRegister("is_charging", "Charging", "binary_sensor",
                deviceClass = "battery_charging", unit = null, icon = "mdi:power-plug"),
            sensorRegister("network_type", "Network Type", "sensor",
                deviceClass = null, unit = null, icon = "mdi:network"),
            sensorRegister("wifi_ssid", "Wi-Fi SSID", "sensor",
                deviceClass = null, unit = null, icon = "mdi:wifi"),
        )
    }

    private fun sensorRegister(
        uniqueId: String, name: String, type: String,
        deviceClass: String?, unit: String?, icon: String, stateClass: String? = null
    ): String {
        val data = JSONObject()
            .put("unique_id", uniqueId)
            .put("name", name)
            .put("type", type)
            .put("icon", icon)
            .put("state", JSONObject.NULL)
        deviceClass?.let { data.put("device_class", it) }
        unit?.let { data.put("unit_of_measurement", it) }
        stateClass?.let { data.put("state_class", it) }
        return JSONObject().put("type", "register_sensor").put("data", data).toString()
    }

    fun updateSensors(ctx: Context): String {
        val s = Sensors.snapshot(ctx)
        val arr = JSONArray()
            .put(state("battery_level", "sensor", s.batteryLevel, "mdi:battery"))
            .put(state("battery_state", "sensor", s.batteryState, "mdi:battery-heart-variant"))
            .put(state("is_charging", "binary_sensor", s.isCharging, "mdi:power-plug"))
            .put(state("network_type", "sensor", s.networkType, "mdi:network"))
            .put(state("wifi_ssid", "sensor", s.wifiSsid, "mdi:wifi"))
        return JSONObject().put("type", "update_sensor_states").put("data", arr).toString()
    }

    private fun state(uniqueId: String, type: String, value: Any?, icon: String): JSONObject {
        return JSONObject()
            .put("unique_id", uniqueId)
            .put("type", type)
            .put("state", value ?: JSONObject.NULL)
            .put("icon", icon)
    }
}

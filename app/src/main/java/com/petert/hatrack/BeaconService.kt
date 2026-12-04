package com.petert.hatrack

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.ParcelUuid
import androidx.core.app.NotificationCompat
import java.nio.ByteBuffer
import java.util.UUID

/** iBeacon frame advertiser. Runs as a foreground service only while advertising is on. */
class BeaconService : Service() {

    private var advertiser: BluetoothLeAdvertiser? = null
    private val callback = object : AdvertiseCallback() {
        override fun onStartFailure(errorCode: Int) {
            AppLog.add(this@BeaconService, "iBeacon start failure $errorCode")
            stopSelf()
        }
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            AppLog.add(this@BeaconService, "iBeacon advertising")
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIF_ID, buildNotification())
        val adapter = BluetoothAdapter.getDefaultAdapter()
        advertiser = adapter?.bluetoothLeAdvertiser
        if (advertiser == null) {
            AppLog.add(this, "no BLE advertiser"); stopSelf(); return START_NOT_STICKY
        }

        val prefs = Prefs.get(this)
        val uuidStr = prefs.getString(Prefs.KEY_IBEACON_UUID, DEFAULT_UUID) ?: DEFAULT_UUID
        val major = prefs.getInt(Prefs.KEY_IBEACON_MAJOR, 1)
        val minor = prefs.getInt(Prefs.KEY_IBEACON_MINOR, 1)
        val uuid = try { UUID.fromString(uuidStr) } catch (_: Throwable) { UUID.fromString(DEFAULT_UUID) }

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_POWER)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_LOW)
            .setConnectable(false)
            .build()

        val data = AdvertiseData.Builder()
            .addManufacturerData(APPLE_COMPANY_ID, iBeaconPayload(uuid, major, minor, txPower = -59))
            .build()

        advertiser?.startAdvertising(settings, data, callback)
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    override fun onDestroy() {
        try { advertiser?.stopAdvertising(callback) } catch (_: Throwable) {}
        super.onDestroy()
    }

    private fun iBeaconPayload(uuid: UUID, major: Int, minor: Int, txPower: Int): ByteArray {
        val buf = ByteBuffer.allocate(23)
        buf.put(0x02); buf.put(0x15)                 // iBeacon type+length
        buf.putLong(uuid.mostSignificantBits)
        buf.putLong(uuid.leastSignificantBits)
        buf.putShort(major.toShort())
        buf.putShort(minor.toShort())
        buf.put(txPower.toByte())
        return buf.array()
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL, "iBeacon", NotificationManager.IMPORTANCE_MIN)
            nm.createNotificationChannel(ch)
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("HATrack iBeacon")
            .setContentText("Advertising for HA presence")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    companion object {
        private const val CHANNEL = "hatrack_beacon"
        private const val NOTIF_ID = 42
        private const val APPLE_COMPANY_ID = 0x004C
        const val DEFAULT_UUID = "d0d3fa86-ca76-45ec-9bd9-6af4ff8f0c9d"
    }
}

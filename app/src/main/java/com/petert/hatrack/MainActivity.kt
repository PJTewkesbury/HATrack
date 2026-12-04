package com.petert.hatrack

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

class MainActivity : AppCompatActivity() {

    private val requestPerms = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* worker re-checks */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val urlInput = findViewById<EditText>(R.id.urlInput)
        val deviceInput = findViewById<EditText>(R.id.deviceInput)
        val intervalInput = findViewById<EditText>(R.id.intervalInput)
        val fastInput = findViewById<EditText>(R.id.fastInput)
        val certInput = findViewById<EditText>(R.id.certInput)
        val enabled = findViewById<CheckBox>(R.id.enabledCheck)
        val beacon = findViewById<CheckBox>(R.id.beaconCheck)
        val save = findViewById<Button>(R.id.saveBtn)
        val test = findViewById<Button>(R.id.testBtn)
        val battery = findViewById<Button>(R.id.batteryBtn)
        val qr = findViewById<Button>(R.id.qrBtn)
        val log = findViewById<Button>(R.id.logBtn)
        val status = findViewById<TextView>(R.id.statusText)
        val dozeNag = findViewById<TextView>(R.id.dozeNag)

        val prefs = Prefs.get(this)
        urlInput.setText(prefs.getString(Prefs.KEY_URL, ""))
        deviceInput.setText(prefs.getString(Prefs.KEY_DEVICE, Build.MODEL.lowercase().replace(' ', '_')))
        intervalInput.setText(prefs.getInt(Prefs.KEY_INTERVAL, 60).toString())
        fastInput.setText(prefs.getInt(Prefs.KEY_FAST_INTERVAL, 15).toString())
        certInput.setText(prefs.getString(Prefs.KEY_PINNED_CERT, ""))
        enabled.isChecked = prefs.getBoolean(Prefs.KEY_ENABLED, false)
        beacon.isChecked = prefs.getBoolean(Prefs.KEY_IBEACON, false)

        handleDeepLink(intent, urlInput, deviceInput, intervalInput, fastInput)

        save.setOnClickListener {
            val url = urlInput.text.toString().trim()
            val device = deviceInput.text.toString().trim().ifEmpty { "phone" }
            val slow = intervalInput.text.toString().toIntOrNull()?.coerceAtLeast(15) ?: 60
            val fast = fastInput.text.toString().toIntOrNull()?.coerceAtLeast(15) ?: 15
            val on = enabled.isChecked
            val cert = certInput.text.toString().trim()

            if (on && url.isEmpty()) {
                Toast.makeText(this, "Enter a webhook URL", Toast.LENGTH_SHORT).show(); return@setOnClickListener
            }

            prefs.edit()
                .putString(Prefs.KEY_URL, url)
                .putString(Prefs.KEY_DEVICE, device)
                .putInt(Prefs.KEY_INTERVAL, slow)
                .putInt(Prefs.KEY_FAST_INTERVAL, fast)
                .putString(Prefs.KEY_PINNED_CERT, cert)
                .putBoolean(Prefs.KEY_ENABLED, on)
                .putBoolean(Prefs.KEY_IBEACON, beacon.isChecked)
                .putBoolean(Prefs.KEY_SENSORS_REGISTERED, false) // re-register on next cycle
                .apply()

            if (on) {
                ensurePermissions()
                Scheduler.schedule(this, slow.toLong())
                Motion.register(this)
                AppLog.add(this, "saved; tracking enabled slow=${slow}m fast=${fast}m")
                status.text = "Scheduled: slow ${slow}m / moving ${fast}m"
            } else {
                Scheduler.cancel(this)
                Motion.unregister(this)
                AppLog.add(this, "tracking disabled")
                status.text = "Tracking disabled"
            }

            if (beacon.isChecked) {
                startBeacon()
            } else {
                stopService(Intent(this, BeaconService::class.java))
            }

            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
            refreshDozeNag(dozeNag)
        }

        test.setOnClickListener {
            ensurePermissions()
            WorkManager.getInstance(this).enqueue(OneTimeWorkRequestBuilder<LocationWorker>().build())
            status.text = "One-shot update queued"
        }

        battery.setOnClickListener { requestBatteryExemption(); refreshDozeNag(dozeNag) }

        qr.setOnClickListener { startActivity(Intent(this, QrShareActivity::class.java)) }

        log.setOnClickListener {
            val lines = AppLog.read(this)
            val text = if (lines.isEmpty()) "(empty)" else lines.joinToString("\n")
            AlertDialog.Builder(this)
                .setTitle("HATrack log")
                .setMessage(text)
                .setPositiveButton("Clear") { _, _ -> AppLog.clear(this) }
                .setNegativeButton("Close", null)
                .show()
        }

        refreshDozeNag(dozeNag)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    private fun handleDeepLink(
        intent: Intent?,
        urlInput: EditText, deviceInput: EditText,
        intervalInput: EditText, fastInput: EditText,
    ) {
        val data = intent?.data ?: return
        val parsed = QrConfig.parse(data) ?: return
        urlInput.setText(parsed.url)
        deviceInput.setText(parsed.device)
        intervalInput.setText(parsed.interval.toString())
        fastInput.setText(parsed.fast.toString())
        Toast.makeText(this, "Config imported — tap Save", Toast.LENGTH_LONG).show()
    }

    private fun startBeacon() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADVERTISE)
                != PackageManager.PERMISSION_GRANTED) needed += Manifest.permission.BLUETOOTH_ADVERTISE
        }
        if (needed.isNotEmpty()) { requestPerms.launch(needed.toTypedArray()); return }
        ContextCompat.startForegroundService(this, Intent(this, BeaconService::class.java))
    }

    private fun ensurePermissions() {
        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            perms += Manifest.permission.ACCESS_BACKGROUND_LOCATION
            perms += Manifest.permission.ACTIVITY_RECOGNITION
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) requestPerms.launch(missing.toTypedArray())
    }

    private fun refreshDozeNag(view: TextView) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) { view.visibility = android.view.View.GONE; return }
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val enabled = Prefs.get(this).getBoolean(Prefs.KEY_ENABLED, false)
        view.visibility = if (enabled && !pm.isIgnoringBatteryOptimizations(packageName))
            android.view.View.VISIBLE else android.view.View.GONE
    }

    @Suppress("BatteryLife")
    private fun requestBatteryExemption() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            Toast.makeText(this, "Already exempt", Toast.LENGTH_SHORT).show(); return
        }
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:$packageName"))
            )
        } catch (_: Throwable) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }
}

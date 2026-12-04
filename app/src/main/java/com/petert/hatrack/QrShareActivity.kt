package com.petert.hatrack

import android.os.Bundle
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class QrShareActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs.get(this)
        val url = prefs.getString(Prefs.KEY_URL, "") ?: ""
        val device = prefs.getString(Prefs.KEY_DEVICE, "phone") ?: "phone"
        val interval = prefs.getInt(Prefs.KEY_INTERVAL, 60)
        val fast = prefs.getInt(Prefs.KEY_FAST_INTERVAL, 15)

        val uri = QrConfig.buildUri(url, device, interval, fast).toString()
        val bmp = QrConfig.bitmap(uri, 720)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        val tv = TextView(this).apply {
            text = "Scan to configure another phone"
            textSize = 16f
        }
        val img = ImageView(this).apply { setImageBitmap(bmp) }
        val tv2 = TextView(this).apply {
            text = uri
            textSize = 11f
            setPadding(0, 24, 0, 0)
        }
        layout.addView(tv); layout.addView(img); layout.addView(tv2)
        setContentView(layout)
    }
}

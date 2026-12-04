package com.petert.hatrack

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrConfig {

    private const val SCHEME = "hatrack"
    private const val HOST = "configure"

    fun buildUri(url: String, device: String, interval: Int, fastInterval: Int): Uri {
        return Uri.Builder()
            .scheme(SCHEME).authority(HOST)
            .appendQueryParameter("url", url)
            .appendQueryParameter("device", device)
            .appendQueryParameter("interval", interval.toString())
            .appendQueryParameter("fast", fastInterval.toString())
            .build()
    }

    data class Parsed(val url: String, val device: String, val interval: Int, val fast: Int)

    fun parse(uri: Uri): Parsed? {
        if (uri.scheme != SCHEME || uri.host != HOST) return null
        val url = uri.getQueryParameter("url") ?: return null
        val device = uri.getQueryParameter("device") ?: return null
        val interval = uri.getQueryParameter("interval")?.toIntOrNull() ?: 60
        val fast = uri.getQueryParameter("fast")?.toIntOrNull() ?: 15
        return Parsed(url, device, interval, fast)
    }

    fun bitmap(contents: String, size: Int): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1
        )
        val matrix = QRCodeWriter().encode(contents, BarcodeFormat.QR_CODE, size, size, hints)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (x in 0 until size) for (y in 0 until size) {
            bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
        }
        return bmp
    }
}

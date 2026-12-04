package com.petert.hatrack

import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.security.cert.CertificateFactory
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory

object Http {

    data class Result(val code: Int, val body: String)

    fun post(urlStr: String, json: String, pinnedPem: String? = null): Result {
        val url = URL(urlStr)
        val conn = url.openConnection() as HttpURLConnection
        if (conn is HttpsURLConnection && !pinnedPem.isNullOrBlank()) {
            conn.sslSocketFactory = pinnedContext(pinnedPem).socketFactory
        }
        return try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("User-Agent", "HATrack/1.0")
            conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = try {
                (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() } ?: ""
            } catch (_: Throwable) { "" }
            Result(code, body)
        } catch (t: Throwable) {
            Result(-1, t.javaClass.simpleName + ": " + (t.message ?: ""))
        } finally {
            conn.disconnect()
        }
    }

    private fun pinnedContext(pem: String): SSLContext {
        val cf = CertificateFactory.getInstance("X.509")
        val certs = ByteArrayInputStream(pem.toByteArray(Charsets.UTF_8)).use { cf.generateCertificates(it) }
        val ks = KeyStore.getInstance(KeyStore.getDefaultType()).apply { load(null, null) }
        certs.forEachIndexed { i, cert -> ks.setCertificateEntry("pin$i", cert) }
        val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply { init(ks) }
        return SSLContext.getInstance("TLS").apply { init(null, tmf.trustManagers, null) }
    }
}

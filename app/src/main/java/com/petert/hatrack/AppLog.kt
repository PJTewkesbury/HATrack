package com.petert.hatrack

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AppLog {
    private const val FILE = "hatrack_log"
    private const val KEY = "lines"
    private const val MAX = 30
    private const val SEP = "\u0001"
    private val fmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)

    @Synchronized
    fun add(ctx: Context, msg: String) {
        val sp = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val existing = sp.getString(KEY, "")!!
        val line = "${fmt.format(Date())}  $msg"
        val all = (listOf(line) + existing.split(SEP).filter { it.isNotEmpty() }).take(MAX)
        sp.edit().putString(KEY, all.joinToString(SEP)).apply()
    }

    fun read(ctx: Context): List<String> {
        val raw = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "")!!
        return raw.split(SEP).filter { it.isNotEmpty() }
    }

    fun clear(ctx: Context) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }
}

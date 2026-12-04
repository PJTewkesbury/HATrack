package com.petert.hatrack

import android.content.Context

/** Tiny persistent queue of JSON bodies pending delivery. Dropped FIFO past cap. */
object Outbox {
    private const val FILE = "hatrack_outbox"
    private const val KEY = "q"
    private const val MAX = 50
    private const val SEP = "\u0001"

    @Synchronized
    fun enqueue(ctx: Context, body: String) {
        val sp = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val cur = sp.getString(KEY, "")!!.split(SEP).filter { it.isNotEmpty() }
        val next = (cur + body).takeLast(MAX)
        sp.edit().putString(KEY, next.joinToString(SEP)).apply()
    }

    @Synchronized
    fun drain(ctx: Context): List<String> {
        val sp = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val cur = sp.getString(KEY, "")!!.split(SEP).filter { it.isNotEmpty() }
        sp.edit().remove(KEY).apply()
        return cur
    }

    fun size(ctx: Context): Int {
        val raw = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "")!!
        return raw.split(SEP).count { it.isNotEmpty() }
    }
}

package com.aisuma.virtualspace.space

import android.util.Log

/** Jembatan ke libvsclock (hook jam). Hanya dipakai di proses app virtual. */
object VsNative {
    private val loaded: Boolean = try {
        System.loadLibrary("vsclock")
        true
    } catch (e: Throwable) {
        Log.w("VsNative", "libvsclock tidak termuat", e)
        false
    }

    fun applyClockOffset(offsetMs: Long): Boolean = loaded && setClockOffset(offsetMs)

    @JvmStatic
    private external fun setClockOffset(offsetMs: Long): Boolean
}

package dev.privater.nitterdroid.core.logging

import android.util.Log
import dev.privater.nitterdroid.settings.NitterDeviceSettings

private const val TAG = "NitterDroid"

/** ported from nitter: policy — never dump JSONL / raw tokens. */
object NitterLog {

    fun d(settings: NitterDeviceSettings, message: String) {
        if (settings.enableDebug) Log.d(TAG, message)
    }

    fun w(settings: NitterDeviceSettings, message: String, t: Throwable? = null) {
        if (settings.enableDebug) {
            if (t != null) Log.w(TAG, message, t) else Log.w(TAG, message)
        }
    }

    fun e(message: String, t: Throwable? = null) {
        if (t != null) Log.e(TAG, message, t) else Log.e(TAG, message)
    }

    fun redactSessionLineForLog(line: String): String =
        if (line.length <= 20) "***" else "*** len=${line.length}"
}

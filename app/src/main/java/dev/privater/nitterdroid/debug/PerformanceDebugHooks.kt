package dev.privater.nitterdroid.debug

import android.os.StrictMode
import dev.privater.nitterdroid.BuildConfig

/**
 * StrictMode in debug: rete sul thread corrente + leak VM.
 * Non abilitiamo detectDiskReads/Writes: Keystore / DataStore / security-crypto
 * producono DiskRead/WriteViolation legittime all’avvio (rumore in Logcat, poco azionabile).
 * Non chiamare in release.
 */
object PerformanceDebugHooks {
    fun installIfDebug() {
        if (!BuildConfig.DEBUG) return
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectNetwork()
                .penaltyLog()
                .build(),
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectLeakedSqlLiteObjects()
                .detectLeakedClosableObjects()
                .detectActivityLeaks()
                .penaltyLog()
                .build(),
        )
    }
}

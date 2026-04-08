package dev.privater.nitterdroid.onboarding

import android.os.Build

/** True se l\'app gira sull\'emulatore Android (10.0.2.2 = host ha senso). */
fun isAndroidEmulator(): Boolean {
    return Build.FINGERPRINT.startsWith("generic") ||
        Build.FINGERPRINT.startsWith("unknown") ||
        Build.MODEL.contains("google_sdk", ignoreCase = true) ||
        Build.MODEL.contains("Emulator", ignoreCase = true) ||
        Build.MODEL.contains("Android SDK built for x86", ignoreCase = true) ||
        Build.MANUFACTURER.contains("Genymotion", ignoreCase = true) ||
        Build.HARDWARE.contains("goldfish", ignoreCase = true) ||
        Build.HARDWARE.contains("ranchu", ignoreCase = true) ||
        Build.PRODUCT.contains("sdk_google", ignoreCase = true) ||
        Build.PRODUCT.contains("google_sdk", ignoreCase = true) ||
        Build.PRODUCT.contains("sdk", ignoreCase = true) ||
        Build.PRODUCT.contains("emulator", ignoreCase = true) ||
        Build.PRODUCT.contains("simulator", ignoreCase = true)
}

fun isEmulatorOnlyVerificationBase(base: String): Boolean =
    base.contains("10.0.2.2", ignoreCase = true)

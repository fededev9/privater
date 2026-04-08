import org.gradle.plugins.signing.Sign

plugins {
    id("com.android.application") version "9.1.0" apply false
    id("com.android.library") version "9.1.0" apply false
    id("com.android.legacy-kapt") version "9.1.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
}

// Modulo WireGuard: signing GPG non serve all'app e fallisce spesso su Windows senza gpg.
subprojects {
    if (path == ":wireguard-tunnel") {
        afterEvaluate {
            tasks.withType<Sign>().configureEach { enabled = false }
        }
    }
}

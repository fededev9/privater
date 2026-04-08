import org.gradle.api.Project
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
    id("com.android.legacy-kapt")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.privater.nitterdroid"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.privater.nitterdroid"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        val verificationMailboxApiBase = resolveVerificationMailboxApiBase(rootProject)
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
        buildConfigField(
            "String",
            "DEFAULT_VERIFICATION_MAILBOX_API_BASE",
            "\"$verificationMailboxApiBase\"",
        )
    }

    buildTypes {
        debug {
            buildConfigField("boolean", "SHOW_ADVANCED_SETTINGS", "true")
        }
        release {
            isMinifyEnabled = false
            buildConfigField("boolean", "SHOW_ADVANCED_SETTINGS", "false")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets {
        getByName("main") {
            assets.srcDir(File(layout.buildDirectory.get().asFile, "generatedWireGuardAssets"))
        }
    }
}

val wgAssetOutDir = File(layout.buildDirectory.get().asFile, "generatedWireGuardAssets")
val embedWireGuardConfig = tasks.register("embedWireGuardConfig") {
    outputs.dir(wgAssetOutDir)
    doLast {
        wgAssetOutDir.mkdirs()
        val text = resolveWireGuardEmbeddedContent(rootProject)
        File(wgAssetOutDir, "wireguard_embedded.conf").writeText(text, Charsets.UTF_8)
    }
}

afterEvaluate {
    tasks.matching { it.name.startsWith("merge") && it.name.endsWith("Assets") }.configureEach {
        dependsOn(embedWireGuardConfig)
    }
    // Gradle 9: lint legge gli asset generati; senza dependsOn ordine non deterministico.
    tasks.matching {
        it.name.contains("lintVital", ignoreCase = true) ||
            it.name.endsWith("LintVitalReportModel")
    }.configureEach {
        dependsOn(embedWireGuardConfig)
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

kapt {
    correctErrorTypes = true
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.02.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-process:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.navigation:navigation-compose:2.7.7")

    implementation("androidx.datastore:datastore-preferences:1.0.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // :wireguard-tunnel solo se incluso in settings (Linux/macOS di default; su Windows default → AAR Maven).
    // L'AAR 1.0.20230706 non è allineato 16 KB (Play / Android 15+). Usa una release recente da Central.
    if (rootProject.subprojects.any { it.path == ":wireguard-tunnel" }) {
        implementation(project(":wireguard-tunnel"))
    } else {
        implementation("com.wireguard.android:tunnel:1.0.20260102")
    }
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.browser:browser:1.8.0")

    val room = "2.8.4"
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    kapt("androidx.room:room-compiler:$room")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

/**
 * Priorità: variabile d'ambiente (CI) → local.properties (macchina / telefono fisico) → gradle.properties.
 * Così l'IP LAN del PC in `local.properties` sovrascrive il default emulatore in `gradle.properties`.
 * Vedi [README.md](../README.md) e [local.properties.example](../local.properties.example).
 */
fun resolveVerificationMailboxApiBase(root: Project): String {
    val fromEnv = System.getenv("VERIFICATION_MAILBOX_API_BASE")?.trim().orEmpty()
    if (fromEnv.isNotEmpty()) return fromEnv
    val localFile = root.file("local.properties")
    if (localFile.exists()) {
        val props = Properties()
        localFile.inputStream().use { props.load(it) }
        val fromLocal = props.getProperty("VERIFICATION_MAILBOX_API_BASE")?.trim().orEmpty()
        if (fromLocal.isNotEmpty()) return fromLocal
    }
    return (root.findProperty("VERIFICATION_MAILBOX_API_BASE") as String?)?.trim().orEmpty()
}

/**
 * Testo wg-quick incorporato in assets. Priorità:
 * env WIREGUARD_EMBEDDED_CONFIG_FILE → env WIREGUARD_EMBEDDED_CONFIG → wireguard.embedded.conf in root
 * → local.properties `wireguard.embedded.config` (path).
 */
fun resolveWireGuardEmbeddedContent(root: Project): String {
    val envPath = System.getenv("WIREGUARD_EMBEDDED_CONFIG_FILE")?.trim().orEmpty()
    if (envPath.isNotEmpty()) {
        val f = File(envPath)
        if (f.isFile) return f.readText(Charsets.UTF_8).trim()
    }
    val envInline = System.getenv("WIREGUARD_EMBEDDED_CONFIG")?.trim().orEmpty()
    if (envInline.isNotEmpty()) return envInline
    val rootFile = root.file("wireguard.embedded.conf")
    if (rootFile.exists()) return rootFile.readText(Charsets.UTF_8).trim()
    val localFile = root.file("local.properties")
    if (localFile.exists()) {
        val props = Properties()
        localFile.inputStream().use { props.load(it) }
        val p = props.getProperty("wireguard.embedded.config")?.trim().orEmpty()
        if (p.isNotEmpty()) {
            val abs = File(p)
            if (abs.isFile) return abs.readText(Charsets.UTF_8).trim()
            val rel = File(root.projectDir, p)
            if (rel.isFile) return rel.readText(Charsets.UTF_8).trim()
        }
    }
    return ""
}

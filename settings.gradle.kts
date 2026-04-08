import java.io.File
import java.util.Properties

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

val wireguardToml = rootDir.resolve("wireguard-android/gradle/libs.versions.toml")
val wireguardTunnelBuild = rootDir.resolve("wireguard-android/tunnel/build.gradle.kts")
val wireguardRoot = rootDir.resolve("wireguard-android")
val hasWireguardTunnel = wireguardToml.isFile && wireguardTunnelBuild.isFile

// WireGuard da sorgente: Makefile libwg-go e' Unix-only (uname, flock, ...) -> su Windows l'host non compila.
// Default: Windows -> AAR Maven; Linux/macOS -> :wireguard-tunnel se il repo c'e'.
// Forzare: gradle.properties o -Pnitterdroid.wireguard.useLocalSubmodule=true|false
val wireguardUseLocalProp = providers.gradleProperty("nitterdroid.wireguard.useLocalSubmodule").orNull?.trim()?.lowercase()
val isWindowsHost = System.getProperty("os.name").contains("windows", ignoreCase = true)
val useWireguardFromSource =
    when {
        !hasWireguardTunnel -> false
        wireguardUseLocalProp == "true" -> true
        wireguardUseLocalProp == "false" -> false
        isWindowsHost -> false
        else -> true
    }

if (hasWireguardTunnel && !useWireguardFromSource) {
    println(
        "WireGuard: uso AAR Maven (default su Windows). Per .so 16K da sorgente: " +
            "Linux/macOS oppure -Pnitterdroid.wireguard.useLocalSubmodule=true (host Unix / MSYS2 / WSL).",
    )
}

rootProject.name = "NitterDroid"
include(":app")

// Play / Android 15+: .so 16 KB page size. AAR Maven molto vecchi (es. 1.0.20230706) possono fallire il check Play.
// Checkout: git clone https://github.com/WireGuard/wireguard-android.git wireguard-android
// :wireguard-tunnel come sottoprogetto così l'app usa le .so ricompilate (includeBuild + substitution spesso non sostituisce l'AAR).
if (useWireguardFromSource) {
    fun File.isCompleteNdkInstall(): Boolean =
        isDirectory && resolve("source.properties").isFile

    fun resolveNdkDirForWireguard(sdkRoot: File, rootProps: Properties): File? {
        val explicit = rootProps.getProperty("ndk.dir")?.trim()?.takeIf { it.isNotEmpty() }?.let { File(it) }
        if (explicit != null && explicit.isCompleteNdkInstall()) {
            return explicit
        }
        if (explicit != null && explicit.exists()) {
            println(
                "WARNING: ndk.dir in local.properties non valido (${explicit.absolutePath}, manca source.properties). " +
                    "Si ignora e si cercano altre installazioni sotto Sdk/ndk/.",
            )
        }
        val ndkRoot = sdkRoot.resolve("ndk")
        if (!ndkRoot.isDirectory) {
            return null
        }
        val childDirs = ndkRoot.listFiles()?.filter { it.isDirectory }.orEmpty()
        val incomplete28 = childDirs.filter { it.name.startsWith("28.") && !it.isCompleteNdkInstall() }
        if (incomplete28.isNotEmpty()) {
            println(
                "WARNING: installazione NDK 28.x incompleta (tipico se il download è stato interrotto). " +
                    "Se la build fallisce con CXX1101, elimina:\n" +
                    incomplete28.joinToString("\n") { "  ${it.absolutePath}" } +
                    "\ne reinstalla da Android Studio (SDK Tools → NDK) oppure:\n" +
                    "  sdkmanager \"ndk;28.2.13676358\"",
            )
        }
        val valid = childDirs.filter { it.isCompleteNdkInstall() }
        val v28 = valid.filter { it.name.startsWith("28.") }.maxByOrNull { it.name }
        if (v28 != null) {
            return v28
        }
        val fallback = valid.maxByOrNull { it.name }
        if (fallback != null) {
            println(
                "WARNING: nessun NDK 28.x completo trovato; si usa ${fallback.name}. " +
                    "Per page size 16 KB installa NDK r28+ da SDK Manager.",
            )
        }
        return fallback
    }

    val rootLocal = rootDir.resolve("local.properties")
    val rootProps = Properties()
    if (rootLocal.isFile) {
        rootLocal.inputStream().use { rootProps.load(it) }
    }
    val sdkDir = rootProps.getProperty("sdk.dir")
        ?: System.getenv("ANDROID_HOME")
        ?: System.getenv("ANDROID_SDK_ROOT")
    if (sdkDir == null) {
        throw GradleException(
            "wireguard-android: SDK non trovato. Imposta sdk.dir in ${rootLocal.absolutePath} " +
                "oppure ANDROID_HOME (o ANDROID_SDK_ROOT).",
        )
    }
    val sdkRoot = File(sdkDir.replace('\\', '/'))
    val resolvedNdk = resolveNdkDirForWireguard(sdkRoot, rootProps)
    val ndkRootDir = sdkRoot.resolve("ndk")
    val incomplete28Only = ndkRootDir.listFiles()
        ?.filter { it.isDirectory && it.name.startsWith("28.") && !it.isCompleteNdkInstall() }
        .orEmpty()
    if (resolvedNdk == null && incomplete28Only.isNotEmpty()) {
        throw GradleException(
            "NDK 28.x incompleto (manca source.properties), nessun altro NDK utilizzabile:\n" +
                incomplete28Only.joinToString("\n") { "  ${it.absolutePath}" } +
                "\n\nElimina quelle cartelle e reinstalla: Android Studio → SDK Manager → SDK Tools → " +
                "NDK (Side by side), oppure da terminale:\n" +
                "  \"%LOCALAPPDATA%\\Android\\Sdk\\cmdline-tools\\latest\\bin\\sdkmanager.bat\" \"ndk;28.2.13676358\"",
        )
    }
    val wgLocal = wireguardRoot.resolve("local.properties")
    val lines = buildList {
        add("## Generato da NitterDroid/settings.gradle.kts — non committare nel submodule")
        add("sdk.dir=${sdkDir.replace('\\', '/')}")
        if (resolvedNdk != null) {
            add("ndk.dir=${resolvedNdk.absolutePath.replace('\\', '/')}")
        }
        rootProps.getProperty("cmake.dir")?.let { add("cmake.dir=${it.replace('\\', '/')}") }
    }
    wgLocal.writeText(lines.joinToString("\n", postfix = "\n"))

    include(":wireguard-tunnel")
    project(":wireguard-tunnel").projectDir = wireguardRoot.resolve("tunnel")
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
    if (useWireguardFromSource) {
        versionCatalogs {
            create("libs") {
                from(files(wireguardToml))
            }
        }
    }
}

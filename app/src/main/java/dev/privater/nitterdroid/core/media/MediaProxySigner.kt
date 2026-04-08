package dev.privater.nitterdroid.core.media

import android.util.Base64
import dev.privater.nitterdroid.settings.NitterDeviceSettings
import java.nio.charset.StandardCharsets
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

// ported from nitter:src (HMAC media URLs — simplified SHA-256)

object MediaProxySigner {

    fun signUrl(url: String, settings: NitterDeviceSettings): String {
        if (settings.hmacKey.isEmpty()) return ""
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(settings.hmacKey.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        val raw = mac.doFinal(url.toByteArray(StandardCharsets.UTF_8))
        return Base64.encodeToString(raw, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    fun verify(url: String, sigB64: String, settings: NitterDeviceSettings): Boolean {
        if (settings.hmacKey.isEmpty()) return false
        val expected = signUrl(url, settings)
        return expected.isNotEmpty() && expected == sigB64
    }

    fun proxiedMediaHref(originalUrl: String, settings: NitterDeviceSettings): String {
        if (!settings.proxyVideos || settings.hmacKey.isEmpty()) return originalUrl
        val sig = signUrl(originalUrl, settings)
        val enc = if (settings.base64Media) {
            Base64.encodeToString(originalUrl.toByteArray(StandardCharsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP)
        } else {
            java.net.URLEncoder.encode(originalUrl, StandardCharsets.UTF_8.name())
        }
        return "https://nitterdroid.local/__m?u=$enc&s=$sig"
    }
}

package dev.privater.nitterdroid.core.media

import android.net.Uri
import android.util.Base64
import android.webkit.WebResourceResponse
import dev.privater.nitterdroid.settings.NitterDeviceSettings
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/** Serves `/__m` media proxy URLs inside WebView. */
object MediaProxyResourceLoader {

    fun intercept(
        uri: Uri,
        settings: NitterDeviceSettings,
        client: OkHttpClient,
    ): WebResourceResponse? {
        if (uri.path != "/__m") return null
        val enc = uri.getQueryParameter("u") ?: return null
        val sig = uri.getQueryParameter("s") ?: return null
        val raw = try {
            if (settings.base64Media) {
                String(Base64.decode(enc, Base64.URL_SAFE or Base64.NO_WRAP), StandardCharsets.UTF_8)
            } else {
                URLDecoder.decode(enc, StandardCharsets.UTF_8.name())
            }
        } catch (_: Exception) {
            return null
        }
        if (!MediaProxySigner.verify(raw, sig, settings)) return null
        return try {
            val req = Request.Builder()
                .url(raw)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/142.0.0.0 Safari/537.36",
                )
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val type = resp.header("Content-Type")?.split(";")?.firstOrNull()?.trim() ?: "application/octet-stream"
                val stream = resp.body?.byteStream() ?: return null
                WebResourceResponse(type, null, stream)
            }
        } catch (_: Exception) {
            null
        }
    }
}

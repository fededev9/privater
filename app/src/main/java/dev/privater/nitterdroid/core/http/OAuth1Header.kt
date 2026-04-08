package dev.privater.nitterdroid.core.http

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

// ported from nitter:src/apiutils.nim (getOauthHeader)

object OAuth1Header {

    fun authorizationHeader(
        fullUrl: String,
        oauthToken: String,
        oauthTokenSecret: String,
    ): String {
        val encodedUrl = fullUrl.replace(",", "%2C").replace("+", "%20")
        val ts = (System.currentTimeMillis() / 1000).toString()
        val nonce = "0"
        val params = sortedMapOf(
            "oauth_consumer_key" to GraphConstants.CONSUMER_KEY,
            "oauth_nonce" to nonce,
            "oauth_signature_method" to "HMAC-SHA1",
            "oauth_timestamp" to ts,
            "oauth_token" to oauthToken,
            "oauth_version" to "1.0",
        )
        val paramStr = params.entries.joinToString("&") { (k, v) ->
            "${percentEnc(k)}=${percentEnc(v)}"
        }
        val base = "GET&${percentEnc(encodedUrl)}&${percentEnc(paramStr)}"
        val key = "${percentEnc(GraphConstants.CONSUMER_SECRET)}&${percentEnc(oauthTokenSecret)}"
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(key.toByteArray(StandardCharsets.UTF_8), "HmacSHA1"))
        val sig = Base64.getEncoder().encodeToString(mac.doFinal(base.toByteArray(StandardCharsets.UTF_8)))
        val sigEnc = percentEnc(sig)
        val headerParams = linkedMapOf(
            "oauth_consumer_key" to GraphConstants.CONSUMER_KEY,
            "oauth_nonce" to nonce,
            "oauth_signature" to sigEnc,
            "oauth_signature_method" to "HMAC-SHA1",
            "oauth_timestamp" to ts,
            "oauth_token" to oauthToken,
            "oauth_version" to "1.0",
        )
        return "OAuth " + headerParams.entries.joinToString(", ") { (k, v) ->
            "$k=\"${v.replace("\"", "\\\"")}\""
        }
    }

    private fun percentEnc(s: String): String =
        URLEncoder.encode(s, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
            .replace("*", "%2A")
            .replace("%7E", "~")
}

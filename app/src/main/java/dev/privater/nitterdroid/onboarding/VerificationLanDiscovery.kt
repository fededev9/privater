package dev.privater.nitterdroid.onboarding

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Trova il verification-server sulla stessa LAN: broadcast UDP, risposta JSON `{ "apiBase": "http://IP:PORT" }`.
 * Allineato a [verification-server/server.mjs] (porta discovery default 8788).
 */
object VerificationLanDiscovery {

    const val DEFAULT_DISCOVERY_PORT = 8788
    private const val MAGIC = "PRIVATER_V1\n"
    private const val RECV_TIMEOUT_MS = 4000

    suspend fun discoverApiBase(
        @Suppress("UNUSED_PARAMETER") context: Context,
        discoveryPort: Int = DEFAULT_DISCOVERY_PORT,
    ): String? =
        withContext(Dispatchers.IO) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket()
                socket.broadcast = true
                socket.soTimeout = RECV_TIMEOUT_MS
                val payload = MAGIC.toByteArray(Charsets.UTF_8)
                val bcast = InetAddress.getByName("255.255.255.255")
                socket.send(DatagramPacket(payload, payload.size, bcast, discoveryPort))
                val buf = ByteArray(4096)
                val recv = DatagramPacket(buf, buf.size)
                socket.receive(recv)
                val text = String(recv.data, 0, recv.length, Charsets.UTF_8).trim()
                val o = runCatching { JSONObject(text) }.getOrNull() ?: return@withContext null
                val base = o.optString("apiBase", "").trim().trimEnd('/')
                if (base.startsWith("http://", ignoreCase = true) || base.startsWith("https://", ignoreCase = true)) {
                    base
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            } finally {
                socket?.close()
            }
        }
}

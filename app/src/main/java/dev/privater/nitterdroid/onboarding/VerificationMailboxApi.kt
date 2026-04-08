package dev.privater.nitterdroid.onboarding

import android.content.Context
import dev.privater.nitterdroid.BuildConfig
import dev.privater.nitterdroid.R
import dev.privater.nitterdroid.settings.NitterDeviceSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale

data class MailboxCreated(
    val id: String,
    val email: String,
    val secret: String,
)

const val MAILBOX_ERROR_TAKEN = "MAILBOX_TAKEN"
const val MAILBOX_ERROR_INVALID_NAME = "MAILBOX_INVALID_NAME"

/** Normalizza il nome scelto dall\'utente per l\'alias (parte prima di @). */
fun sanitizeMailboxLocalPart(raw: String): String =
    raw.trim().lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9._-]"), "")
        .take(64)

class VerificationMailboxApi(
    private val client: OkHttpClient,
) {

    suspend fun createMailbox(baseUrl: String, localPart: String): Result<MailboxCreated> = withContext(Dispatchers.IO) {
        val sanitized = sanitizeMailboxLocalPart(localPart)
        if (sanitized.isEmpty()) {
            return@withContext Result.failure(IllegalStateException(MAILBOX_ERROR_INVALID_NAME))
        }
        val root = baseUrl.trimEnd('/')
        val payload = JSONObject().put("localPart", sanitized).toString()
        val req = Request.Builder()
            .url("$root/v1/mailboxes")
            .post(payload.toRequestBody(JSON))
            .build()
        runCatching {
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                when (resp.code) {
                    409 -> error(MAILBOX_ERROR_TAKEN)
                    else -> {
                        if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                        val o = JSONObject(body)
                        MailboxCreated(
                            id = o.getString("id"),
                            email = o.getString("email"),
                            secret = o.getString("secret"),
                        )
                    }
                }
            }
        }
    }

    suspend fun pollPending(baseUrl: String, mailboxId: String, secret: String): Result<String?> =
        withContext(Dispatchers.IO) {
            val root = baseUrl.trimEnd('/')
            val req = Request.Builder()
                .url("$root/v1/mailboxes/$mailboxId/pending")
                .header("X-Mailbox-Secret", secret)
                .get()
                .build()
            runCatching {
                client.newCall(req).execute().use { resp ->
                    if (resp.code == 204) return@runCatching null
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                    val o = JSONObject(body)
                    o.optString("verifyUrl", "").takeIf { it.isNotBlank() }
                }
            }
        }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }
}

/** Solo build + `default_verification_mailbox_api_base_url` (nessun valore salvato in DataStore). */
fun defaultVerificationMailboxBaseFromBuildOrResources(context: Context): String {
    val fromBuild = BuildConfig.DEFAULT_VERIFICATION_MAILBOX_API_BASE.trim()
    if (fromBuild.isNotEmpty()) return fromBuild
    return context.getString(R.string.default_verification_mailbox_api_base_url).trim()
}

/** DataStore, altrimenti stesso fallback della build/resources. */
fun resolveVerificationMailboxBaseUrl(context: Context, settings: NitterDeviceSettings): String {
    val stored = settings.verificationApiBaseUrl.trim()
    if (stored.isNotEmpty()) return stored
    return defaultVerificationMailboxBaseFromBuildOrResources(context)
}

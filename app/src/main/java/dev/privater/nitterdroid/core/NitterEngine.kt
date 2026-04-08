package dev.privater.nitterdroid.core

import dev.privater.nitterdroid.core.render.HtmlRenderer
import dev.privater.nitterdroid.settings.NitterDeviceSettings

/**
 * In-process counterpart to Nitter's Nim server.
 * [pathOrUrl]: path like `/user` or full `https://nitterdroid.local/user`.
 */
interface NitterEngine {
    /**
     * @param timelineCursor cursore Graph per la pagina successiva (solo con [previousHtmlForAppend]).
     * @param previousHtmlForAppend HTML della pagina già mostrata; il motore concatena i tweet prima del marker di paginazione.
     */
    suspend fun render(
        pathOrUrl: String,
        settings: NitterDeviceSettings,
        sessionsJsonl: String,
        preferredSessionUsername: String? = null,
        timelineCursor: String? = null,
        previousHtmlForAppend: String? = null,
    ): Result<RenderOutput>

    /** Null se RSS disattivato o percorso non RSS. */
    suspend fun renderRss(
        pathOrUrl: String,
        settings: NitterDeviceSettings,
        sessionsJsonl: String,
        preferredSessionUsername: String? = null,
    ): Result<String>?
}

class StubNitterEngine : NitterEngine {
    override suspend fun render(
        pathOrUrl: String,
        settings: NitterDeviceSettings,
        sessionsJsonl: String,
        preferredSessionUsername: String?,
        timelineCursor: String?,
        previousHtmlForAppend: String?,
    ): Result<RenderOutput> {
        val hasSessions = sessionsJsonl.lines().any { it.isNotBlank() }
        val body = buildString {
            append("<p><strong>StubNitterEngine</strong> — collega DefaultNitterEngine in NitterDroidApp.</p>")
            append("<p>Percorso: <code>")
            append(pathOrUrl.take(200))
            append("</code></p>")
            append("<p>Sessioni: ")
            append(if (hasSessions) "OK" else "mancanti")
            append("</p>")
        }
        val html = HtmlRenderer.pageShell(settings.title, body, settings)
        return Result.success(RenderOutput(html, null))
    }

    override suspend fun renderRss(
        pathOrUrl: String,
        settings: NitterDeviceSettings,
        sessionsJsonl: String,
        preferredSessionUsername: String?,
    ): Result<String>? = null
}

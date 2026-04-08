package dev.privater.nitterdroid.core

/** Risultato di [NitterEngine.render]: HTML e cursore per "carica altro" (timeline Graph). */
data class RenderOutput(
    val html: String,
    val nextTimelineCursor: String? = null,
)

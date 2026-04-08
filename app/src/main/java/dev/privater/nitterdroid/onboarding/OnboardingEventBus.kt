package dev.privater.nitterdroid.onboarding

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Link di verifica (polling API o FCM) → WebView onboarding. */
object OnboardingEventBus {

    private val _verificationLinks = MutableSharedFlow<String>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val verificationLinks: SharedFlow<String> = _verificationLinks.asSharedFlow()

    fun tryEmitVerificationLink(url: String): Boolean = _verificationLinks.tryEmit(url)
}

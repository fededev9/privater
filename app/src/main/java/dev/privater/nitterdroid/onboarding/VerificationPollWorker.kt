package dev.privater.nitterdroid.onboarding

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.privater.nitterdroid.NitterDroidApp
import dev.privater.nitterdroid.onboarding.resolveVerificationMailboxBaseUrl
import kotlinx.coroutines.flow.first

class VerificationPollWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext.applicationContext as? NitterDroidApp ?: return Result.success()
        val s = app.settingsRepository.settings.first()
        val base = resolveVerificationMailboxBaseUrl(applicationContext, s).trim()
        val id = s.verificationMailboxId.trim()
        val secret = s.verificationMailboxSecret.trim()
        if (base.isEmpty() || id.isEmpty() || secret.isEmpty()) return Result.success()
        if (s.xOnboardingCompleted) return Result.success()

        val api = VerificationMailboxApi(app.verificationMailboxHttpClient)
        val url = api.pollPending(base, id, secret).getOrElse { return Result.retry() }
        if (!url.isNullOrBlank()) {
            OnboardingEventBus.tryEmitVerificationLink(url)
        }
        return Result.success()
    }
}

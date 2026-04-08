package dev.privater.nitterdroid.onboarding

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object VerificationWorkScheduler {

    private const val UNIQUE = "nitterdroid_verification_poll"
    private const val UNIQUE_ONCE = "nitterdroid_verification_poll_once"

    fun schedule(context: Context) {
        val req = PeriodicWorkRequestBuilder<VerificationPollWorker>(15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE,
            ExistingPeriodicWorkPolicy.UPDATE,
            req,
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE)
    }

    /**
     * Ritardo iniziale: evita che poll ripetuti e scrittura DataStore coincidano nello stesso secondo
     * (LMK su dispositivi con poca RAM / swap basso).
     */
    fun runOnce(context: Context, initialDelaySeconds: Long = 3L) {
        val once = androidx.work.OneTimeWorkRequestBuilder<VerificationPollWorker>()
            .setInitialDelay(initialDelaySeconds, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_ONCE,
            ExistingWorkPolicy.KEEP,
            once,
        )
    }
}

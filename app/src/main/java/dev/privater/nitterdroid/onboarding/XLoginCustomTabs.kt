package dev.privater.nitterdroid.onboarding

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent

/**
 * Apre il login X in un Custom Tab (Chromium condiviso col sistema, meno RSS in-app del WebView embedded).
 * I cookie restano nel profilo browser: per sessione in-app serve ancora il WebView nell'onboarding.
 */
object XLoginCustomTabs {
    private const val LOGIN_URL = "https://x.com/i/flow/login"

    fun openLoginFlow(context: Context) {
        val params = CustomTabColorSchemeParams.Builder().build()
        val intent = CustomTabsIntent.Builder()
            .setDefaultColorSchemeParams(params)
            .setShowTitle(true)
            .build()
        intent.launchUrl(context, Uri.parse(LOGIN_URL))
    }
}

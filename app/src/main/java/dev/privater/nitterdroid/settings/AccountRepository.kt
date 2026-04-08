package dev.privater.nitterdroid.settings

import dev.privater.nitterdroid.core.session.SessionJsonlMerger
import dev.privater.nitterdroid.core.session.SessionJsonlParser
import dev.privater.nitterdroid.core.session.SessionKind
import dev.privater.nitterdroid.core.session.SessionUsername
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

data class AccountSummary(
    val screenName: String,
    val kind: SessionKind,
    val id: Long,
    val hasUsername: Boolean,
) {
    val displayLabel: String
        get() = if (hasUsername) "@$screenName" else "Account sconosciuto (id=$id)"
}

class AccountRepository(
    private val secureSessionStore: SecureSessionStore,
    private val settingsRepository: SettingsRepository,
) {

    val activeAccountScreenName: Flow<String> =
        settingsRepository.settings.map { it.activeAccountScreenName.trim().removePrefix("@") }

    val accounts: Flow<List<AccountSummary>> = combine(
        secureSessionStore.sessionsJsonlFlow,
        settingsRepository.settings,
    ) { jsonl, _ ->
        accountsFromJsonl(jsonl)
    }

    suspend fun setActiveAccount(screen: String) {
        val n = screen.trim().removePrefix("@")
        settingsRepository.update { it.copy(activeAccountScreenName = n) }
    }

    suspend fun removeAccount(screen: String) {
        val cur = secureSessionStore.getSessionsJsonl()
        val next = SessionJsonlMerger.removeLinesForUsername(cur, screen)
        secureSessionStore.setSessionsJsonl(next)
        val removedNorm = SessionUsername.normalize(screen)
        settingsRepository.update { s ->
            val activeNorm = SessionUsername.normalize(s.activeAccountScreenName)
            val wasActive = removedNorm != null && activeNorm == removedNorm
            val remaining = accountsFromJsonl(next).filter { it.hasUsername }
            when {
                wasActive && remaining.isNotEmpty() ->
                    s.copy(activeAccountScreenName = remaining.first().screenName)
                wasActive && remaining.isEmpty() ->
                    s.copy(
                        activeAccountScreenName = "",
                        primaryScreenName = "",
                        xOnboardingCompleted = false,
                    )
                else -> s
            }
        }
    }

    companion object {
        fun accountsFromJsonl(jsonl: String): List<AccountSummary> =
            SessionJsonlParser.parseAll(jsonl)
                .map { s ->
                    val name = s.username.trim().removePrefix("@")
                    AccountSummary(
                        screenName = name,
                        kind = s.kind,
                        id = s.id,
                        hasUsername = name.isNotEmpty(),
                    )
                }
                .distinctBy { SessionUsername.normalize(it.screenName) ?: "id:${it.id}" }
    }
}

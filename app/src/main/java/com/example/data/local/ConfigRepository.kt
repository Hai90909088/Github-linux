package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.crypto.TokenCryptoManager
import com.example.data.model.ConnectionConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tailDeskDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "taildesk_config"
)

class ConfigRepository(
    private val context: Context,
    private val cryptoManager: TokenCryptoManager = TokenCryptoManager()
) {
    val configFlow: Flow<ConnectionConfig> = context.tailDeskDataStore.data.map { prefs ->
        val encryptedToken = prefs[KEY_ENCRYPTED_TOKEN].orEmpty()
        ConnectionConfig(
            repoOwner = prefs[KEY_REPO_OWNER].orEmpty(),
            repoName = prefs[KEY_REPO_NAME].orEmpty(),
            workflowFile = prefs[KEY_WORKFLOW_FILE] ?: ConnectionConfig.DEFAULT_WORKFLOW_FILE,
            branch = prefs[KEY_BRANCH] ?: ConnectionConfig.DEFAULT_BRANCH,
            tailscaleUrl = prefs[KEY_TAILSCALE_URL] ?: ConnectionConfig.DEFAULT_TAILSCALE_URL,
            sessionLimitMinutes = prefs[KEY_SESSION_LIMIT_MINUTES]
                ?: ConnectionConfig.DEFAULT_SESSION_LIMIT_MINUTES,
            expiryAlertEnabled = prefs[KEY_EXPIRY_ALERT_ENABLED] ?: true,
            githubToken = cryptoManager.decrypt(encryptedToken)
        )
    }

    suspend fun saveConfig(config: ConnectionConfig) {
        val encrypted = cryptoManager.encrypt(config.githubToken.trim())
        context.tailDeskDataStore.edit { prefs ->
            prefs[KEY_REPO_OWNER] = config.repoOwner.trim()
            prefs[KEY_REPO_NAME] = config.repoName.trim()
            prefs[KEY_WORKFLOW_FILE] = config.workflowFile.trim()
            prefs[KEY_BRANCH] = config.branch.trim()
            prefs[KEY_TAILSCALE_URL] = config.tailscaleUrl.trim()
            prefs[KEY_SESSION_LIMIT_MINUTES] = config.sessionLimitMinutes.coerceIn(30, 360)
            prefs[KEY_EXPIRY_ALERT_ENABLED] = config.expiryAlertEnabled
            prefs[KEY_ENCRYPTED_TOKEN] = encrypted
        }
    }

    suspend fun updateExpiryAlert(enabled: Boolean) {
        context.tailDeskDataStore.edit { prefs ->
            prefs[KEY_EXPIRY_ALERT_ENABLED] = enabled
        }
    }

    companion object {
        private val KEY_REPO_OWNER = stringPreferencesKey("repo_owner")
        private val KEY_REPO_NAME = stringPreferencesKey("repo_name")
        private val KEY_WORKFLOW_FILE = stringPreferencesKey("workflow_file")
        private val KEY_BRANCH = stringPreferencesKey("branch")
        private val KEY_TAILSCALE_URL = stringPreferencesKey("tailscale_url")
        private val KEY_SESSION_LIMIT_MINUTES = intPreferencesKey("session_limit_minutes")
        private val KEY_EXPIRY_ALERT_ENABLED = booleanPreferencesKey("expiry_alert_enabled")
        private val KEY_ENCRYPTED_TOKEN = stringPreferencesKey("encrypted_github_token")
    }
}

package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "tractor_bondhu_prefs")

data class StoredSession(
    val accessToken: String = "",
    val refreshToken: String = "",
    val userId: String = "",
    val portalRole: String = "driver"
)

class SessionStore(private val context: Context) {

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val USER_ID = stringPreferencesKey("user_id")
        val PORTAL_ROLE = stringPreferencesKey("portal_role")
        val RATE_PER_BIGHA = doublePreferencesKey("rate_per_bigha")
    }

    suspend fun getSession(): StoredSession {
        return context.dataStore.data.map { prefs ->
            StoredSession(
                accessToken = prefs[Keys.ACCESS_TOKEN] ?: "",
                refreshToken = prefs[Keys.REFRESH_TOKEN] ?: "",
                userId = prefs[Keys.USER_ID] ?: "",
                portalRole = prefs[Keys.PORTAL_ROLE] ?: "driver"
            )
        }.first()
    }

    suspend fun saveSession(
        accessToken: String,
        refreshToken: String,
        userId: String,
        portalRole: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessToken
            prefs[Keys.REFRESH_TOKEN] = refreshToken
            prefs[Keys.USER_ID] = userId
            prefs[Keys.PORTAL_ROLE] = portalRole
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs.remove(Keys.USER_ID)
        }
    }

    suspend fun getRatePerBigha(userId: String): Double {
        if (userId.isBlank()) return 500.0
        val key = doublePreferencesKey("rate_per_bigha_$userId")
        return context.dataStore.data.map { prefs ->
            prefs[key] ?: 500.0
        }.first()
    }

    suspend fun saveRatePerBigha(userId: String, rate: Double) {
        if (userId.isBlank()) return
        val key = doublePreferencesKey("rate_per_bigha_$userId")
        context.dataStore.edit { prefs ->
            prefs[key] = rate
        }
    }
}

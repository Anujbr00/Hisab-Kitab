package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.hisabDataStore: DataStore<Preferences> by preferencesDataStore(name = "hisabkitab_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val USERNAME = stringPreferencesKey("username")
        val SIGNED_IN_EMAIL = stringPreferencesKey("signed_in_email")
        val UPI_ID = stringPreferencesKey("upi_id")
        val HIDE_AMOUNTS = booleanPreferencesKey("hide_amounts")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val MONTH_START_DAY = intPreferencesKey("month_start_day")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SIMPLIFY_DEBTS = booleanPreferencesKey("simplify_debts")
        val AVATAR_PRESET = stringPreferencesKey("avatar_preset")
        val AVATAR_PHOTO_PATH = stringPreferencesKey("avatar_photo_path")
    }

    val prefsFlow: Flow<UserPrefs> = context.hisabDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs ->
            val themeName = prefs[Keys.THEME_MODE] ?: AppThemeMode.DARK.name
            val themeMode = AppThemeMode.entries.firstOrNull { it.name == themeName } ?: AppThemeMode.DARK
            UserPrefs(
                username = prefs[Keys.USERNAME] ?: "Anuj",
                signedInEmail = prefs[Keys.SIGNED_IN_EMAIL] ?: "",
                upiId = prefs[Keys.UPI_ID] ?: "",
                avatarPreset = normalizeAvatarPreset(prefs[Keys.AVATAR_PRESET] ?: "male_01"),
                avatarPhotoPath = prefs[Keys.AVATAR_PHOTO_PATH] ?: "",
                hideAmounts = prefs[Keys.HIDE_AMOUNTS] ?: false,
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                monthStartDay = (prefs[Keys.MONTH_START_DAY] ?: 1).coerceIn(1, 28),
                themeMode = themeMode,
                simplifyDebts = prefs[Keys.SIMPLIFY_DEBTS] ?: true
            )
        }

    suspend fun setUsername(name: String) {
        context.hisabDataStore.edit { it[Keys.USERNAME] = name.trim().ifEmpty { "Anuj" } }
    }

    suspend fun setUpiId(upiId: String) {
        context.hisabDataStore.edit { it[Keys.UPI_ID] = upiId.trim() }
    }

    suspend fun setHideAmounts(hide: Boolean) {
        context.hisabDataStore.edit { it[Keys.HIDE_AMOUNTS] = hide }
    }

    suspend fun setReducedMotion(reduced: Boolean) {
        context.hisabDataStore.edit { it[Keys.REDUCED_MOTION] = reduced }
    }

    suspend fun setMonthStartDay(day: Int) {
        context.hisabDataStore.edit { it[Keys.MONTH_START_DAY] = day.coerceIn(1, 28) }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.hisabDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setSimplifyDebts(simplify: Boolean) {
        context.hisabDataStore.edit { it[Keys.SIMPLIFY_DEBTS] = simplify }
    }

    suspend fun setAvatar(preset: String, photoPath: String) {
        context.hisabDataStore.edit {
            it[Keys.AVATAR_PRESET] = preset
            it[Keys.AVATAR_PHOTO_PATH] = photoPath
        }
    }

    suspend fun setSignedInSession(email: String, displayName: String) {
        context.hisabDataStore.edit {
            it[Keys.SIGNED_IN_EMAIL] = email.trim().lowercase()
            if (displayName.isNotBlank()) it[Keys.USERNAME] = displayName.trim()
        }
    }

    suspend fun clearSignedInSession() {
        context.hisabDataStore.edit {
            it[Keys.SIGNED_IN_EMAIL] = ""
        }
    }

    suspend fun restorePrefsFromBackup(backupPrefs: BackupPrefs) {
        context.hisabDataStore.edit {
            it[Keys.USERNAME] = backupPrefs.username.trim().ifEmpty { "Anuj" }
            it[Keys.UPI_ID] = backupPrefs.upiId.trim()
            it[Keys.AVATAR_PRESET] = normalizeAvatarPreset(backupPrefs.avatarPreset)
            it[Keys.HIDE_AMOUNTS] = backupPrefs.hideAmounts
            it[Keys.REDUCED_MOTION] = backupPrefs.reducedMotion
            it[Keys.MONTH_START_DAY] = backupPrefs.monthStartDay.coerceIn(1, 28)
            it[Keys.THEME_MODE] = backupPrefs.themeMode.name
            it[Keys.SIMPLIFY_DEBTS] = backupPrefs.simplifyDebts
        }
    }

    suspend fun resetPrefs() {
        context.hisabDataStore.edit {
            it[Keys.USERNAME] = "Anuj"
            it[Keys.UPI_ID] = ""
            it[Keys.AVATAR_PRESET] = "male_01"
            it[Keys.AVATAR_PHOTO_PATH] = ""
            it[Keys.HIDE_AMOUNTS] = false
            it[Keys.REDUCED_MOTION] = false
            it[Keys.MONTH_START_DAY] = 1
            it[Keys.THEME_MODE] = AppThemeMode.DARK.name
            it[Keys.SIMPLIFY_DEBTS] = true
        }
    }
}

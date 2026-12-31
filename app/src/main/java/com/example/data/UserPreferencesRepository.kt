package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.hisabDataStore: DataStore<Preferences> by preferencesDataStore(name = "hisabkitab_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val USERNAME = stringPreferencesKey("username")
        val ACCOUNT = stringPreferencesKey("cloud_user_id")
        val PUBLIC_ID = stringPreferencesKey("public_id")
        val TOKEN = stringPreferencesKey("account_token")
        val SIGNED_IN_EMAIL = stringPreferencesKey("signed_in_email")
        val UPI_ID = stringPreferencesKey("upi_id")
        val HIDE_AMOUNTS = booleanPreferencesKey("hide_amounts")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val MONTH_START_DAY = intPreferencesKey("month_start_day")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SIMPLIFY_DEBTS = booleanPreferencesKey("simplify_debts")
        val AVATAR_PRESET = stringPreferencesKey("avatar_preset")
        val AVATAR_PHOTO_PATH = stringPreferencesKey("avatar_photo_path")
        val AVATAR_URL = stringPreferencesKey("avatar_url")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_BIOMETRIC = booleanPreferencesKey("app_lock_biometric")
        val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        val APP_LOCK_PIN_SALT = stringPreferencesKey("app_lock_pin_salt")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val AUTO_BILL_REMINDERS = booleanPreferencesKey("auto_bill_reminders")
        val APP_CURRENCY = stringPreferencesKey("app_currency")
        val NOTIFICATION_PERMISSION_ASKED = booleanPreferencesKey("notification_permission_asked")
        val PUSH_TOPIC_URL = stringPreferencesKey("push_topic_url")
        val DISMISSED_NOTIFICATION_IDS = stringSetPreferencesKey("dismissed_notification_ids")
    }

    private fun profileKey(prefs: Preferences, key: Preferences.Key<String>): Preferences.Key<String> {
        val account = prefs[Keys.ACCOUNT] ?: return key
        return stringPreferencesKey(account + "_" + key.name)
    }

    private fun profileSetKey(prefs: Preferences, key: Preferences.Key<Set<String>>): Preferences.Key<Set<String>> {
        val account = prefs[Keys.ACCOUNT] ?: return key
        return stringSetPreferencesKey(account + "_" + key.name)
    }

    val accountFlow: Flow<String> = context.hisabDataStore.data.map {
        if (it[Keys.TOKEN].isNullOrEmpty()) "" else it[Keys.ACCOUNT].orEmpty()
    }

    suspend fun tokenFor(account: String): String? {
        val session = context.hisabDataStore.data.first()
        return session[Keys.TOKEN]?.takeIf { session[Keys.ACCOUNT] == account && account.isNotEmpty() }
    }

    val prefsFlow: Flow<UserPrefs> = context.hisabDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs ->
            val themeName = prefs[Keys.THEME_MODE] ?: AppThemeMode.AUTO.name
            val themeMode = AppThemeMode.entries.firstOrNull { it.name == themeName } ?: AppThemeMode.AUTO
            val langCode = prefs[Keys.APP_LANGUAGE] ?: AppLanguage.ENGLISH.code
            val appLanguage = AppLanguage.entries.firstOrNull { it.code == langCode } ?: AppLanguage.ENGLISH
            val currCode = prefs[Keys.APP_CURRENCY] ?: AppCurrency.INR.code
            val appCurrency = AppCurrency.entries.firstOrNull { it.code == currCode } ?: AppCurrency.INR
            UserPrefs(
                username = prefs[profileKey(prefs, Keys.USERNAME)] ?: "You",
                signedInEmail = if (prefs[Keys.TOKEN].isNullOrEmpty()) "" else prefs[Keys.SIGNED_IN_EMAIL].orEmpty(),
                publicId = if (prefs[Keys.TOKEN].isNullOrEmpty()) "" else prefs[profileKey(prefs, Keys.PUBLIC_ID)].orEmpty(),
                upiId = prefs[profileKey(prefs, Keys.UPI_ID)] ?: "",
                avatarPreset = normalizeAvatarPreset(prefs[profileKey(prefs, Keys.AVATAR_PRESET)] ?: "male_01"),
                avatarPhotoPath = prefs[profileKey(prefs, Keys.AVATAR_PHOTO_PATH)] ?: "",
                avatarUrl = if (prefs[Keys.TOKEN].isNullOrEmpty()) "" else prefs[profileKey(prefs, Keys.AVATAR_URL)].orEmpty(),
                hideAmounts = prefs[Keys.HIDE_AMOUNTS] ?: false,
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                monthStartDay = (prefs[Keys.MONTH_START_DAY] ?: 1).coerceIn(1, 28),
                themeMode = themeMode,
                simplifyDebts = prefs[Keys.SIMPLIFY_DEBTS] ?: true,
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
                appLockBiometric = prefs[Keys.APP_LOCK_BIOMETRIC] ?: false,
                appLockPinHash = prefs[Keys.APP_LOCK_PIN_HASH] ?: "",
                appLockPinSalt = prefs[Keys.APP_LOCK_PIN_SALT] ?: "",
                appLanguage = appLanguage,
                autoBillReminders = prefs[Keys.AUTO_BILL_REMINDERS] ?: false,
                currency = appCurrency,
                notificationPermissionAsked = prefs[Keys.NOTIFICATION_PERMISSION_ASKED] ?: false,
                pushTopicUrl = if (prefs[Keys.TOKEN].isNullOrEmpty()) "" else prefs[profileKey(prefs, Keys.PUSH_TOPIC_URL)].orEmpty(),
                dismissedNotificationIds = prefs[profileSetKey(prefs, Keys.DISMISSED_NOTIFICATION_IDS)] ?: emptySet()
            )
        }

    suspend fun setUsername(name: String) {
        context.hisabDataStore.edit { it[profileKey(it, Keys.USERNAME)] = name.trim().ifEmpty { "You" } }
    }

    suspend fun setUpiId(upiId: String) {
        context.hisabDataStore.edit { it[profileKey(it, Keys.UPI_ID)] = upiId.trim() }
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
            it[profileKey(it, Keys.AVATAR_PRESET)] = preset
            it[profileKey(it, Keys.AVATAR_PHOTO_PATH)] = photoPath
            if (photoPath.isBlank()) {
                it.remove(profileKey(it, Keys.AVATAR_URL))
            }
        }
    }

    suspend fun setAvatarUrl(url: String) {
        context.hisabDataStore.edit {
            val key = profileKey(it, Keys.AVATAR_URL)
            if (url.isBlank()) it.remove(key) else it[key] = url.trim()
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.hisabDataStore.edit {
            it[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun enableAppLockWithPin(pin: String, enableBiometric: Boolean) {
        val salt = AppLockSecurity.generateSalt()
        val hash = AppLockSecurity.hashPin(pin, salt)
        context.hisabDataStore.edit {
            it[Keys.APP_LOCK_ENABLED] = true
            it[Keys.APP_LOCK_BIOMETRIC] = enableBiometric
            it[Keys.APP_LOCK_PIN_HASH] = hash
            it[Keys.APP_LOCK_PIN_SALT] = salt
        }
    }

    suspend fun updateAppLockPin(pin: String) {
        val salt = AppLockSecurity.generateSalt()
        val hash = AppLockSecurity.hashPin(pin, salt)
        context.hisabDataStore.edit {
            it[Keys.APP_LOCK_PIN_HASH] = hash
            it[Keys.APP_LOCK_PIN_SALT] = salt
        }
    }

    suspend fun setAppLockBiometric(enabled: Boolean) {
        context.hisabDataStore.edit {
            it[Keys.APP_LOCK_BIOMETRIC] = enabled
        }
    }

    suspend fun disableAppLock() {
        context.hisabDataStore.edit {
            it[Keys.APP_LOCK_ENABLED] = false
            it[Keys.APP_LOCK_BIOMETRIC] = false
            it.remove(Keys.APP_LOCK_PIN_HASH)
            it.remove(Keys.APP_LOCK_PIN_SALT)
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.hisabDataStore.edit {
            it[Keys.APP_LANGUAGE] = language.code
        }
    }

    suspend fun setAutoBillReminders(enabled: Boolean) {
        context.hisabDataStore.edit {
            it[Keys.AUTO_BILL_REMINDERS] = enabled
        }
    }

    suspend fun markNotificationPermissionAsked() {
        context.hisabDataStore.edit { it[Keys.NOTIFICATION_PERMISSION_ASKED] = true }
    }

    suspend fun setCurrency(currency: AppCurrency) {
        context.hisabDataStore.edit {
            it[Keys.APP_CURRENCY] = currency.code
        }
    }

    suspend fun setSignedInSession(
        email: String,
        displayName: String,
        token: String,
        account: String,
        publicId: String = ""
    ) {
        context.hisabDataStore.edit {
            it[Keys.ACCOUNT] = account
            it[Keys.TOKEN] = token
            it[Keys.SIGNED_IN_EMAIL] = email.trim().lowercase()
            if (displayName.isNotBlank()) it[profileKey(it, Keys.USERNAME)] = displayName.trim()
            if (publicId.isNotBlank()) it[profileKey(it, Keys.PUBLIC_ID)] = publicId.trim()
        }
    }

    suspend fun setPublicId(publicId: String) {
        if (publicId.isBlank()) return
        context.hisabDataStore.edit {
            it[profileKey(it, Keys.PUBLIC_ID)] = publicId.trim()
        }
    }

    suspend fun setPushTopicUrl(url: String) {
        context.hisabDataStore.edit {
            it[profileKey(it, Keys.PUSH_TOPIC_URL)] = url.trim()
        }
    }

    suspend fun addDismissedNotificationIds(ids: Set<String>) {
        if (ids.isEmpty()) return
        context.hisabDataStore.edit {
            val key = profileSetKey(it, Keys.DISMISSED_NOTIFICATION_IDS)
            it[key] = (it[key] ?: emptySet()) + ids
        }
    }

    suspend fun setDismissedNotificationIds(ids: Set<String>) {
        context.hisabDataStore.edit {
            val key = profileSetKey(it, Keys.DISMISSED_NOTIFICATION_IDS)
            if (ids.isEmpty()) it.remove(key) else it[key] = ids
        }
    }

    suspend fun sessionToken(): String? = context.hisabDataStore.data.first()[Keys.TOKEN]

    suspend fun clearSignedInSession(expectedToken: String? = null) {
        context.hisabDataStore.edit {
            if (expectedToken != null && it[Keys.TOKEN] != expectedToken) return@edit
            it.remove(Keys.ACCOUNT)
            it.remove(Keys.TOKEN)
            it.remove(Keys.SIGNED_IN_EMAIL)
        }
    }

    suspend fun restorePrefsFromBackup(backupPrefs: BackupPrefs) {
        context.hisabDataStore.edit {
            it[profileKey(it, Keys.USERNAME)] = backupPrefs.username.trim().ifEmpty { "You" }
            it[profileKey(it, Keys.UPI_ID)] = backupPrefs.upiId.trim()
            it[profileKey(it, Keys.AVATAR_PRESET)] = normalizeAvatarPreset(backupPrefs.avatarPreset)
            it[Keys.HIDE_AMOUNTS] = backupPrefs.hideAmounts
            it[Keys.REDUCED_MOTION] = backupPrefs.reducedMotion
            it[Keys.MONTH_START_DAY] = backupPrefs.monthStartDay.coerceIn(1, 28)
            it[Keys.THEME_MODE] = backupPrefs.themeMode.name
            it[Keys.SIMPLIFY_DEBTS] = backupPrefs.simplifyDebts
            it[Keys.APP_CURRENCY] = backupPrefs.currency.code
            it[Keys.APP_LANGUAGE] = backupPrefs.language.code
            it[Keys.AUTO_BILL_REMINDERS] = backupPrefs.reminders
        }
    }

    suspend fun resetPrefs() {
        context.hisabDataStore.edit {
            it[profileKey(it, Keys.USERNAME)] = "You"
            it[profileKey(it, Keys.UPI_ID)] = ""
            it[profileKey(it, Keys.AVATAR_PRESET)] = "male_01"
            it[profileKey(it, Keys.AVATAR_PHOTO_PATH)] = ""
            it[Keys.HIDE_AMOUNTS] = false
            it[Keys.REDUCED_MOTION] = false
            it[Keys.MONTH_START_DAY] = 1
            it[Keys.THEME_MODE] = AppThemeMode.AUTO.name
            it[Keys.SIMPLIFY_DEBTS] = true
            it[Keys.NOTIFICATION_PERMISSION_ASKED] = false
            it.remove(profileSetKey(it, Keys.DISMISSED_NOTIFICATION_IDS))
        }
    }
}

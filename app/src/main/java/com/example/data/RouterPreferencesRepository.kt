package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.network.ZteRouterClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.routerTimerDataStore: DataStore<Preferences> by
  preferencesDataStore(
    name = "router_wifi_timer_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
  )

enum class KeepOffMode {
  DURATION,
  UNTIL_TIME,
}

data class RouterTimerPrefs(
  val baseUrl: String = ZteRouterClient.DEFAULT_BASE_URL,
  /** True when a Keystore-encrypted SHA-256 password hash is saved locally. Plaintext is never stored. */
  val hasSavedPasswordHash: Boolean = false,
  val scheduledTriggerAtMillis: Long? = null,
  val scheduledSummary: String? = null,
  /** Epoch millis until which Wi-Fi should be monitored and kept off after timer expiry. */
  val guardUntilMillis: Long? = null,
  val guardSummary: String? = null,
  val guardCheckCount: Int = 0,
  val guardEnforcementCount: Int = 0,
  val guardLastCheckedMillis: Long? = null,
  /** Persisted user preference for the Keep Wi-Fi Off option on the Schedule card. */
  val keepOffEnabled: Boolean = false,
  val keepOffMode: KeepOffMode = KeepOffMode.DURATION,
  val keepOffDurationMinutes: Int = 120,
  val keepOffUntilHour: Int = 7,
  val keepOffUntilMinute: Int = 0,
  val lastEventSuccess: Boolean? = null,
  val lastEventTitle: String? = null,
  val lastEventMessage: String? = null,
  val lastEventTimestampMillis: Long? = null,
)

/**
 * Local settings, schedule, and keep-off guard store backed by Jetpack DataStore + Android
 * Keystore encryption.
 *
 * Security invariant: the admin password plaintext is NEVER persisted. Only `sha256Upper(password)`
 * encrypted with an Android Keystore AES-256-GCM key is written to disk.
 */
class RouterPreferencesRepository(
  private val dataStore: DataStore<Preferences>,
  private val cipher: SecretBlobCipher = AndroidKeystoreCipher(),
) {

  constructor(context: Context) : this(context.applicationContext.routerTimerDataStore)

  val prefsFlow: Flow<RouterTimerPrefs> =
    dataStore.data
      .catch { emit(emptyPreferences()) }
      .map { prefs ->
      val parsedMode =
        runCatching { KeepOffMode.valueOf(prefs[KEY_KEEP_OFF_MODE] ?: KeepOffMode.DURATION.name) }
          .getOrDefault(KeepOffMode.DURATION)

      RouterTimerPrefs(
        baseUrl = prefs[KEY_BASE_URL]?.ifBlank { ZteRouterClient.DEFAULT_BASE_URL }
          ?: ZteRouterClient.DEFAULT_BASE_URL,
        hasSavedPasswordHash = !prefs[KEY_ENCRYPTED_PASSWORD_HASH].isNullOrBlank(),
        scheduledTriggerAtMillis = prefs[KEY_SCHEDULED_TRIGGER_MILLIS],
        scheduledSummary = prefs[KEY_SCHEDULED_SUMMARY],
        guardUntilMillis = prefs[KEY_GUARD_UNTIL_MILLIS],
        guardSummary = prefs[KEY_GUARD_SUMMARY],
        guardCheckCount = prefs[KEY_GUARD_CHECK_COUNT] ?: 0,
        guardEnforcementCount = prefs[KEY_GUARD_ENFORCEMENT_COUNT] ?: 0,
        guardLastCheckedMillis = prefs[KEY_GUARD_LAST_CHECKED_MILLIS],
        keepOffEnabled = prefs[KEY_KEEP_OFF_ENABLED] ?: false,
        keepOffMode = parsedMode,
        keepOffDurationMinutes = prefs[KEY_KEEP_OFF_DURATION_MINUTES] ?: 120,
        keepOffUntilHour = prefs[KEY_KEEP_OFF_UNTIL_HOUR] ?: 7,
        keepOffUntilMinute = prefs[KEY_KEEP_OFF_UNTIL_MINUTE] ?: 0,
        lastEventSuccess = prefs[KEY_LAST_EVENT_SUCCESS],
        lastEventTitle = prefs[KEY_LAST_EVENT_TITLE],
        lastEventMessage = prefs[KEY_LAST_EVENT_MESSAGE],
        lastEventTimestampMillis = prefs[KEY_LAST_EVENT_TIMESTAMP],
      )
    }

  suspend fun getCurrentPrefs(): RouterTimerPrefs = prefsFlow.first()

  suspend fun saveBaseUrl(baseUrl: String) {
    dataStore.edit { prefs ->
      prefs[KEY_BASE_URL] = baseUrl.trim().ifBlank { ZteRouterClient.DEFAULT_BASE_URL }
    }
  }

  suspend fun saveKeepOffConfig(
    enabled: Boolean,
    mode: KeepOffMode,
    durationMinutes: Int,
    untilHour: Int,
    untilMinute: Int,
  ) {
    dataStore.edit { prefs ->
      prefs[KEY_KEEP_OFF_ENABLED] = enabled
      prefs[KEY_KEEP_OFF_MODE] = mode.name
      prefs[KEY_KEEP_OFF_DURATION_MINUTES] = durationMinutes.coerceAtLeast(1)
      prefs[KEY_KEEP_OFF_UNTIL_HOUR] = untilHour.coerceIn(0, 23)
      prefs[KEY_KEEP_OFF_UNTIL_MINUTE] = untilMinute.coerceIn(0, 59)
    }
  }

  /**
   * Computes `sha256Upper(plaintextPassword)`, encrypts the 64-char hex hash via Android Keystore,
   * and stores only the encrypted hash blob. Plaintext is never persisted.
   *
   * Returns the 64-char uppercase SHA-256 hash on success, or `null` if Android Keystore
   * encryption is unavailable on the device.
   */
  suspend fun savePasswordAsEncryptedHash(plaintextPassword: String): String? {
    val hash = ZteRouterClient.sha256Upper(plaintextPassword)
    val encryptedBlob = withContext(Dispatchers.IO) { cipher.encrypt(hash) } ?: return null
    dataStore.edit { prefs ->
      prefs[KEY_ENCRYPTED_PASSWORD_HASH] = encryptedBlob
    }
    return hash
  }

  /**
   * Decrypts and returns the locally stored `sha256Upper(password)` hash, or `null` if not set
   * or if the Keystore key was invalidated.
   */
  suspend fun readSavedPasswordHash(): String? =
    runCatching {
        val encrypted =
          dataStore.data.catch { emit(emptyPreferences()) }.first()[KEY_ENCRYPTED_PASSWORD_HASH]
            ?: return@runCatching null
        withContext(Dispatchers.IO) { cipher.decrypt(encrypted) }?.takeIf { it.length == 64 }
      }
      .getOrNull()

  suspend fun clearSavedPasswordHash() {
    dataStore.edit { prefs ->
      prefs -= KEY_ENCRYPTED_PASSWORD_HASH
    }
  }

  suspend fun saveScheduledTimer(
    triggerAtMillis: Long,
    summary: String,
    guardUntilMillis: Long? = null,
    guardSummary: String? = null,
  ) {
    dataStore.edit { prefs ->
      prefs[KEY_SCHEDULED_TRIGGER_MILLIS] = triggerAtMillis
      prefs[KEY_SCHEDULED_SUMMARY] = summary
      if (guardUntilMillis != null && guardUntilMillis > triggerAtMillis) {
        prefs[KEY_GUARD_UNTIL_MILLIS] = guardUntilMillis
        prefs[KEY_GUARD_SUMMARY] = guardSummary ?: ""
        prefs[KEY_GUARD_CHECK_COUNT] = 0
        prefs[KEY_GUARD_ENFORCEMENT_COUNT] = 0
        prefs -= KEY_GUARD_LAST_CHECKED_MILLIS
      } else {
        prefs -= KEY_GUARD_UNTIL_MILLIS
        prefs -= KEY_GUARD_SUMMARY
        prefs -= KEY_GUARD_CHECK_COUNT
        prefs -= KEY_GUARD_ENFORCEMENT_COUNT
        prefs -= KEY_GUARD_LAST_CHECKED_MILLIS
      }
    }
  }

  /** Clears only the initial countdown trigger while preserving any active post-expiry guard window. */
  suspend fun clearScheduledTimerOnly() {
    dataStore.edit { prefs ->
      prefs -= KEY_SCHEDULED_TRIGGER_MILLIS
      prefs -= KEY_SCHEDULED_SUMMARY
    }
  }

  /** Clears both any pending timer and any queued/active Keep-Off Guard window. */
  suspend fun clearScheduledTimerAndGuard() {
    dataStore.edit { prefs ->
      prefs -= KEY_SCHEDULED_TRIGGER_MILLIS
      prefs -= KEY_SCHEDULED_SUMMARY
      prefs -= KEY_GUARD_UNTIL_MILLIS
      prefs -= KEY_GUARD_SUMMARY
      prefs -= KEY_GUARD_CHECK_COUNT
      prefs -= KEY_GUARD_ENFORCEMENT_COUNT
      prefs -= KEY_GUARD_LAST_CHECKED_MILLIS
    }
  }

  suspend fun clearActiveGuard() {
    dataStore.edit { prefs ->
      prefs -= KEY_GUARD_UNTIL_MILLIS
      prefs -= KEY_GUARD_SUMMARY
      prefs -= KEY_GUARD_CHECK_COUNT
      prefs -= KEY_GUARD_ENFORCEMENT_COUNT
      prefs -= KEY_GUARD_LAST_CHECKED_MILLIS
    }
  }

  suspend fun recordGuardCheck(
    checkedAtMillis: Long,
    reDisabledWifi: Boolean,
  ) {
    dataStore.edit { prefs ->
      prefs[KEY_GUARD_LAST_CHECKED_MILLIS] = checkedAtMillis
      prefs[KEY_GUARD_CHECK_COUNT] = (prefs[KEY_GUARD_CHECK_COUNT] ?: 0) + 1
      if (reDisabledWifi) {
        prefs[KEY_GUARD_ENFORCEMENT_COUNT] = (prefs[KEY_GUARD_ENFORCEMENT_COUNT] ?: 0) + 1
      }
    }
  }

  suspend fun recordEvent(
    success: Boolean,
    title: String,
    message: String,
    timestampMillis: Long = System.currentTimeMillis(),
  ) {
    dataStore.edit { prefs ->
      prefs[KEY_LAST_EVENT_SUCCESS] = success
      prefs[KEY_LAST_EVENT_TITLE] = title
      prefs[KEY_LAST_EVENT_MESSAGE] = message
      prefs[KEY_LAST_EVENT_TIMESTAMP] = timestampMillis
    }
  }

  companion object {
    private val KEY_BASE_URL = stringPreferencesKey("router_base_url")
    private val KEY_ENCRYPTED_PASSWORD_HASH = stringPreferencesKey("router_pwd_sha256_enc")
    private val KEY_SCHEDULED_TRIGGER_MILLIS = longPreferencesKey("scheduled_trigger_millis")
    private val KEY_SCHEDULED_SUMMARY = stringPreferencesKey("scheduled_summary")
    private val KEY_GUARD_UNTIL_MILLIS = longPreferencesKey("guard_until_millis")
    private val KEY_GUARD_SUMMARY = stringPreferencesKey("guard_summary")
    private val KEY_GUARD_CHECK_COUNT = intPreferencesKey("guard_check_count")
    private val KEY_GUARD_ENFORCEMENT_COUNT = intPreferencesKey("guard_enforcement_count")
    private val KEY_GUARD_LAST_CHECKED_MILLIS = longPreferencesKey("guard_last_checked_millis")
    private val KEY_KEEP_OFF_ENABLED = booleanPreferencesKey("keep_off_enabled")
    private val KEY_KEEP_OFF_MODE = stringPreferencesKey("keep_off_mode")
    private val KEY_KEEP_OFF_DURATION_MINUTES = intPreferencesKey("keep_off_duration_minutes")
    private val KEY_KEEP_OFF_UNTIL_HOUR = intPreferencesKey("keep_off_until_hour")
    private val KEY_KEEP_OFF_UNTIL_MINUTE = intPreferencesKey("keep_off_until_minute")
    private val KEY_LAST_EVENT_SUCCESS = booleanPreferencesKey("last_event_success")
    private val KEY_LAST_EVENT_TITLE = stringPreferencesKey("last_event_title")
    private val KEY_LAST_EVENT_MESSAGE = stringPreferencesKey("last_event_message")
    private val KEY_LAST_EVENT_TIMESTAMP = longPreferencesKey("last_event_timestamp")
  }
}

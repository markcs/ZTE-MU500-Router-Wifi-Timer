package com.example

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AndroidKeystoreCipher
import com.example.data.KeepOffMode
import com.example.data.RouterPreferencesRepository
import com.example.data.SecretBlobCipher
import com.example.scheduler.BootCompletedReceiver
import com.example.scheduler.WifiAlarmScheduler
import com.example.scheduler.WifiOffAlarmReceiver
import com.example.scheduler.WifiOffForegroundService
import com.example.ui.RouterTimerViewModel
import com.example.ui.ScheduleTab
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityLaunchTest {

  @get:Rule
  val composeRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun launchesAndExercisesAllMainControlsWithoutCrashing() {
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("wifi_status_badge").assertIsDisplayed()
    composeRule.onNodeWithTag("schedule_control_card").performScrollTo().assertIsDisplayed()

    // Switch to In X Minutes tab
    composeRule.onNodeWithTag("tab_in_minutes").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("minutes_input").performScrollTo().assertIsDisplayed()

    // Toggle Keep Wi-Fi Off on and switch modes
    composeRule.onNodeWithTag("keep_off_toggle_switch").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("keep_off_mode_until_time").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("keep_off_pick_time_button").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("confirm_keep_off_time_button").performClick()
    composeRule.waitForIdle()

    // Turn Off Now confirmation dialog
    composeRule.onNodeWithTag("turn_off_now_button").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("confirm_turn_off_dialog").assertExists()
    composeRule.onNodeWithTag("confirm_turn_off_button").assertIsDisplayed()
    composeRule.onNodeWithTag("cancel_turn_off_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()

    // Interact with Router Settings card (including Save when Keystore is unavailable in JVM)
    composeRule.onNodeWithTag("router_url_input").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("admin_password_input").performScrollTo().performTextInput("testpass")
    composeRule.onNodeWithTag("save_settings_button").performScrollTo().performClick()
    composeRule.waitForIdle()
  }

  @Test
  fun saveScheduledTimer_succeedsWithoutNpeOnFreshDataStoreWithAndWithoutGuard() = runTest {
    val tempFile = File.createTempFile("router_timer_test_", ".preferences_pb").apply {
      delete()
      deleteOnExit()
    }
    val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { tempFile }
    val passthroughCipher =
      object : SecretBlobCipher {
        override fun encrypt(plaintext: String): String = "enc:$plaintext"

        override fun decrypt(encodedBlob: String): String? =
          encodedBlob.removePrefix("enc:").takeIf { encodedBlob.startsWith("enc:") }
      }
    val repo = RouterPreferencesRepository(dataStore = dataStore, cipher = passthroughCipher)

    val triggerAt = 1_800_000_000_000L
    val guardUntil = triggerAt + 6 * 60 * 60 * 1000L

    // Regression test: previously crashed with NPE on Number.longValue() when
    // KEY_GUARD_LAST_CHECKED_MILLIS was absent on a fresh DataStore.
    repo.saveScheduledTimer(
      triggerAtMillis = triggerAt,
      summary = "Exact time (01:15 Today)",
      guardUntilMillis = guardUntil,
      guardSummary = "Until 07:00 Today",
    )
    val withGuard = repo.getCurrentPrefs()
    assertEquals(triggerAt, withGuard.scheduledTriggerAtMillis)
    assertEquals(guardUntil, withGuard.guardUntilMillis)
    assertEquals("Until 07:00 Today", withGuard.guardSummary)
    assertNull(withGuard.guardLastCheckedMillis)

    // Else branch (no guard) on clean state also must not throw NPE
    repo.saveScheduledTimer(
      triggerAtMillis = triggerAt + 60_000L,
      summary = "Exact time (01:16 Today)",
      guardUntilMillis = null,
      guardSummary = null,
    )
    val withoutGuard = repo.getCurrentPrefs()
    assertEquals(triggerAt + 60_000L, withoutGuard.scheduledTriggerAtMillis)
    assertNull(withoutGuard.guardUntilMillis)

    // Verify all clear operations work cleanly even when keys are absent
    repo.clearScheduledTimerOnly()
    repo.clearActiveGuard()
    repo.clearScheduledTimerAndGuard()
    repo.clearSavedPasswordHash()
    val cleared = repo.getCurrentPrefs()
    assertNull(cleared.scheduledTriggerAtMillis)
    assertNull(cleared.guardUntilMillis)
  }

  @Test
  fun viewModel_schedule1mTimerWithKeepOffUntilTime_succeedsWithoutError() = kotlinx.coroutines.runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    ShadowAlarmManager.setCanScheduleExactAlarms(true)

    val tempFile = File.createTempFile("router_timer_vm_", ".preferences_pb").apply {
      delete()
      deleteOnExit()
    }
    val dataStoreScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    val dataStore = PreferenceDataStoreFactory.create(scope = dataStoreScope) { tempFile }
    val passthroughCipher =
      object : SecretBlobCipher {
        override fun encrypt(plaintext: String): String = "enc:$plaintext"

        override fun decrypt(encodedBlob: String): String? =
          encodedBlob.removePrefix("enc:").takeIf { encodedBlob.startsWith("enc:") }
      }
    val repo = RouterPreferencesRepository(dataStore = dataStore, cipher = passthroughCipher)
    repo.savePasswordAsEncryptedHash("router-admin-pass")

    val vm = RouterTimerViewModel(application = app, repository = repo)
    val collectorJob = launch(Dispatchers.Main.immediate) { vm.uiState.collect {} }
    try {
      vm.onSelectTab(ScheduleTab.IN_MINUTES)
      vm.onDurationMinutesChanged("1")
      vm.onKeepOffEnabledChanged(true)
      vm.onKeepOffModeChanged(KeepOffMode.UNTIL_TIME)
      vm.onKeepOffUntilTimeSelected(8, 10)

      val deadline1 = System.currentTimeMillis() + 5_000L
      while (
        !(vm.uiState.value.hasSavedPasswordHash &&
          vm.uiState.value.keepOffEnabled &&
          vm.uiState.value.keepOffMode == KeepOffMode.UNTIL_TIME) &&
          System.currentTimeMillis() < deadline1
      ) {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        kotlinx.coroutines.delay(25L)
      }

      vm.scheduleDurationCountdown()

      val deadline2 = System.currentTimeMillis() + 5_000L
      while (vm.uiState.value.snackbarMessage == null && System.currentTimeMillis() < deadline2) {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        kotlinx.coroutines.delay(25L)
      }

      val finalState = vm.uiState.value
      val snackbar = finalState.snackbarMessage.orEmpty()
      assertFalse("Unexpected error snackbar: $snackbar", snackbar.startsWith("Action failed"))
      assertTrue("Expected scheduled confirmation snackbar, got: $snackbar", snackbar.startsWith("Scheduled off at "))
      assertTrue("Expected active timer to be armed", finalState.hasActiveTimer)
      assertTrue("Expected queued guard to be armed", finalState.hasQueuedGuardForTimer)
      assertNotNull(finalState.scheduledTriggerAtMillis)
      assertNotNull(finalState.guardUntilMillis)
    } finally {
      collectorJob.cancel()
      dataStoreScope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
    }
  }

  @Test
  fun launcherIconResources_inflateCleanly() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground))
    assertNotNull(ContextCompat.getDrawable(context, R.mipmap.ic_launcher))
  }

  @Test
  fun keystoreCipher_returnsNullGracefullyWhenAndroidKeystoreUnavailable() {
    val cipher = AndroidKeystoreCipher("test_alias_missing_provider")
    assertNull(cipher.encrypt("ABCDEF0123456789"))
    assertNull(cipher.decrypt("v1:invalid:blob"))
  }

  @Test
  fun receiversAndForegroundService_handleIntentsWithoutCrashing() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    val bootReceiver = BootCompletedReceiver()
    bootReceiver.onReceive(context, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
    bootReceiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))

    val alarmReceiver = WifiOffAlarmReceiver()
    alarmReceiver.onReceive(context, Intent(WifiAlarmScheduler.ACTION_TRIGGER_WIFI_OFF))
    alarmReceiver.onReceive(context, Intent(WifiAlarmScheduler.ACTION_GUARD_CHECK_WIFI))

    val serviceController =
      Robolectric.buildService(
        WifiOffForegroundService::class.java,
        Intent(context, WifiOffForegroundService::class.java).apply {
          action = WifiOffForegroundService.ACTION_GUARD_CHECK
        },
      )
    serviceController.create().startCommand(0, 1).destroy()
  }
}

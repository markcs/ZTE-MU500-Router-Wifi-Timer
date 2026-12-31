package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.RouterPreferencesRepository
import com.example.data.SecretBlobCipher
import com.example.network.ZteRouterClient
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun appName_isRouterWifiTimer() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Router Wi-Fi Timer", appName)
  }

  @Test
  fun repository_storesOnlyEncryptedSha256Hash_neverPlaintextPassword() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefsFile = File(context.cacheDir, "test_router_prefs_${System.nanoTime()}.preferences_pb")
    val dataStore = PreferenceDataStoreFactory.create(produceFile = { prefsFile })

    val fakeCipher =
      object : SecretBlobCipher {
        override fun encrypt(plaintext: String): String = "ENC:$plaintext"
        override fun decrypt(encodedBlob: String): String? =
          encodedBlob.removePrefix("ENC:").takeIf { encodedBlob.startsWith("ENC:") }
      }

    val repo = RouterPreferencesRepository(dataStore = dataStore, cipher = fakeCipher)
    val secretPlaintext = "SuperSecretRouterPass!99"

    val savedHash = repo.savePasswordAsEncryptedHash(secretPlaintext)
    assertEquals(ZteRouterClient.sha256Upper(secretPlaintext), savedHash)
    assertEquals(savedHash, repo.readSavedPasswordHash())
    assertTrue(repo.getCurrentPrefs().hasSavedPasswordHash)

    val rawDiskContents = prefsFile.readText(Charsets.UTF_8)
    assertFalse("Plaintext password must never appear on disk", rawDiskContents.contains(secretPlaintext))
    assertTrue("Encrypted SHA-256 hash should be persisted", rawDiskContents.contains("ENC:$savedHash"))
  }
}

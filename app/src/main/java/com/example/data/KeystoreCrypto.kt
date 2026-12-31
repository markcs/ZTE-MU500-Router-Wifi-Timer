package com.example.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts and decrypts the router's SHA-256 password hash using an AES-256-GCM key managed
 * exclusively inside the hardware-backed Android Keystore.
 *
 * The plaintext admin password is never persisted anywhere.
 */
interface SecretBlobCipher {
  fun encrypt(plaintext: String): String?
  fun decrypt(encodedBlob: String): String?
}

class AndroidKeystoreCipher(
  private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : SecretBlobCipher {

  override fun encrypt(plaintext: String): String? {
    val firstAttempt = runCatching { encryptWithKey(plaintext, forceRegenerate = false) }
    if (firstAttempt.isSuccess) return firstAttempt.getOrNull()

    // Key may have been invalidated by a lock-screen change, OS update, or OEM Keymaster quirk.
    // Delete the stale alias and retry once with a freshly generated AES-256-GCM key.
    deleteKeyQuietly()
    return runCatching { encryptWithKey(plaintext, forceRegenerate = true) }.getOrNull()
  }

  override fun decrypt(encodedBlob: String): String? {
    if (encodedBlob.isBlank()) return null
    return runCatching {
        val parts = encodedBlob.split(':')
        if (parts.size != 3 || parts[0] != VERSION_PREFIX) return null
        val iv = Base64.decode(parts[1], Base64.NO_WRAP)
        val ciphertext = Base64.decode(parts[2], Base64.NO_WRAP)
        val key = getExistingSecretKey() ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(ciphertext), Charsets.UTF_8)
      }
      .getOrNull()
  }

  private fun encryptWithKey(plaintext: String, forceRegenerate: Boolean): String {
    val key = if (forceRegenerate) generateNewSecretKey() else getOrCreateSecretKey()
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, key)
    val iv = cipher.iv
    val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
    val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
    val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
    return "$VERSION_PREFIX:$ivB64:$ctB64"
  }

  private fun getExistingSecretKey(): SecretKey? =
    runCatching {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(keyAlias, null) as? SecretKey)
          ?: (keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.secretKey
      }
      .getOrNull()

  private fun deleteKeyQuietly() {
    runCatching {
      val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      if (keyStore.containsAlias(keyAlias)) {
        keyStore.deleteEntry(keyAlias)
      }
    }
  }

  private fun getOrCreateSecretKey(): SecretKey {
    getExistingSecretKey()?.let { return it }
    return generateNewSecretKey()
  }

  private fun generateNewSecretKey(): SecretKey {
    val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec =
      KeyGenParameterSpec.Builder(
          keyAlias,
          KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .setRandomizedEncryptionRequired(true)
        .build()
    keyGenerator.init(spec)
    return keyGenerator.generateKey()
  }

  companion object {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val DEFAULT_KEY_ALIAS = "router_wifi_timer_pwd_hash_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val VERSION_PREFIX = "v1"
  }
}

package com.boredbutter.vpn.data.local.wireguard

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.russhwolf.settings.ExperimentalSettingsApi
import com.russhwolf.settings.coroutines.FlowSettings
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalEncodingApi::class, ExperimentalSettingsApi::class)
class AndroidSecureWireGuardKeyStore(
    private val flowSettings: FlowSettings,
) : WireGuardKeyStore {
    private val legacyMigration = FlowSettingsWireGuardKeyMigration(flowSettings)

    override suspend fun getOrCreateKeyPair(): WireGuardKeyPair {
        readStoredKeyPair()?.let { return it }
        migrateLegacyKeyPair()?.let { return it }

        val generated = WireGuardKeyPairs.generate()
        persist(generated)
        return generated
    }

    override suspend fun regenerateKeyPair(): WireGuardKeyPair {
        val generated = WireGuardKeyPairs.generate()
        persist(generated)
        legacyMigration.clearLegacyKeyPair()
        return generated
    }

    private suspend fun readStoredKeyPair(): WireGuardKeyPair? {
        val cipherText = flowSettings.getString(KEY_ENCRYPTED_PRIVATE, "")
        val iv = flowSettings.getString(KEY_PRIVATE_IV, "")
        if (cipherText.isBlank() || iv.isBlank()) return null

        val privateKey = runCatching {
            decryptPrivateKey(
                cipherTextBase64 = cipherText,
                ivBase64 = iv,
            )
        }.getOrNull() ?: run {
            clearSecureStorage()
            return null
        }

        return WireGuardKeyPairs.fromPrivateKey(privateKey) ?: run {
            clearSecureStorage()
            null
        }
    }

    private suspend fun migrateLegacyKeyPair(): WireGuardKeyPair? {
        val legacy = legacyMigration.readLegacyKeyPair() ?: return null
        persist(legacy)
        legacyMigration.clearLegacyKeyPair()
        return legacy
    }

    private suspend fun persist(keyPair: WireGuardKeyPair) {
        val encrypted = encryptPrivateKey(keyPair.privateKeyBase64)
        flowSettings.putString(KEY_ENCRYPTED_PRIVATE, encrypted.cipherTextBase64)
        flowSettings.putString(KEY_PRIVATE_IV, encrypted.ivBase64)
    }

    private suspend fun clearSecureStorage() {
        flowSettings.remove(KEY_ENCRYPTED_PRIVATE)
        flowSettings.remove(KEY_PRIVATE_IV)
    }

    private fun encryptPrivateKey(privateKeyBase64: String): EncryptedPrivateKey {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val cipherText = cipher.doFinal(privateKeyBase64.encodeToByteArray())
        return EncryptedPrivateKey(
            cipherTextBase64 = Base64.encode(cipherText),
            ivBase64 = Base64.encode(cipher.iv),
        )
    }

    private fun decryptPrivateKey(cipherTextBase64: String, ivBase64: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateSecretKey(),
            GCMParameterSpec(GCM_TAG_LENGTH_BITS, Base64.decode(ivBase64)),
        )
        return cipher
            .doFinal(Base64.decode(cipherTextBase64))
            .decodeToString()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existingKey = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existingKey != null) return existingKey

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE,
        )
        keyGenerator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setUserAuthenticationRequired(false)
                .build()
        )
        return keyGenerator.generateKey()
    }

    private data class EncryptedPrivateKey(
        val cipherTextBase64: String,
        val ivBase64: String,
    )

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_LENGTH_BITS = 128
        const val KEY_ALIAS = "vpn.wireguard.private-key"
        const val KEY_ENCRYPTED_PRIVATE = "wireguard.secure_private_key_ciphertext"
        const val KEY_PRIVATE_IV = "wireguard.secure_private_key_iv"
    }
}

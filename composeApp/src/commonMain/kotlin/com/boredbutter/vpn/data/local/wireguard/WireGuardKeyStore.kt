package com.boredbutter.vpn.data.local.wireguard

import com.russhwolf.settings.coroutines.FlowSettings
import com.russhwolf.settings.ExperimentalSettingsApi
import io.github.andreypfau.curve25519.x25519.X25519
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.random.Random

data class WireGuardKeyPair(
    val privateKeyBase64: String,
    val publicKeyBase64: String,
)

interface WireGuardKeyStore {
    suspend fun getOrCreateKeyPair(): WireGuardKeyPair

    suspend fun regenerateKeyPair(): WireGuardKeyPair
}

@OptIn(ExperimentalEncodingApi::class, ExperimentalSettingsApi::class)
class FlowSettingsWireGuardKeyStore(
    private val flowSettings: FlowSettings,
) : WireGuardKeyStore {
    override suspend fun getOrCreateKeyPair(): WireGuardKeyPair {
        val existing = readStoredKeyPair()
        if (existing != null) return existing

        val generated = generateKeyPair()
        persist(generated)
        return generated
    }

    override suspend fun regenerateKeyPair(): WireGuardKeyPair {
        val generated = generateKeyPair()
        persist(generated)
        return generated
    }

    private suspend fun readStoredKeyPair(): WireGuardKeyPair? {
        val privateKey = flowSettings.getString(KEY_PRIVATE, "")
        val publicKey = flowSettings.getString(KEY_PUBLIC, "")
        if (privateKey.isBlank() || publicKey.isBlank()) return null

        return runCatching {
            val privateBytes = Base64.decode(privateKey)
            val publicBytes = Base64.decode(publicKey)
            require(privateBytes.size == X25519.SCALAR_SIZE_BYTES)
            require(publicBytes.size == X25519.POINT_SIZE_BYTES)
            WireGuardKeyPair(
                privateKeyBase64 = privateKey,
                publicKeyBase64 = publicKey,
            )
        }.getOrNull()
    }

    private suspend fun persist(keyPair: WireGuardKeyPair) {
        flowSettings.putString(KEY_PRIVATE, keyPair.privateKeyBase64)
        flowSettings.putString(KEY_PUBLIC, keyPair.publicKeyBase64)
    }

    private fun generateKeyPair(): WireGuardKeyPair {
        val privateKey = Random.nextBytes(X25519.SCALAR_SIZE_BYTES)
        val publicKey = X25519.x25519(privateKey)
        return WireGuardKeyPair(
            privateKeyBase64 = Base64.encode(privateKey),
            publicKeyBase64 = Base64.encode(publicKey),
        )
    }

    private companion object {
        const val KEY_PRIVATE = "wireguard.client_private_key"
        const val KEY_PUBLIC = "wireguard.client_public_key"
    }
}

package com.boredbutter.vpn.data.local.wireguard

import com.russhwolf.settings.ExperimentalSettingsApi
import com.russhwolf.settings.coroutines.FlowSettings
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

@OptIn(ExperimentalSettingsApi::class)
class FlowSettingsWireGuardKeyStore(
    private val flowSettings: FlowSettings,
) : WireGuardKeyStore {
    private val migration = FlowSettingsWireGuardKeyMigration(flowSettings)

    override suspend fun getOrCreateKeyPair(): WireGuardKeyPair {
        migration.readLegacyKeyPair()?.let { return it }

        val generated = WireGuardKeyPairs.generate()
        migration.persistLegacyKeyPair(generated)
        return generated
    }

    override suspend fun regenerateKeyPair(): WireGuardKeyPair {
        val generated = WireGuardKeyPairs.generate()
        migration.persistLegacyKeyPair(generated)
        return generated
    }
}

@OptIn(ExperimentalEncodingApi::class)
object WireGuardKeyPairs {
    fun generate(): WireGuardKeyPair {
        val privateKey = Random.nextBytes(X25519.SCALAR_SIZE_BYTES)
        val publicKey = X25519.x25519(privateKey)
        return WireGuardKeyPair(
            privateKeyBase64 = Base64.encode(privateKey),
            publicKeyBase64 = Base64.encode(publicKey),
        )
    }

    fun fromPrivateKey(privateKeyBase64: String): WireGuardKeyPair? =
        runCatching {
            val privateBytes = Base64.decode(privateKeyBase64)
            require(privateBytes.size == X25519.SCALAR_SIZE_BYTES)
            val publicBytes = X25519.x25519(privateBytes)
            WireGuardKeyPair(
                privateKeyBase64 = privateKeyBase64,
                publicKeyBase64 = Base64.encode(publicBytes),
            )
        }.getOrNull()

    fun validate(privateKeyBase64: String, publicKeyBase64: String): WireGuardKeyPair? =
        runCatching {
            val privateBytes = Base64.decode(privateKeyBase64)
            val publicBytes = Base64.decode(publicKeyBase64)
            require(privateBytes.size == X25519.SCALAR_SIZE_BYTES)
            require(publicBytes.size == X25519.POINT_SIZE_BYTES)
            WireGuardKeyPair(
                privateKeyBase64 = privateKeyBase64,
                publicKeyBase64 = publicKeyBase64,
            )
        }.getOrNull()
}

@OptIn(ExperimentalEncodingApi::class, ExperimentalSettingsApi::class)
class FlowSettingsWireGuardKeyMigration(
    private val flowSettings: FlowSettings,
) {
    suspend fun readLegacyKeyPair(): WireGuardKeyPair? {
        val privateKey = flowSettings.getString(KEY_PRIVATE, "")
        val publicKey = flowSettings.getString(KEY_PUBLIC, "")
        if (privateKey.isBlank() || publicKey.isBlank()) return null

        return WireGuardKeyPairs.validate(
            privateKeyBase64 = privateKey,
            publicKeyBase64 = publicKey,
        )
    }

    suspend fun clearLegacyKeyPair() {
        flowSettings.remove(KEY_PRIVATE)
        flowSettings.remove(KEY_PUBLIC)
    }

    suspend fun persistLegacyKeyPair(keyPair: WireGuardKeyPair) {
        flowSettings.putString(KEY_PRIVATE, keyPair.privateKeyBase64)
        flowSettings.putString(KEY_PUBLIC, keyPair.publicKeyBase64)
    }

    private companion object {
        const val KEY_PRIVATE = "wireguard.client_private_key"
        const val KEY_PUBLIC = "wireguard.client_public_key"
    }
}

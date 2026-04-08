package com.boredbutter.vpn.data.local.wireguard

import com.russhwolf.settings.ExperimentalSettingsApi
import com.russhwolf.settings.coroutines.FlowSettings
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData
import platform.posix.memcpy

@OptIn(ExperimentalForeignApi::class, ExperimentalSettingsApi::class)
class IosSecureWireGuardKeyStore(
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
        val privateKey = readStoredPrivateKey() ?: return null
        return WireGuardKeyPairs.fromPrivateKey(privateKey) ?: run {
            deleteStoredKey()
            null
        }
    }

    private suspend fun migrateLegacyKeyPair(): WireGuardKeyPair? {
        val legacy = legacyMigration.readLegacyKeyPair() ?: return null
        persist(legacy)
        legacyMigration.clearLegacyKeyPair()
        return legacy
    }

    private fun persist(keyPair: WireGuardKeyPair) {
        deleteStoredKey()

        val status = withQuery(
            baseEntries = {
                put(kSecValueData, keyPair.privateKeyBase64.toCFData())
                put(kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
            }
        ) { dictionary ->
            SecItemAdd(dictionary, null)
        }
        check(status == errSecSuccess) {
            "Unable to save the WireGuard private key to iOS Keychain (status=$status)."
        }
    }

    private fun readStoredPrivateKey(): String? = memScoped {
        val result = alloc<CFTypeRefVar>()
        when (
            val status = withQuery(
                baseEntries = {
                    put(kSecReturnData, kCFBooleanTrue)
                    put(kSecMatchLimit, kSecMatchLimitOne)
                }
            ) { dictionary ->
            SecItemCopyMatching(dictionary, result.ptr)
            }
        ) {
            errSecItemNotFound -> null
            errSecSuccess -> {
                val data = CFBridgingRelease(result.value) as? NSData
                    ?: error("Unexpected Keychain payload type for WireGuard private key.")
                data.toByteArray().decodeToString()
            }

            else -> error("Unable to read the WireGuard private key from iOS Keychain (status=$status).")
        }
    }

    private fun deleteStoredKey() {
        val status = withQuery { dictionary ->
            SecItemDelete(dictionary)
        }
        check(status == errSecSuccess || status == errSecItemNotFound) {
            "Unable to remove the existing WireGuard private key from iOS Keychain (status=$status)."
        }
    }

    private inline fun <T> withQuery(
        baseEntries: KeychainQueryBuilder.() -> Unit = {},
        block: (CFDictionaryRef) -> T,
    ): T {
        val dictionary = CFDictionaryCreateMutable(null, 0, null, null)
            ?: error("Unable to allocate iOS Keychain query dictionary.")
        val builder = KeychainQueryBuilder(dictionary)
        builder.put(kSecClass, kSecClassGenericPassword)
        builder.put(kSecAttrService, KEYCHAIN_SERVICE)
        builder.put(kSecAttrAccount, KEYCHAIN_ACCOUNT)
        builder.baseEntries()
        return try {
            block(dictionary)
        } finally {
            builder.releaseTemporaryValues()
            CFRelease(dictionary)
        }
    }

    private fun String.toCFData(): CFTypeRef {
        val bytes = encodeToByteArray()
        return bytes.usePinned { pinned ->
            CFDataCreate(
                null,
                pinned.addressOf(0).reinterpret(),
                bytes.size.toLong(),
            )
        } ?: error("Unable to create Keychain payload data.")
    }

    private fun NSData.toByteArray(): ByteArray {
        val size = length.toInt()
        if (size == 0) return ByteArray(0)

        val result = ByteArray(size)
        result.usePinned { pinned ->
            memcpy(
                pinned.addressOf(0),
                bytes ?: error("Unable to access bytes from Keychain payload."),
                length,
            )
        }
        return result
    }

    private inner class KeychainQueryBuilder(
        private val dictionary: CFMutableDictionaryRef,
    ) {
        private val temporaryValues = mutableListOf<CFTypeRef>()

        fun put(key: CFTypeRef?, value: CFTypeRef?) {
            CFDictionaryAddValue(dictionary, key, value)
        }

        fun put(key: CFTypeRef?, value: String) {
            val bridgedValue = CFBridgingRetain(value)
                ?: error("Unable to bridge Kotlin string for iOS Keychain.")
            temporaryValues += bridgedValue
            put(key, bridgedValue)
        }

        fun releaseTemporaryValues() {
            temporaryValues.forEach { value ->
                CFRelease(value)
            }
        }
    }

    private companion object {
        const val KEYCHAIN_SERVICE = "com.boredbutter.vpn.wireguard"
        const val KEYCHAIN_ACCOUNT = "client-private-key"
    }
}

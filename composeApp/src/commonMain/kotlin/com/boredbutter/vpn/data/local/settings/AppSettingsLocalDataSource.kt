package com.boredbutter.vpn.data.local.settings

import com.boredbutter.vpn.domain.AppSettings
import com.boredbutter.vpn.platform.AppPlatformDefaults
import com.russhwolf.settings.ExperimentalSettingsApi
import com.russhwolf.settings.coroutines.FlowSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

const val APP_SETTINGS_DATA_STORE = "APP_SETTINGS_DATA_STORE"

interface AppSettingsLocalDataSource {
    val settingsFlow: Flow<AppSettings>

    suspend fun initializeDefaults(): AppSettings

    suspend fun getSettings(): AppSettings

    suspend fun update(transform: (AppSettings) -> AppSettings)

    suspend fun resetDefaults()
}

@OptIn(ExperimentalSettingsApi::class)
class AppSettingsLocalDataSourceImpl(
    private val flowSettings: FlowSettings,
    platformDefaults: AppPlatformDefaults,
) : AppSettingsLocalDataSource {
    private val defaults = platformDefaults.toDefaultSettings()

    override val settingsFlow: Flow<AppSettings> = combine(
        flowSettings.getStringFlow(KEY_BASE_URL, defaults.baseUrl),
        flowSettings.getStringFlow(KEY_USER_ID, defaults.userId),
        flowSettings.getStringFlow(KEY_DEVICE_NAME, defaults.deviceName),
        flowSettings.getStringFlow(KEY_CLIENT_PUBLIC_KEY, defaults.clientPublicKey),
        flowSettings.getStringFlow(KEY_PREFERRED_REGION_ID, defaults.preferredRegionId),
    ) { baseUrl, userId, deviceName, clientPublicKey, preferredRegionId ->
        defaults.copy(
            baseUrl = baseUrl,
            userId = userId,
            deviceName = deviceName,
            clientPublicKey = clientPublicKey,
            preferredRegionId = preferredRegionId,
        )
    }.distinctUntilChanged()

    override suspend fun initializeDefaults(): AppSettings {
        writeMissing(KEY_BASE_URL, defaults.baseUrl)
        writeMissing(KEY_USER_ID, defaults.userId)
        writeMissing(KEY_DEVICE_NAME, defaults.deviceName)
        writeMissing(KEY_CLIENT_PUBLIC_KEY, defaults.clientPublicKey)
        writeMissing(KEY_PREFERRED_REGION_ID, defaults.preferredRegionId)
        return getSettings()
    }

    override suspend fun getSettings(): AppSettings =
        defaults.copy(
            baseUrl = flowSettings.getString(KEY_BASE_URL, defaults.baseUrl),
            userId = flowSettings.getString(KEY_USER_ID, defaults.userId),
            deviceName = flowSettings.getString(KEY_DEVICE_NAME, defaults.deviceName),
            clientPublicKey = flowSettings.getString(KEY_CLIENT_PUBLIC_KEY, defaults.clientPublicKey),
            preferredRegionId = flowSettings.getString(KEY_PREFERRED_REGION_ID, defaults.preferredRegionId),
        )

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        val updated = transform(getSettings())
        saveSettings(updated)
    }

    override suspend fun resetDefaults() {
        saveSettings(defaults)
    }

    private suspend fun saveSettings(settings: AppSettings) {
        flowSettings.putString(KEY_BASE_URL, settings.baseUrl)
        flowSettings.putString(KEY_USER_ID, settings.userId)
        flowSettings.putString(KEY_DEVICE_NAME, settings.deviceName)
        flowSettings.putString(KEY_CLIENT_PUBLIC_KEY, settings.clientPublicKey)
        flowSettings.putString(KEY_PREFERRED_REGION_ID, settings.preferredRegionId)
    }

    private suspend fun writeMissing(key: String, value: String) {
        if (!flowSettings.hasKey(key)) {
            flowSettings.putString(key, value)
        }
    }

    private companion object {
        const val KEY_BASE_URL = "app_settings.base_url"
        const val KEY_USER_ID = "app_settings.user_id"
        const val KEY_DEVICE_NAME = "app_settings.device_name"
        const val KEY_CLIENT_PUBLIC_KEY = "app_settings.client_public_key"
        const val KEY_PREFERRED_REGION_ID = "app_settings.preferred_region_id"
    }
}

private fun AppPlatformDefaults.toDefaultSettings(): AppSettings =
    AppSettings(
        baseUrl = defaultBaseUrl,
        userId = "user-42",
        deviceName = defaultDeviceName,
        clientPublicKey = "replace-with-wireguard-public-key",
        preferredRegionId = "",
        devicePlatform = devicePlatform,
        platformLabel = platformLabel,
    )

package com.boredbutter.vpn.data

import com.boredbutter.vpn.data.local.settings.AppSettingsLocalDataSource

interface ControlPlaneBaseUrlProvider {
    suspend fun requireBaseUrl(): String
}

class DefaultControlPlaneBaseUrlProvider(
    private val settingsLocalDataSource: AppSettingsLocalDataSource,
) : ControlPlaneBaseUrlProvider {
    override suspend fun requireBaseUrl(): String =
        settingsLocalDataSource.getSettings().normalizedBaseUrl().ifBlank {
            throw ApiException("Control plane URL is required")
        }
}

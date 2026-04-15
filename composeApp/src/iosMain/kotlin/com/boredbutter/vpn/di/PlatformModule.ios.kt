package com.boredbutter.vpn.di

import com.boredbutter.vpn.data.local.settings.APP_SETTINGS_DATA_STORE
import com.boredbutter.vpn.data.local.wireguard.IosSecureWireGuardKeyStore
import com.boredbutter.vpn.data.local.wireguard.WireGuardKeyStore
import com.boredbutter.vpn.platform.NativeVpnTunnelController
import com.boredbutter.vpn.platform.UnsupportedNativeVpnTunnelController
import com.boredbutter.vpn.platform.IosWireGuardConfigExporter
import com.boredbutter.vpn.platform.WireGuardConfigExporter
import com.boredbutter.vpn.platform.appPlatformDefaults
import com.russhwolf.settings.ExperimentalSettingsApi
import com.russhwolf.settings.NSUserDefaultsSettings
import com.russhwolf.settings.coroutines.FlowSettings
import com.russhwolf.settings.coroutines.toFlowSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import org.koin.dsl.module
import platform.Foundation.NSUserDefaults

@OptIn(ExperimentalSettingsApi::class)
actual val platformModule = module {
    single { appPlatformDefaults() }
    single<FlowSettings> {
        NSUserDefaultsSettings(
            NSUserDefaults(
                suiteName = APP_SETTINGS_DATA_STORE,
            )
        ).toFlowSettings()
    }
    single<WireGuardKeyStore> {
        IosSecureWireGuardKeyStore(
            flowSettings = get(),
        )
    }
    single<WireGuardConfigExporter> {
        IosWireGuardConfigExporter()
    }
    single<NativeVpnTunnelController> {
        UnsupportedNativeVpnTunnelController(
            detail = "Native in-app tunnel control is still Android-only. iOS will need a Packet Tunnel extension next.",
        )
    }
    single {
        HttpClient(Darwin) {
            expectSuccess = false
            install(ContentNegotiation) {
                json(get())
            }
        }
    }
}

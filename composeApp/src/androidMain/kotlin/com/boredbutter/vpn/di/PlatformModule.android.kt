package com.boredbutter.vpn.di

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import com.boredbutter.vpn.data.local.settings.APP_SETTINGS_DATA_STORE
import com.boredbutter.vpn.data.local.wireguard.AndroidSecureWireGuardKeyStore
import com.boredbutter.vpn.data.local.wireguard.WireGuardKeyStore
import com.boredbutter.vpn.platform.AndroidVpnPermissionCoordinator
import com.boredbutter.vpn.platform.AndroidWireGuardTunnelController
import com.boredbutter.vpn.platform.NativeVpnTunnelController
import com.boredbutter.vpn.platform.AndroidWireGuardConfigExporter
import com.boredbutter.vpn.platform.WireGuardConfigExporter
import com.boredbutter.vpn.platform.appPlatformDefaults
import com.russhwolf.settings.ExperimentalSettingsApi
import com.russhwolf.settings.ExperimentalSettingsImplementation
import com.russhwolf.settings.coroutines.FlowSettings
import com.russhwolf.settings.datastore.DataStoreSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

@OptIn(ExperimentalSettingsImplementation::class, ExperimentalSettingsApi::class)
actual val platformModule = module {
    single { appPlatformDefaults() }
    single<FlowSettings> {
        DataStoreSettings(
            PreferenceDataStoreFactory.create {
                androidContext().preferencesDataStoreFile(APP_SETTINGS_DATA_STORE)
            }
        )
    }
    single<WireGuardKeyStore> {
        AndroidSecureWireGuardKeyStore(
            flowSettings = get(),
        )
    }
    single<WireGuardConfigExporter> {
        AndroidWireGuardConfigExporter(androidContext())
    }
    single {
        AndroidVpnPermissionCoordinator()
    }
    single<NativeVpnTunnelController> {
        AndroidWireGuardTunnelController(
            context = androidContext(),
            permissionCoordinator = get(),
        )
    }
    single {
        HttpClient(OkHttp) {
            expectSuccess = false
            install(ContentNegotiation) {
                json(get())
            }
        }
    }
}

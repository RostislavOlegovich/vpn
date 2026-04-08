package com.boredbutter.vpn.di

import com.boredbutter.vpn.data.ControlPlaneRemoteDataSource
import com.boredbutter.vpn.data.ControlPlaneBaseUrlProvider
import com.boredbutter.vpn.data.DefaultVpnRepository
import com.boredbutter.vpn.data.DefaultControlPlaneBaseUrlProvider
import com.boredbutter.vpn.data.KtorControlPlaneRemoteDataSource
import com.boredbutter.vpn.data.local.settings.AppSettingsLocalDataSource
import com.boredbutter.vpn.data.local.settings.AppSettingsLocalDataSourceImpl
import com.boredbutter.vpn.data.local.wireguard.FlowSettingsWireGuardKeyStore
import com.boredbutter.vpn.data.local.wireguard.WireGuardKeyStore
import com.boredbutter.vpn.domain.VpnRepository
import com.boredbutter.vpn.presentation.home.HomeViewModel
import com.boredbutter.vpn.presentation.regions.RegionsViewModel
import com.boredbutter.vpn.presentation.settings.SettingsViewModel
import com.boredbutter.vpn.presentation.splash.SplashViewModel
import com.russhwolf.settings.ExperimentalSettingsApi
import kotlinx.serialization.json.Json
import org.koin.core.context.startKoin
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module
import org.koin.mp.KoinPlatformTools

fun initKoin(appDeclaration: KoinAppDeclaration = {}) {
    if (KoinPlatformTools.defaultContext().getOrNull() == null) {
        startKoin {
            appDeclaration()
            modules(
                commonModule,
                platformModule,
            )
        }
    }
}

fun initKoinIOS() {
    initKoin()
}

@OptIn(ExperimentalSettingsApi::class)
private val commonModule = module {
    single {
        Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            prettyPrint = false
        }
    }
    single<ControlPlaneBaseUrlProvider> {
        DefaultControlPlaneBaseUrlProvider(
            settingsLocalDataSource = get(),
        )
    }
    single<ControlPlaneRemoteDataSource> {
        KtorControlPlaneRemoteDataSource(
            client = get(),
            json = get(),
            baseUrlProvider = get(),
        )
    }
    single<VpnRepository> {
        DefaultVpnRepository(
            remoteDataSource = get(),
            wireGuardKeyStore = get(),
        )
    }
    single<AppSettingsLocalDataSource> {
        AppSettingsLocalDataSourceImpl(
            flowSettings = get(),
            platformDefaults = get(),
        )
    }
    single<WireGuardKeyStore> {
        FlowSettingsWireGuardKeyStore(
            flowSettings = get(),
        )
    }

    factory {
        SplashViewModel(
            settingsLocalDataSource = get(),
            wireGuardKeyStore = get(),
        )
    }
    factory {
        HomeViewModel(
            repository = get(),
            settingsLocalDataSource = get(),
            wireGuardConfigExporter = get(),
        )
    }
    factory {
        RegionsViewModel(
            repository = get(),
            settingsLocalDataSource = get(),
        )
    }
    factory {
        SettingsViewModel(
            settingsLocalDataSource = get(),
            wireGuardKeyStore = get(),
        )
    }
}

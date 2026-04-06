package com.boredbutter.vpn.platform

import com.boredbutter.vpn.controlplane.DevicePlatform

data class AppPlatformDefaults(
    val devicePlatform: DevicePlatform,
    val platformLabel: String,
    val defaultBaseUrl: String,
    val defaultDeviceName: String,
)

expect fun appPlatformDefaults(): AppPlatformDefaults

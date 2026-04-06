package com.boredbutter.vpn.platform

import com.boredbutter.vpn.controlplane.DevicePlatform
import platform.UIKit.UIDevice

actual fun appPlatformDefaults(): AppPlatformDefaults =
    AppPlatformDefaults(
        devicePlatform = DevicePlatform.IOS,
        platformLabel = UIDevice.currentDevice.systemName() + " " + UIDevice.currentDevice.systemVersion,
        defaultBaseUrl = "http://127.0.0.1:8080",
        defaultDeviceName = UIDevice.currentDevice.name().takeIf { it.isNotBlank() } ?: "ios-device",
    )

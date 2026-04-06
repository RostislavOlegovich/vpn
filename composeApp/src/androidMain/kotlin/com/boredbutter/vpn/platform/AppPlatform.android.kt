package com.boredbutter.vpn.platform

import android.os.Build
import com.boredbutter.vpn.controlplane.DevicePlatform

actual fun appPlatformDefaults(): AppPlatformDefaults =
    AppPlatformDefaults(
        devicePlatform = DevicePlatform.ANDROID,
        platformLabel = "Android ${Build.VERSION.SDK_INT}",
        defaultBaseUrl = "http://10.0.2.2:8080",
        defaultDeviceName = Build.MODEL?.takeIf { it.isNotBlank() } ?: "android-device",
    )

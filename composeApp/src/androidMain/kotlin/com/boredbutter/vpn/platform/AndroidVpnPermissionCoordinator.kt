package com.boredbutter.vpn.platform

import android.content.Intent
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class AndroidVpnPermissionCoordinator {
    private var launcher: ((Intent) -> Unit)? = null
    private var pendingCallback: ((Boolean) -> Unit)? = null

    fun attach(launcher: (Intent) -> Unit) {
        this.launcher = launcher
    }

    fun detach() {
        launcher = null
        pendingCallback?.invoke(false)
        pendingCallback = null
    }

    suspend fun requestPermission(intent: Intent): Boolean =
        suspendCancellableCoroutine { continuation ->
            val currentLauncher = launcher
            if (currentLauncher == null) {
                continuation.resume(false)
                return@suspendCancellableCoroutine
            }

            pendingCallback?.invoke(false)
            pendingCallback = { granted ->
                if (continuation.isActive) {
                    continuation.resume(granted)
                }
            }
            currentLauncher(intent)
            continuation.invokeOnCancellation {
                if (pendingCallback != null) {
                    pendingCallback = null
                }
            }
        }

    fun onPermissionResult(granted: Boolean) {
        val callback = pendingCallback ?: return
        pendingCallback = null
        callback(granted)
    }
}

package com.boredbutter.vpn

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.boredbutter.vpn.di.initKoin
import com.boredbutter.vpn.platform.AndroidVpnPermissionCoordinator
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val vpnPermissionCoordinator: AndroidVpnPermissionCoordinator by inject()
    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        vpnPermissionCoordinator.onPermissionResult(
            granted = result.resultCode == RESULT_OK,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        initKoin {
            androidContext(applicationContext)
        }
        vpnPermissionCoordinator.attach(vpnPermissionLauncher::launch)

        setContent {
            App()
        }
    }

    override fun onDestroy() {
        vpnPermissionCoordinator.detach()
        super.onDestroy()
    }
}

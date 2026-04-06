package com.boredbutter.vpn

import androidx.compose.ui.window.ComposeUIViewController
import com.boredbutter.vpn.di.initKoinIOS

fun MainViewController() = run {
    initKoinIOS()
    ComposeUIViewController {
        App()
    }
}

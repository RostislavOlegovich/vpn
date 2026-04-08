package com.boredbutter.vpn.platform

interface WireGuardConfigExporter {
    fun copyConfig(label: String, configText: String)

    fun exportConfig(label: String, configText: String): String
}

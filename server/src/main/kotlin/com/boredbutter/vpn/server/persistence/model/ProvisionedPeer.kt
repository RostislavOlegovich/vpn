package com.boredbutter.vpn.server.persistence.model

data class ProvisionedPeer(
    val peerId: String,
    val nodeId: String,
    val userId: String,
    val deviceName: String,
    val clientPublicKey: String,
    val clientAddress: String,
    val clientAllowedIps: List<String>,
    val dnsServers: List<String>,
)

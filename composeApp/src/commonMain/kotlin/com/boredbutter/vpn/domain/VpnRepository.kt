package com.boredbutter.vpn.domain

interface VpnRepository {
    suspend fun loadDashboard(session: AppSettings): DashboardData

    suspend fun loadRegions(session: AppSettings): List<VpnRegion>

    suspend fun loadDevices(session: AppSettings): List<VpnDevice>

    suspend fun registerDevice(session: AppSettings): VpnDevice

    suspend fun provision(session: AppSettings): ProvisionedConfig

    suspend fun revokeDevice(session: AppSettings, deviceId: String)
}

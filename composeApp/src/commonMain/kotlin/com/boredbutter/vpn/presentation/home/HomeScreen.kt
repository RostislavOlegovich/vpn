package com.boredbutter.vpn.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.boredbutter.vpn.controlplane.ClientDeviceStatus
import com.boredbutter.vpn.domain.AppSettings
import com.boredbutter.vpn.domain.DashboardData
import com.boredbutter.vpn.domain.ProvisionedConfig
import com.boredbutter.vpn.domain.VpnDevice
import com.boredbutter.vpn.platform.NativeVpnTunnelState
import com.boredbutter.vpn.platform.NativeVpnTunnelStatus
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeScreen() {
    val viewModel = koinViewModel<HomeViewModel>()
    val state by viewModel.state.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                ElevatedCard(
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "VPN control plane",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Overview now stays focused on backend status and core actions. Connection settings live in the Settings tab, while region choice lives in Regions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "This still provisions a WireGuard profile from your current Ktor API. Native tunnel activation can be the next layer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            item {
                SettingsSummaryCard(settings = state.settings)
            }

            item {
                ActionsCard(
                    isLoading = state.isLoading,
                    isRegistering = state.isRegistering,
                    isProvisioning = state.isProvisioning,
                    onRefresh = viewModel::refresh,
                    onRegister = viewModel::registerDevice,
                    onProvision = viewModel::provisionConfig,
                )
            }

            item {
                NativeTunnelCard(
                    status = state.tunnelStatus,
                    hasProvisionedConfig = state.provisionedConfig != null,
                    onConnect = viewModel::connectTunnel,
                    onDisconnect = viewModel::disconnectTunnel,
                )
            }

            if (state.isLoading || state.isRegistering || state.isProvisioning) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            state.errorMessage?.let { error ->
                item {
                    MessageCard(
                        title = "Request failed",
                        body = error,
                        accent = MaterialTheme.colorScheme.errorContainer,
                        onAccent = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }

            state.message?.let { message ->
                item {
                    MessageCard(
                        title = "Status",
                        body = message,
                        accent = MaterialTheme.colorScheme.secondaryContainer,
                        onAccent = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            item {
                DashboardCard(dashboard = state.dashboard)
            }

            item {
                DevicesCard(
                    devices = state.dashboard?.status?.devices.orEmpty(),
                    actionDeviceId = state.actionDeviceId,
                    onRevoke = viewModel::revokeDevice,
                )
            }

            state.provisionedConfig?.let { config ->
                item {
                    ProvisioningCard(config = config)
                }
            }
        }
    }
}

@Composable
private fun SettingsSummaryCard(
    settings: AppSettings?,
) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Current client config",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (settings == null) {
                Text(
                    text = "Settings are still loading.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                InfoLine(label = "Backend", value = settings.baseUrl.ifBlank { "-" })
                InfoLine(label = "User", value = settings.userId.ifBlank { "-" })
                InfoLine(label = "Device", value = settings.deviceName.ifBlank { "-" })
                InfoLine(
                    label = "Preferred region",
                    value = settings.preferredRegionId.ifBlank { "Not selected" },
                )
                InfoLine(label = "Platform", value = settings.platformLabel)
                Text(
                    text = "Edit connection details in the Settings tab.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ActionsCard(
    isLoading: Boolean,
    isRegistering: Boolean,
    isProvisioning: Boolean,
    onRefresh: () -> Unit,
    onRegister: () -> Unit,
    onProvision: () -> Unit,
) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Actions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onRefresh,
                    modifier = Modifier.weight(1f),
                    enabled = !isLoading && !isRegistering && !isProvisioning,
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.heightIn(max = 18.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text("Refresh")
                    }
                }
                OutlinedButton(
                    onClick = onRegister,
                    modifier = Modifier.weight(1f),
                    enabled = !isLoading && !isRegistering && !isProvisioning,
                ) {
                    Text(if (isRegistering) "Registering..." else "Register")
                }
                Button(
                    onClick = onProvision,
                    modifier = Modifier.weight(1f),
                    enabled = !isLoading && !isRegistering && !isProvisioning,
                ) {
                    Text(if (isProvisioning) "Working..." else "Provision")
                }
            }
        }
    }
}

@Composable
private fun DashboardCard(
    dashboard: DashboardData?,
) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Snapshot",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (dashboard == null) {
                Text(
                    text = "No data yet. Use Refresh to pull profile, regions, and VPN status from the backend.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                InfoLine(label = "Display name", value = dashboard.profile.displayName)
                InfoLine(label = "Plan", value = dashboard.profile.planName)
                InfoLine(label = "VPN enabled", value = if (dashboard.profile.vpnEnabled) "Yes" else "No")
                InfoLine(label = "Active devices", value = dashboard.status.activeDevices.toString())
                InfoLine(label = "Regions", value = dashboard.regions.size.toString())
                InfoLine(label = "Devices in status feed", value = dashboard.status.devices.size.toString())
            }
        }
    }
}

@Composable
private fun DevicesCard(
    devices: List<VpnDevice>,
    actionDeviceId: String?,
    onRevoke: (String) -> Unit,
) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Devices",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (devices.isEmpty()) {
                Text(
                    text = "No devices registered yet. Use Register or Provision to create the first one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                devices.forEach { device ->
                    DeviceItem(
                        device = device,
                        isBusy = actionDeviceId == device.id,
                        onRevoke = onRevoke,
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceItem(
    device: VpnDevice,
    isBusy: Boolean,
    onRevoke: (String) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = device.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            InfoLine(label = "Status", value = device.status.toString())
            InfoLine(label = "Platform", value = device.platform.toString())
            InfoLine(label = "Region", value = device.assignedRegion ?: device.preferredRegion ?: "-")
            InfoLine(label = "Node", value = device.assignedNodeId ?: "-")
            if (device.status != ClientDeviceStatus.REVOKED) {
                OutlinedButton(
                    onClick = { onRevoke(device.id) },
                    enabled = !isBusy,
                ) {
                    Text(if (isBusy) "Revoking..." else "Revoke")
                }
            }
        }
    }
}

@Composable
private fun ProvisioningCard(
    config: ProvisionedConfig,
) {
    val viewModel = koinViewModel<HomeViewModel>()
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Provisioned profile",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            InfoLine(label = "Endpoint", value = config.endpoint)
            InfoLine(label = "Region", value = config.regionId)
            InfoLine(label = "Node", value = config.nodeId)
            InfoLine(label = "Address", value = config.clientAddress)
            InfoLine(label = "Keepalive", value = "${config.keepaliveSeconds}s")
            InfoLine(label = "DNS", value = config.dnsServers.joinToString())
            InfoLine(label = "Allowed IPs", value = config.allowedIps.joinToString())
            InfoLine(label = "Client public key", value = config.clientPublicKey)

            Text(
                text = "Generated client config",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Export a .conf file to WireGuard or Files. Copy is still available for inspection and debugging.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(onClick = viewModel::exportProvisionedConfig) {
                    Text("Export .conf")
                }
                OutlinedButton(onClick = viewModel::copyProvisionedConfig) {
                    Text("Copy config")
                }
            }
            SelectionContainer {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                        )
                        .padding(14.dp),
                ) {
                    Text(
                        text = config.clientConfigTemplate,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun NativeTunnelCard(
    status: NativeVpnTunnelStatus,
    hasProvisionedConfig: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val canConnect = hasProvisionedConfig &&
        !status.isBusy &&
        status.state != NativeVpnTunnelState.Connected &&
        status.state != NativeVpnTunnelState.Unsupported
    val canDisconnect = !status.isBusy &&
        status.state == NativeVpnTunnelState.Connected

    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Native tunnel",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            InfoLine(label = "State", value = status.state.name)
            Text(
                text = status.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!hasProvisionedConfig) {
                Text(
                    text = "Provision a profile first. Android can then connect directly in-app using that WireGuard config.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onConnect,
                    enabled = canConnect,
                ) {
                    Text(
                        when (status.state) {
                            NativeVpnTunnelState.RequestingPermission -> "Permission..."
                            NativeVpnTunnelState.Connecting -> "Connecting..."
                            else -> "Connect"
                        }
                    )
                }
                OutlinedButton(
                    onClick = onDisconnect,
                    enabled = canDisconnect,
                ) {
                    Text(
                        if (status.state == NativeVpnTunnelState.Disconnecting) {
                            "Disconnecting..."
                        } else {
                            "Disconnect"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageCard(
    title: String,
    body: String,
    accent: androidx.compose.ui.graphics.Color,
    onAccent: androidx.compose.ui.graphics.Color,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = accent,
            contentColor = onAccent,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun InfoLine(
    label: String,
    value: String,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

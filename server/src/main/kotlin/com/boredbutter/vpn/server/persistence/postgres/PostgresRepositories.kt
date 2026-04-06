package com.boredbutter.vpn.server.persistence.postgres

import com.boredbutter.vpn.controlplane.ClientDevice
import com.boredbutter.vpn.controlplane.ClientDeviceStatus
import com.boredbutter.vpn.controlplane.DevicePlatform
import com.boredbutter.vpn.controlplane.VpnNode
import com.boredbutter.vpn.controlplane.VpnNodeStatus
import com.boredbutter.vpn.server.persistence.model.ProvisionedPeer
import com.boredbutter.vpn.server.persistence.repository.DeviceRepository
import com.boredbutter.vpn.server.persistence.repository.NodeRepository
import com.boredbutter.vpn.server.persistence.repository.PeerRepository
import com.boredbutter.vpn.server.persistence.withConnection
import com.boredbutter.vpn.server.support.slugify
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.sql.DataSource

private val json = Json { explicitNulls = false }
private val stringListSerializer = ListSerializer(String.serializer())

class PostgresNodeRepository(
    private val dataSource: DataSource,
) : NodeRepository {
    override fun count(): Int =
        dataSource.withConnection { connection ->
            connection.prepareStatement("SELECT COUNT(*) FROM vpn_nodes").use { statement ->
                statement.executeQuery().use { result ->
                    result.next()
                    result.getInt(1)
                }
            }
        }

    override fun list(): List<VpnNode> =
        dataSource.withConnection { connection ->
            connection.prepareStatement(
                """
                SELECT n.id, n.node_name, n.region, n.public_host, n.public_key, n.port, n.subnet_cidr,
                       n.interface_name, n.dns_servers_json, n.health_endpoint, n.status,
                       COUNT(p.peer_id) AS allocated_peers
                FROM vpn_nodes n
                LEFT JOIN provisioned_peers p ON p.node_id = n.id
                GROUP BY n.id, n.node_name, n.region, n.public_host, n.public_key, n.port, n.subnet_cidr,
                         n.interface_name, n.dns_servers_json, n.health_endpoint, n.status
                """
            ).use { statement ->
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            add(result.toVpnNode())
                        }
                    }
                }
            }
        }

    override fun findById(nodeId: String): VpnNode? =
        dataSource.withConnection { connection ->
            connection.prepareStatement(
                """
                SELECT n.id, n.node_name, n.region, n.public_host, n.public_key, n.port, n.subnet_cidr,
                       n.interface_name, n.dns_servers_json, n.health_endpoint, n.status,
                       COUNT(p.peer_id) AS allocated_peers
                FROM vpn_nodes n
                LEFT JOIN provisioned_peers p ON p.node_id = n.id
                WHERE n.id = ?
                GROUP BY n.id, n.node_name, n.region, n.public_host, n.public_key, n.port, n.subnet_cidr,
                         n.interface_name, n.dns_servers_json, n.health_endpoint, n.status
                """
            ).use { statement ->
                statement.setString(1, nodeId)
                statement.executeQuery().use { result ->
                    if (result.next()) result.toVpnNode() else null
                }
            }
        }

    override fun findByNodeNameOrPublicHost(nodeName: String, publicHost: String): VpnNode? =
        dataSource.withConnection { connection ->
            connection.prepareStatement(
                """
                SELECT n.id, n.node_name, n.region, n.public_host, n.public_key, n.port, n.subnet_cidr,
                       n.interface_name, n.dns_servers_json, n.health_endpoint, n.status,
                       COUNT(p.peer_id) AS allocated_peers
                FROM vpn_nodes n
                LEFT JOIN provisioned_peers p ON p.node_id = n.id
                WHERE LOWER(n.node_name) = LOWER(?) OR LOWER(n.public_host) = LOWER(?)
                GROUP BY n.id, n.node_name, n.region, n.public_host, n.public_key, n.port, n.subnet_cidr,
                         n.interface_name, n.dns_servers_json, n.health_endpoint, n.status
                LIMIT 1
                """
            ).use { statement ->
                statement.setString(1, nodeName)
                statement.setString(2, publicHost)
                statement.executeQuery().use { result ->
                    if (result.next()) result.toVpnNode() else null
                }
            }
        }

    override fun save(node: VpnNode): VpnNode {
        dataSource.withConnection { connection ->
            connection.prepareStatement(
                """
                INSERT INTO vpn_nodes (
                    id, node_name, region, public_host, public_key, port, subnet_cidr,
                    interface_name, dns_servers_json, health_endpoint, status
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET
                    node_name = EXCLUDED.node_name,
                    region = EXCLUDED.region,
                    public_host = EXCLUDED.public_host,
                    public_key = EXCLUDED.public_key,
                    port = EXCLUDED.port,
                    subnet_cidr = EXCLUDED.subnet_cidr,
                    interface_name = EXCLUDED.interface_name,
                    dns_servers_json = EXCLUDED.dns_servers_json,
                    health_endpoint = EXCLUDED.health_endpoint,
                    status = EXCLUDED.status
                """
            ).use { statement ->
                statement.setString(1, node.id)
                statement.setString(2, node.nodeName)
                statement.setString(3, node.region)
                statement.setString(4, node.publicHost)
                statement.setString(5, node.publicKey)
                statement.setInt(6, node.port)
                statement.setString(7, node.subnetCidr)
                statement.setString(8, node.interfaceName)
                statement.setString(9, encodeList(node.dnsServers))
                statement.setString(10, node.healthEndpoint)
                statement.setString(11, node.status.name)
                statement.executeUpdate()
            }
        }
        return findById(node.id) ?: node
    }

    override fun nextId(nodeName: String): String =
        "${nodeName.slugify()}-${UUID.randomUUID()}"
}

class PostgresDeviceRepository(
    private val dataSource: DataSource,
) : DeviceRepository {
    override fun listByUser(userId: String): List<ClientDevice> =
        dataSource.withConnection { connection ->
            connection.prepareStatement(
                """
                SELECT device_id, user_id, device_name, platform, status, preferred_region,
                       assigned_peer_id, assigned_node_id, assigned_region, last_provisioned_at_iso
                FROM client_devices
                WHERE user_id = ?
                """
            ).use { statement ->
                statement.setString(1, userId)
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            add(result.toClientDevice())
                        }
                    }
                }
            }
        }

    override fun findById(deviceId: String): ClientDevice? =
        dataSource.withConnection { connection ->
            connection.prepareStatement(
                """
                SELECT device_id, user_id, device_name, platform, status, preferred_region,
                       assigned_peer_id, assigned_node_id, assigned_region, last_provisioned_at_iso
                FROM client_devices
                WHERE device_id = ?
                """
            ).use { statement ->
                statement.setString(1, deviceId)
                statement.executeQuery().use { result ->
                    if (result.next()) result.toClientDevice() else null
                }
            }
        }

    override fun findByUserAndName(userId: String, deviceName: String): ClientDevice? =
        dataSource.withConnection { connection ->
            connection.prepareStatement(
                """
                SELECT device_id, user_id, device_name, platform, status, preferred_region,
                       assigned_peer_id, assigned_node_id, assigned_region, last_provisioned_at_iso
                FROM client_devices
                WHERE user_id = ? AND LOWER(device_name) = LOWER(?)
                LIMIT 1
                """
            ).use { statement ->
                statement.setString(1, userId)
                statement.setString(2, deviceName)
                statement.executeQuery().use { result ->
                    if (result.next()) result.toClientDevice() else null
                }
            }
        }

    override fun save(device: ClientDevice): ClientDevice {
        dataSource.withConnection { connection ->
            connection.prepareStatement(
                """
                INSERT INTO client_devices (
                    device_id, user_id, device_name, platform, status, preferred_region,
                    assigned_peer_id, assigned_node_id, assigned_region, last_provisioned_at_iso
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (device_id) DO UPDATE SET
                    user_id = EXCLUDED.user_id,
                    device_name = EXCLUDED.device_name,
                    platform = EXCLUDED.platform,
                    status = EXCLUDED.status,
                    preferred_region = EXCLUDED.preferred_region,
                    assigned_peer_id = EXCLUDED.assigned_peer_id,
                    assigned_node_id = EXCLUDED.assigned_node_id,
                    assigned_region = EXCLUDED.assigned_region,
                    last_provisioned_at_iso = EXCLUDED.last_provisioned_at_iso
                """
            ).use { statement ->
                statement.setString(1, device.deviceId)
                statement.setString(2, device.userId)
                statement.setString(3, device.deviceName)
                statement.setString(4, device.platform.name)
                statement.setString(5, device.status.name)
                statement.setString(6, device.preferredRegion)
                statement.setString(7, device.assignedPeerId)
                statement.setString(8, device.assignedNodeId)
                statement.setString(9, device.assignedRegion)
                statement.setString(10, device.lastProvisionedAtIso)
                statement.executeUpdate()
            }
        }
        return findById(device.deviceId) ?: device
    }

    override fun nextId(): String = "device-${UUID.randomUUID()}"
}

class PostgresPeerRepository(
    private val dataSource: DataSource,
) : PeerRepository {
    override fun count(): Int =
        dataSource.withConnection { connection ->
            connection.prepareStatement("SELECT COUNT(*) FROM provisioned_peers").use { statement ->
                statement.executeQuery().use { result ->
                    result.next()
                    result.getInt(1)
                }
            }
        }

    override fun list(): List<ProvisionedPeer> =
        dataSource.withConnection { connection ->
            connection.prepareStatement(
                """
                SELECT peer_id, node_id, user_id, device_name, client_public_key, client_address,
                       client_allowed_ips_json, dns_servers_json
                FROM provisioned_peers
                """
            ).use { statement ->
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            add(result.toProvisionedPeer())
                        }
                    }
                }
            }
        }

    override fun findById(peerId: String): ProvisionedPeer? =
        dataSource.withConnection { connection ->
            connection.prepareStatement(
                """
                SELECT peer_id, node_id, user_id, device_name, client_public_key, client_address,
                       client_allowed_ips_json, dns_servers_json
                FROM provisioned_peers
                WHERE peer_id = ?
                """
            ).use { statement ->
                statement.setString(1, peerId)
                statement.executeQuery().use { result ->
                    if (result.next()) result.toProvisionedPeer() else null
                }
            }
        }

    override fun findByUserAndDevice(userId: String, deviceName: String): ProvisionedPeer? =
        dataSource.withConnection { connection ->
            connection.prepareStatement(
                """
                SELECT peer_id, node_id, user_id, device_name, client_public_key, client_address,
                       client_allowed_ips_json, dns_servers_json
                FROM provisioned_peers
                WHERE user_id = ? AND LOWER(device_name) = LOWER(?)
                LIMIT 1
                """
            ).use { statement ->
                statement.setString(1, userId)
                statement.setString(2, deviceName)
                statement.executeQuery().use { result ->
                    if (result.next()) result.toProvisionedPeer() else null
                }
            }
        }

    override fun listByNode(nodeId: String): List<ProvisionedPeer> =
        dataSource.withConnection { connection ->
            connection.prepareStatement(
                """
                SELECT peer_id, node_id, user_id, device_name, client_public_key, client_address,
                       client_allowed_ips_json, dns_servers_json
                FROM provisioned_peers
                WHERE node_id = ?
                """
            ).use { statement ->
                statement.setString(1, nodeId)
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            add(result.toProvisionedPeer())
                        }
                    }
                }
            }
        }

    override fun save(peer: ProvisionedPeer): ProvisionedPeer {
        dataSource.withConnection { connection ->
            connection.prepareStatement(
                """
                INSERT INTO provisioned_peers (
                    peer_id, node_id, user_id, device_name, client_public_key, client_address,
                    client_allowed_ips_json, dns_servers_json
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (peer_id) DO UPDATE SET
                    node_id = EXCLUDED.node_id,
                    user_id = EXCLUDED.user_id,
                    device_name = EXCLUDED.device_name,
                    client_public_key = EXCLUDED.client_public_key,
                    client_address = EXCLUDED.client_address,
                    client_allowed_ips_json = EXCLUDED.client_allowed_ips_json,
                    dns_servers_json = EXCLUDED.dns_servers_json
                """
            ).use { statement ->
                statement.setString(1, peer.peerId)
                statement.setString(2, peer.nodeId)
                statement.setString(3, peer.userId)
                statement.setString(4, peer.deviceName)
                statement.setString(5, peer.clientPublicKey)
                statement.setString(6, peer.clientAddress)
                statement.setString(7, encodeList(peer.clientAllowedIps))
                statement.setString(8, encodeList(peer.dnsServers))
                statement.executeUpdate()
            }
        }
        return findById(peer.peerId) ?: peer
    }

    override fun delete(peerId: String): Boolean =
        dataSource.withConnection { connection ->
            connection.prepareStatement("DELETE FROM provisioned_peers WHERE peer_id = ?").use { statement ->
                statement.setString(1, peerId)
                statement.executeUpdate() > 0
            }
        }

    override fun nextId(): String = "peer-${UUID.randomUUID()}"
}

private fun java.sql.ResultSet.toVpnNode(): VpnNode =
    VpnNode(
        id = getString("id"),
        nodeName = getString("node_name"),
        region = getString("region"),
        publicHost = getString("public_host"),
        publicKey = getString("public_key"),
        port = getInt("port"),
        subnetCidr = getString("subnet_cidr"),
        interfaceName = getString("interface_name"),
        dnsServers = decodeList(getString("dns_servers_json")),
        healthEndpoint = getString("health_endpoint"),
        status = VpnNodeStatus.valueOf(getString("status")),
        allocatedPeers = getInt("allocated_peers"),
    )

private fun java.sql.ResultSet.toClientDevice(): ClientDevice =
    ClientDevice(
        deviceId = getString("device_id"),
        userId = getString("user_id"),
        deviceName = getString("device_name"),
        platform = DevicePlatform.valueOf(getString("platform")),
        status = ClientDeviceStatus.valueOf(getString("status")),
        preferredRegion = getString("preferred_region"),
        assignedPeerId = getString("assigned_peer_id"),
        assignedNodeId = getString("assigned_node_id"),
        assignedRegion = getString("assigned_region"),
        lastProvisionedAtIso = getString("last_provisioned_at_iso"),
    )

private fun java.sql.ResultSet.toProvisionedPeer(): ProvisionedPeer =
    ProvisionedPeer(
        peerId = getString("peer_id"),
        nodeId = getString("node_id"),
        userId = getString("user_id"),
        deviceName = getString("device_name"),
        clientPublicKey = getString("client_public_key"),
        clientAddress = getString("client_address"),
        clientAllowedIps = decodeList(getString("client_allowed_ips_json")),
        dnsServers = decodeList(getString("dns_servers_json")),
    )

private fun encodeList(values: List<String>): String =
    json.encodeToString(stringListSerializer, values)

private fun decodeList(value: String): List<String> =
    json.decodeFromString(stringListSerializer, value)

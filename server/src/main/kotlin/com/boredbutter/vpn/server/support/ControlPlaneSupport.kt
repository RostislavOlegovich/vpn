package com.boredbutter.vpn.server.support

import com.boredbutter.vpn.controlplane.VpnDefaults
import com.boredbutter.vpn.controlplane.VpnNode

fun requireText(value: String, fieldName: String): String =
    value.trim().takeIf(String::isNotEmpty)
        ?: throw IllegalArgumentException("$fieldName must not be blank")

fun titleize(value: String): String =
    value
        .split('-', '_', ' ')
        .filter(String::isNotEmpty)
        .joinToString(" ") { token ->
            token.replaceFirstChar { character ->
                if (character.isLowerCase()) character.titlecase() else character.toString()
            }
        }
        .ifEmpty { value }

fun normalizeDnsServers(defaultDnsServers: List<String>, rawDnsServers: List<String>?): List<String> =
    rawDnsServers
        ?.map(String::trim)
        ?.filter(String::isNotEmpty)
        ?.takeIf { it.isNotEmpty() }
        ?: defaultDnsServers

fun normalizeAllowedIps(rawAllowedIps: List<String>): List<String> =
    rawAllowedIps
        .map(String::trim)
        .filter(String::isNotEmpty)
        .ifEmpty { listOf("0.0.0.0/0", "::/0") }

fun VpnNode.withAllocatedPeers(peerCount: Int): VpnNode =
    copy(allocatedPeers = peerCount)

fun String.slugify(): String =
    lowercase()
        .map { char -> if (char.isLetterOrDigit()) char else '-' }
        .joinToString("")
        .trim('-')
        .ifEmpty { "node" }

fun validateCidr(cidr: String) {
    parseCidr(cidr)
}

fun allocateClientAddress(subnetCidr: String, hostOffset: Long, mask: Int = 32): String {
    val parsed = parseCidr(subnetCidr)
    require(hostOffset in 1..parsed.maxUsableHostOffset) { "Subnet $subnetCidr is exhausted" }
    return "${longToIpv4(parsed.networkBase + hostOffset)}/$mask"
}

fun buildClientConfigTemplate(
    node: VpnNode,
    clientAddress: String,
    allowedIps: List<String>,
    dnsServers: List<String>,
): String =
    """
    [Interface]
    PrivateKey = <generate-on-device>
    Address = $clientAddress
    DNS = ${dnsServers.joinToString(", ")}

    [Peer]
    PublicKey = ${node.publicKey}
    AllowedIPs = ${allowedIps.joinToString(", ")}
    Endpoint = ${node.publicHost}:${node.port}
    PersistentKeepalive = ${VpnDefaults.keepaliveSeconds}
    """.trimIndent()

private data class ParsedCidr(
    val networkBase: Long,
    val prefix: Int,
) {
    val hostBits: Int = 32 - prefix
    val maxUsableHostOffset: Long = (1L shl hostBits) - 2
}

private fun parseCidr(cidr: String): ParsedCidr {
    val parts = cidr.trim().split("/", limit = 2)
    require(parts.size == 2) { "subnetCidr must be in IPv4 CIDR form, for example 10.80.0.0/24" }

    val prefix = parts[1].toIntOrNull()
        ?: throw IllegalArgumentException("CIDR prefix must be a number")
    require(prefix in 16..30) { "Only IPv4 pools between /16 and /30 are supported in this scaffold" }

    val ipValue = ipv4ToLong(parts[0])
    val mask = ((0xffffffffL shl (32 - prefix)) and 0xffffffffL)
    return ParsedCidr(networkBase = ipValue and mask, prefix = prefix)
}

private fun ipv4ToLong(ipv4: String): Long {
    val octets = ipv4.split(".")
    require(octets.size == 4) { "IPv4 address must contain four octets" }

    return octets.fold(0L) { acc, octet ->
        val value = octet.toIntOrNull()
            ?: throw IllegalArgumentException("IPv4 octets must be numeric")
        require(value in 0..255) { "IPv4 octets must be within 0..255" }
        (acc shl 8) + value
    }
}

private fun longToIpv4(value: Long): String =
    listOf(24, 16, 8, 0)
        .joinToString(".") { shift -> ((value shr shift) and 0xff).toString() }

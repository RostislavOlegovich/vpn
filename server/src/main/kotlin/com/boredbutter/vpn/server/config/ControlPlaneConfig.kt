package com.boredbutter.vpn.server.config

import com.boredbutter.vpn.SERVER_PORT
import com.boredbutter.vpn.controlplane.VpnDefaults

enum class PersistenceMode {
    IN_MEMORY,
    POSTGRES,
}

data class DatabaseConfig(
    val jdbcUrl: String,
    val username: String,
    val password: String,
)

data class ControlPlaneConfig(
    val serviceName: String,
    val controlPlaneBaseUrl: String,
    val defaultDnsServers: List<String>,
    val persistenceMode: PersistenceMode,
    val databaseConfig: DatabaseConfig?,
    val supportedProtocol: String = VpnDefaults.protocol,
) {
    companion object {
        fun fromEnvironment(): ControlPlaneConfig {
            val defaultBaseUrl = "http://localhost:$SERVER_PORT"
            val persistenceMode = when (
                System.getenv("PERSISTENCE_MODE")
                    ?.trim()
                    ?.uppercase()
            ) {
                "POSTGRES" -> PersistenceMode.POSTGRES
                else -> PersistenceMode.IN_MEMORY
            }

            val databaseConfig = if (persistenceMode == PersistenceMode.POSTGRES) {
                DatabaseConfig(
                    jdbcUrl = env("DATABASE_JDBC_URL"),
                    username = env("DATABASE_USERNAME"),
                    password = env("DATABASE_PASSWORD"),
                )
            } else {
                null
            }

            return ControlPlaneConfig(
                serviceName = System.getenv("VPN_SERVICE_NAME")
                    ?.trim()
                    ?.takeIf(String::isNotEmpty)
                    ?: "VPN Control Plane",
                controlPlaneBaseUrl = System.getenv("CONTROL_PLANE_BASE_URL")
                    ?.trim()
                    ?.removeSuffix("/")
                    ?.takeIf(String::isNotEmpty)
                    ?: defaultBaseUrl,
                defaultDnsServers = System.getenv("VPN_DEFAULT_DNS")
                    ?.split(',')
                    ?.map(String::trim)
                    ?.filter(String::isNotEmpty)
                    ?.takeIf { it.isNotEmpty() }
                    ?: listOf("1.1.1.1", "1.0.0.1"),
                persistenceMode = persistenceMode,
                databaseConfig = databaseConfig,
            )
        }

        private fun env(name: String): String =
            System.getenv(name)
                ?.trim()
                ?.takeIf(String::isNotEmpty)
                ?: throw IllegalStateException("Environment variable $name is required when persistence is POSTGRES")
    }
}

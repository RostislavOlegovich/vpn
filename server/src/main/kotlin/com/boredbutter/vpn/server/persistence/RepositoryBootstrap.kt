package com.boredbutter.vpn.server.persistence

import com.boredbutter.vpn.server.config.ControlPlaneConfig
import com.boredbutter.vpn.server.config.DatabaseConfig
import com.boredbutter.vpn.server.config.PersistenceMode
import com.boredbutter.vpn.server.persistence.inmemory.InMemoryDeviceRepository
import com.boredbutter.vpn.server.persistence.inmemory.InMemoryNodeRepository
import com.boredbutter.vpn.server.persistence.inmemory.InMemoryPeerRepository
import com.boredbutter.vpn.server.persistence.postgres.PostgresDeviceRepository
import com.boredbutter.vpn.server.persistence.postgres.PostgresNodeRepository
import com.boredbutter.vpn.server.persistence.postgres.PostgresPeerRepository
import com.boredbutter.vpn.server.persistence.repository.DeviceRepository
import com.boredbutter.vpn.server.persistence.repository.NodeRepository
import com.boredbutter.vpn.server.persistence.repository.PeerRepository
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import java.io.Closeable
import java.sql.Connection
import javax.sql.DataSource

data class RepositoryBundle(
    val nodeRepository: NodeRepository,
    val deviceRepository: DeviceRepository,
    val peerRepository: PeerRepository,
    val closeable: Closeable? = null,
)

fun buildRepositoryBundle(config: ControlPlaneConfig): RepositoryBundle =
    when (config.persistenceMode) {
        PersistenceMode.IN_MEMORY -> RepositoryBundle(
            nodeRepository = InMemoryNodeRepository(),
            deviceRepository = InMemoryDeviceRepository(),
            peerRepository = InMemoryPeerRepository(),
        )

        PersistenceMode.POSTGRES -> {
            val databaseConfig = config.databaseConfig
                ?: throw IllegalStateException("Database config must be present for POSTGRES mode")
            val dataSource = createDataSource(databaseConfig)
            initializeSchema(dataSource)
            RepositoryBundle(
                nodeRepository = PostgresNodeRepository(dataSource),
                deviceRepository = PostgresDeviceRepository(dataSource),
                peerRepository = PostgresPeerRepository(dataSource),
                closeable = dataSource,
            )
        }
    }

private fun createDataSource(config: DatabaseConfig): HikariDataSource =
    HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = config.jdbcUrl
            username = config.username
            password = config.password
            maximumPoolSize = 5
            minimumIdle = 1
            poolName = "vpn-control-plane"
            isAutoCommit = true
            validate()
        }
    )

private fun initializeSchema(dataSource: DataSource) {
    val statements = loadSchemaSql()
        .split(';')
        .map(String::trim)
        .filter(String::isNotEmpty)

    dataSource.connection.use { connection ->
        connection.autoCommit = false
        try {
            statements.forEach { sql -> connection.createStatement().use { it.execute(sql) } }
            connection.commit()
        } catch (error: Exception) {
            connection.rollback()
            throw error
        }
    }
}

private fun loadSchemaSql(): String =
    object {}.javaClass.classLoader
        .getResourceAsStream("db/schema.sql")
        ?.bufferedReader()
        ?.use { it.readText() }
        ?: throw IllegalStateException("db/schema.sql resource is missing")

inline fun <T> DataSource.withConnection(block: (Connection) -> T): T =
    connection.use(block)

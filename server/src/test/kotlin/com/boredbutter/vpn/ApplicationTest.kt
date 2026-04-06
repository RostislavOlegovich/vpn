package com.boredbutter.vpn

import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ApplicationTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun testOverviewAndHealth() = testApplication {
        application {
            module()
        }

        val overviewResponse = client.get("/")
        assertEquals(HttpStatusCode.OK, overviewResponse.status)
        val overview = overviewResponse.jsonObject(json)
        assertEquals("wireguard", overview.getValue("supportedProtocol").jsonPrimitive.content)
        assertTrue(overview.getValue("routes").jsonArray.isNotEmpty())

        val healthResponse = client.get("/api/v1/system/health")
        assertEquals(HttpStatusCode.OK, healthResponse.status)
        val health = healthResponse.jsonObject(json)
        assertEquals("ok", health.getValue("status").jsonPrimitive.content)
        assertEquals("0", health.getValue("registeredNodes").jsonPrimitive.content)
    }

    @Test
    fun testClientAdminAndNodeFlow() = testApplication {
        application {
            module()
        }

        val registerResponse = client.post("/api/v1/node/register") {
            contentType(ContentType.Application.Json)
            setBody(
                """
                {
                  "nodeName": "fra-1",
                  "region": "eu-central",
                  "publicHost": "fra.example.com",
                  "publicKey": "server-public-key",
                  "port": 51820,
                  "subnetCidr": "10.90.0.0/24",
                  "interfaceName": "wg0",
                  "dnsServers": ["1.1.1.1", "9.9.9.9"]
                }
                """.trimIndent()
            )
        }
        assertEquals(HttpStatusCode.Created, registerResponse.status)
        val nodeId = registerResponse.jsonObject(json).getValue("id").jsonPrimitive.content

        val regionsResponse = client.get("/api/v1/client/regions")
        assertEquals(HttpStatusCode.OK, regionsResponse.status)
        val regions = regionsResponse.jsonObject(json).getValue("regions").jsonArray
        assertEquals(1, regions.size)
        assertEquals("eu-central", regions.first().jsonObject.getValue("regionId").jsonPrimitive.content)

        val registerDeviceResponse = client.post("/api/v1/client/devices") {
            contentType(ContentType.Application.Json)
            setBody(
                """
                {
                  "userId": "user-42",
                  "deviceName": "pixel-9",
                  "platform": "ANDROID",
                  "preferredRegion": "eu-central"
                }
                """.trimIndent()
            )
        }
        assertEquals(HttpStatusCode.Created, registerDeviceResponse.status)
        val deviceId = registerDeviceResponse.jsonObject(json).getValue("deviceId").jsonPrimitive.content

        val provisionResponse = client.post("/api/v1/client/vpn/provision") {
            contentType(ContentType.Application.Json)
            setBody(
                """
                {
                  "userId": "user-42",
                  "deviceName": "pixel-9",
                  "clientPublicKey": "client-public-key",
                  "devicePlatform": "ANDROID",
                  "preferredRegion": "eu-central",
                  "allowedIps": ["0.0.0.0/0", "::/0"]
                }
                """.trimIndent()
            )
        }
        assertEquals(HttpStatusCode.Created, provisionResponse.status)
        val provision = provisionResponse.jsonObject(json)
        assertEquals(nodeId, provision.getValue("nodeId").jsonPrimitive.content)
        assertEquals("eu-central", provision.getValue("regionId").jsonPrimitive.content)
        assertEquals("10.90.0.10/32", provision.getValue("clientAddress").jsonPrimitive.content)
        assertTrue(
            provision.getValue("clientConfigTemplate").jsonPrimitive.content.contains("Endpoint = fra.example.com:51820")
        )

        val devicesResponse = client.get("/api/v1/client/devices") {
            header("X-Debug-User-Id", "user-42")
        }
        assertEquals(HttpStatusCode.OK, devicesResponse.status)
        val devices = devicesResponse.jsonObject(json).getValue("devices").jsonArray
        assertEquals(1, devices.size)
        assertEquals(deviceId, devices.first().jsonObject.getValue("deviceId").jsonPrimitive.content)
        assertEquals("PROVISIONED", devices.first().jsonObject.getValue("status").jsonPrimitive.content)

        val vpnStatusResponse = client.get("/api/v1/client/vpn/status") {
            header("X-Debug-User-Id", "user-42")
        }
        assertEquals(HttpStatusCode.OK, vpnStatusResponse.status)
        assertEquals("1", vpnStatusResponse.jsonObject(json).getValue("activeDevices").jsonPrimitive.content)

        val adminPeersResponse = client.get("/api/v1/admin/peers")
        assertEquals(HttpStatusCode.OK, adminPeersResponse.status)
        val adminPeers = adminPeersResponse.jsonObject(json).getValue("peers").jsonArray
        assertEquals(1, adminPeers.size)
        assertEquals("eu-central", adminPeers.first().jsonObject.getValue("regionId").jsonPrimitive.content)

        val syncResponse = client.get("/api/v1/node/$nodeId/sync")
        assertEquals(HttpStatusCode.OK, syncResponse.status)
        val sync = syncResponse.jsonObject(json)
        assertEquals("wg0", sync.getValue("interfaceName").jsonPrimitive.content)
        val peers = sync.getValue("peers").jsonArray
        assertEquals(1, peers.size)
        assertEquals(
            "10.90.0.10/32",
            peers.first().jsonObject.getValue("clientAddress").jsonPrimitive.content,
        )

        val revokeResponse = client.delete("/api/v1/client/devices/$deviceId") {
            header("X-Debug-User-Id", "user-42")
        }
        assertEquals(HttpStatusCode.OK, revokeResponse.status)
        assertEquals("true", revokeResponse.jsonObject(json).getValue("revoked").jsonPrimitive.content)

        val adminPeersAfterRevoke = client.get("/api/v1/admin/peers")
        assertEquals(0, adminPeersAfterRevoke.jsonObject(json).getValue("peers").jsonArray.size)
    }
}

private suspend fun HttpResponse.jsonObject(json: Json) =
    json.parseToJsonElement(bodyAsText()).jsonObject

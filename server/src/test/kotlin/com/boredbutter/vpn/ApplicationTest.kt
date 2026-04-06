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

        val healthResponse = client.get("/api/v1/health")
        assertEquals(HttpStatusCode.OK, healthResponse.status)
        val health = healthResponse.jsonObject(json)
        assertEquals("ok", health.getValue("status").jsonPrimitive.content)
        assertEquals("0", health.getValue("registeredNodes").jsonPrimitive.content)
    }

    @Test
    fun testRegisterProvisionAndSyncFlow() = testApplication {
        application {
            module()
        }

        val registerResponse = client.post("/api/v1/nodes/register") {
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

        val provisionResponse = client.post("/api/v1/peers/provision") {
            contentType(ContentType.Application.Json)
            setBody(
                """
                {
                  "userId": "user-42",
                  "deviceName": "pixel-9",
                  "clientPublicKey": "client-public-key",
                  "preferredNodeId": "$nodeId",
                  "allowedIps": ["0.0.0.0/0", "::/0"]
                }
                """.trimIndent()
            )
        }
        assertEquals(HttpStatusCode.Created, provisionResponse.status)
        val provision = provisionResponse.jsonObject(json)
        assertEquals(nodeId, provision.getValue("nodeId").jsonPrimitive.content)
        assertEquals("10.90.0.10/32", provision.getValue("clientAddress").jsonPrimitive.content)
        assertTrue(
            provision.getValue("clientConfigTemplate").jsonPrimitive.content.contains("Endpoint = fra.example.com:51820")
        )

        val syncResponse = client.get("/api/v1/nodes/$nodeId/sync")
        assertEquals(HttpStatusCode.OK, syncResponse.status)
        val sync = syncResponse.jsonObject(json)
        assertEquals("wg0", sync.getValue("interfaceName").jsonPrimitive.content)
        val peers = sync.getValue("peers").jsonArray
        assertEquals(1, peers.size)
        assertEquals(
            "10.90.0.10/32",
            peers.first().jsonObject.getValue("clientAddress").jsonPrimitive.content,
        )
    }
}

private suspend fun HttpResponse.jsonObject(json: Json) =
    json.parseToJsonElement(bodyAsText()).jsonObject

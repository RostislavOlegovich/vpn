package com.boredbutter.vpn.data

import com.boredbutter.vpn.controlplane.ClientDevice
import com.boredbutter.vpn.controlplane.ClientDeviceDeletionResponse
import com.boredbutter.vpn.controlplane.ClientDeviceRegistrationRequest
import com.boredbutter.vpn.controlplane.ClientDevicesResponse
import com.boredbutter.vpn.controlplane.ClientProfileResponse
import com.boredbutter.vpn.controlplane.ClientRegionsResponse
import com.boredbutter.vpn.controlplane.ClientVpnStatusResponse
import com.boredbutter.vpn.controlplane.ErrorResponse
import com.boredbutter.vpn.controlplane.VpnPeerProvisionRequest
import com.boredbutter.vpn.controlplane.VpnPeerProvisionResponse
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.accept
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json

class KtorControlPlaneRemoteDataSource(
    private val client: HttpClient,
    private val json: Json,
    private val baseUrlProvider: ControlPlaneBaseUrlProvider,
) : ControlPlaneRemoteDataSource {
    override suspend fun getProfile(userId: String): ClientProfileResponse =
        get(path = "/api/v1/client/me", userId = userId)

    override suspend fun getRegions(): ClientRegionsResponse =
        get(path = "/api/v1/client/regions")

    override suspend fun getDevices(userId: String): ClientDevicesResponse =
        get(path = "/api/v1/client/devices", userId = userId)

    override suspend fun getVpnStatus(userId: String): ClientVpnStatusResponse =
        get(path = "/api/v1/client/vpn/status", userId = userId)

    override suspend fun registerDevice(request: ClientDeviceRegistrationRequest): ClientDevice =
        post(path = "/api/v1/client/devices", body = request)

    override suspend fun provision(request: VpnPeerProvisionRequest): VpnPeerProvisionResponse =
        post(path = "/api/v1/client/vpn/provision", body = request)

    override suspend fun revokeDevice(userId: String, deviceId: String): ClientDeviceDeletionResponse =
        delete(path = "/api/v1/client/devices/$deviceId", userId = userId)

    private suspend inline fun <reified T> get(
        path: String,
        userId: String? = null,
    ): T = decode {
        client.get(endpoint(path)) {
            applyCommonHeaders(userId)
        }
    }

    private suspend inline fun <reified T> post(
        path: String,
        body: Any,
        userId: String? = null,
    ): T = decode {
        client.post(endpoint(path)) {
            applyCommonHeaders(userId)
            contentType(ContentType.Application.Json)
            setBody(body)
        }
    }

    private suspend inline fun <reified T> delete(
        path: String,
        userId: String? = null,
    ): T = decode {
        client.delete(endpoint(path)) {
            applyCommonHeaders(userId)
        }
    }

    private suspend fun endpoint(path: String): String = buildString {
        append(baseUrlProvider.requireBaseUrl())
        append(path)
    }

    private fun HttpRequestBuilder.applyCommonHeaders(userId: String?) {
        accept(ContentType.Application.Json)
        userId?.let { header(DEBUG_USER_HEADER, it) }
    }

    private suspend inline fun <reified T> decode(request: () -> HttpResponse): T {
        val response = request()
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) {
            val message = runCatching {
                json.decodeFromString<ErrorResponse>(body).message
            }.getOrNull().orEmpty().ifBlank {
                body.ifBlank { "Request failed with status ${response.status.value}" }
            }
            throw ApiException(message)
        }
        return json.decodeFromString(body)
    }

    private companion object {
        const val DEBUG_USER_HEADER = "X-Debug-User-Id"
    }
}

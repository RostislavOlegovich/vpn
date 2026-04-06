package com.boredbutter.vpn.server.api.routes

import com.boredbutter.vpn.controlplane.ClientDeviceRegistrationRequest
import com.boredbutter.vpn.controlplane.VpnPeerProvisionRequest
import com.boredbutter.vpn.server.service.contracts.ClientDeviceService
import com.boredbutter.vpn.server.service.contracts.ClientProfileService
import com.boredbutter.vpn.server.service.contracts.ClientRegionService
import com.boredbutter.vpn.server.service.contracts.ClientVpnProvisioningService

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.clientRoutes(
    profileService: ClientProfileService,
    regionService: ClientRegionService,
    deviceService: ClientDeviceService,
    vpnService: ClientVpnProvisioningService,
) {
    route("/api/v1/client") {
        get("/me") {
            call.respond(profileService.currentUser(call.debugUserId()))
        }
        get("/regions") {
            call.respond(regionService.listRegions())
        }
        get("/devices") {
            call.respond(deviceService.listDevices(call.debugUserId()))
        }
        post("/devices") {
            val request = call.receive<ClientDeviceRegistrationRequest>()
            call.respond(HttpStatusCode.Created, deviceService.registerDevice(request))
        }
        delete("/devices/{deviceId}") {
            val deviceId = call.parameters["deviceId"] ?: throw IllegalArgumentException("deviceId is required")
            call.respond(deviceService.deleteDevice(call.debugUserId(), deviceId))
        }
        post("/vpn/provision") {
            val request = call.receive<VpnPeerProvisionRequest>()
            call.respond(HttpStatusCode.Created, vpnService.provisionPeer(request))
        }
        get("/vpn/status") {
            call.respond(vpnService.vpnStatus(call.debugUserId()))
        }
    }
}

private fun ApplicationCall.debugUserId(): String =
    request.headers["X-Debug-User-Id"]
        ?.trim()
        ?.takeIf(String::isNotEmpty)
        ?: request.queryParameters["userId"]
            ?.trim()
            ?.takeIf(String::isNotEmpty)
        ?: throw IllegalArgumentException("Provide X-Debug-User-Id header or userId query parameter")

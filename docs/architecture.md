# VPN Architecture

## Split by responsibility

- `composeApp` and `iosApp` are client applications.
- `shared` contains the DTOs and contracts shared by app, server, and automation.
- `server` is the control plane: node registration, peer allocation, sync API.
- `deploy/linux/wireguard` is the Linux node setup for the actual VPN data plane.

## Why this split matters

The Ktor server is a good place for API, auth, billing, and orchestration logic.
The real VPN tunnel should still run on Linux hosts with WireGuard and routing enabled.
That keeps OS-level networking, firewall rules, and kernel integrations where they belong.

## Current flow

1. Start the Ktor control plane.
2. Prepare a Linux server with `deploy/linux/wireguard/bootstrap-node.sh`.
3. The Linux node registers itself in `/api/v1/node/register`.
4. Client apps discover regions in `/api/v1/client/regions` and request peers through `/api/v1/client/vpn/provision`.
5. Admin tools inspect `/api/v1/admin/nodes` and `/api/v1/admin/peers`.
6. The Linux node polls `/api/v1/node/{nodeId}/sync` and applies peers with `wg set`.

## API groups

- `system`: health and service discovery endpoints for monitoring and smoke checks.
- `client`: app-facing endpoints for profile, regions, devices, and VPN provisioning.
- `admin`: internal endpoints for operators and dashboards.
- `node`: Linux WireGuard node endpoints for registration and sync.

## What is ready in this scaffold

- Shared serializable contracts for nodes, peers, health, and sync.
- In-memory control plane routes split by API audience in Ktor.
- Repository interfaces with both in-memory and Postgres-backed implementations.
- Linux bootstrap and periodic peer sync scripts.
- A clear boundary between control plane and VPN node.

## What still needs to happen before production

- Replace the simple schema bootstrap with proper versioned migrations.
- Authentication and authorization for node registration and peer provisioning.
- Device revocation and peer deletion flows.
- Secret management, audit logs, and rate limits.
- TLS, domain setup, and deployment automation for the control plane.

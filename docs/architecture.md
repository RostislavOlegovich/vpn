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
3. The Linux node registers itself in `/api/v1/nodes/register`.
4. Clients request peers through `/api/v1/peers/provision`.
5. The Linux node polls `/api/v1/nodes/{nodeId}/sync` and applies peers with `wg set`.

## What is ready in this scaffold

- Shared serializable contracts for nodes, peers, health, and sync.
- In-memory control plane routes in Ktor.
- Linux bootstrap and periodic peer sync scripts.
- A clear boundary between control plane and VPN node.

## What still needs to happen before production

- Persistent storage instead of in-memory state.
- Authentication and authorization for node registration and peer provisioning.
- Device revocation and peer deletion flows.
- Secret management, audit logs, and rate limits.
- TLS, domain setup, and deployment automation for the control plane.

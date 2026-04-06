# VPN

Kotlin Multiplatform project with three main layers:

- `composeApp`: Android / shared Compose client UI
- `iosApp`: iOS entry point
- `shared`: common contracts and models
- `server`: Ktor control plane for VPN orchestration
- `deploy/linux/wireguard`: Linux node bootstrap and sync scripts

## Recommended architecture

This repository now follows a practical VPN split:

- Ktor server acts as the control plane.
- Linux hosts run the actual WireGuard tunnel.
- Client apps ask the control plane for peer configuration.
- Linux nodes periodically sync desired peers from the control plane.

More detail is in [docs/architecture.md](./docs/architecture.md).

## Control plane API

Main endpoint groups:

- `system`: `GET /api/v1/system/info`, `GET /api/v1/system/health`
- `client`: `GET /api/v1/client/me`, `GET /api/v1/client/regions`, `GET/POST/DELETE /api/v1/client/devices`, `POST /api/v1/client/vpn/provision`, `GET /api/v1/client/vpn/status`
- `admin`: `GET /api/v1/admin/nodes`, `GET /api/v1/admin/peers`
- `node`: `POST /api/v1/node/register`, `GET /api/v1/node/{nodeId}/sync`

The client endpoints currently use `X-Debug-User-Id` or `?userId=` as a stand-in for real auth until the auth layer exists.

Example peer provisioning request:

```json
{
  "userId": "user-42",
  "deviceName": "pixel-9",
  "clientPublicKey": "client-public-key",
  "devicePlatform": "ANDROID",
  "preferredRegion": "eu-central",
  "allowedIps": ["0.0.0.0/0", "::/0"]
}
```

## Run the server

```bash
./gradlew :server:run
```

You can optionally provide:

- `VPN_SERVICE_NAME`
- `CONTROL_PLANE_BASE_URL`
- `VPN_DEFAULT_DNS`

By default the server uses in-memory repositories, so data disappears after restart.

## Run a real local backend with Postgres

1. Start Postgres:

```bash
docker compose up -d postgres
```

2. Export database env vars:

```bash
export PERSISTENCE_MODE=postgres
export DATABASE_JDBC_URL=jdbc:postgresql://localhost:5432/vpn
export DATABASE_USERNAME=vpn
export DATABASE_PASSWORD=vpn
```

3. Start the server:

```bash
./gradlew :server:run
```

In `postgres` mode the server initializes the schema automatically from `server/src/main/resources/db/schema.sql`.

## Bootstrap a Linux WireGuard node

1. Copy the `deploy/linux/wireguard` folder to a Debian/Ubuntu host.
2. Fill `node.env.example` with real values.
3. Load the environment and run the bootstrap script as root.

```bash
set -a
source node.env.example
set +a
sudo ./bootstrap-node.sh
```

The bootstrap script:

- installs WireGuard, `curl`, `jq`, and `iptables`
- generates server keys
- creates `/etc/wireguard/wg0.conf`
- registers the node in the control plane
- installs a systemd timer that runs `sync-peers.sh`

## Build clients

### Android

```bash
./gradlew :composeApp:assembleDebug
```

### iOS

Open `iosApp` in Xcode and run the app from there.

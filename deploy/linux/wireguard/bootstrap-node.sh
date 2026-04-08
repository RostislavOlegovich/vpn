#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
SYNC_SCRIPT_SOURCE="${SCRIPT_DIR}/sync-peers.sh"

: "${NODE_NAME:?Set NODE_NAME}"
: "${NODE_REGION:?Set NODE_REGION}"
: "${PUBLIC_HOST:?Set PUBLIC_HOST}"
: "${CONTROL_PLANE_BASE_URL:?Set CONTROL_PLANE_BASE_URL}"
: "${WG_INTERFACE:=wg0}"
: "${WG_PORT:=51820}"
: "${WG_SUBNET:=10.80.0.0/24}"
: "${WG_SERVER_ADDRESS:=10.80.0.1/24}"
: "${WG_DNS_PRIMARY:=1.1.1.1}"
: "${WG_DNS_SECONDARY:=1.0.0.1}"
: "${UPLINK_INTERFACE:=eth0}"
: "${SYNC_INTERVAL:=1min}"

if [ ! -f "${SYNC_SCRIPT_SOURCE}" ]; then
  echo "sync-peers.sh must be next to bootstrap-node.sh." >&2
  exit 1
fi

if [ "$(id -u)" -ne 0 ]; then
  echo "Run this script as root." >&2
  exit 1
fi

apt-get update
apt-get install -y wireguard curl jq iptables

install -d -m 700 /etc/wireguard
install -d -m 700 /etc/vpn-control-plane
install -m 755 "${SYNC_SCRIPT_SOURCE}" /usr/local/bin/vpn-sync-peers.sh

if [ ! -f "/etc/wireguard/${WG_INTERFACE}.private" ]; then
  umask 077
  wg genkey | tee "/etc/wireguard/${WG_INTERFACE}.private" | wg pubkey > "/etc/wireguard/${WG_INTERFACE}.public"
fi

PRIVATE_KEY="$(cat "/etc/wireguard/${WG_INTERFACE}.private")"
PUBLIC_KEY="$(cat "/etc/wireguard/${WG_INTERFACE}.public")"

cat > "/etc/wireguard/${WG_INTERFACE}.conf" <<EOF
[Interface]
Address = ${WG_SERVER_ADDRESS}
ListenPort = ${WG_PORT}
PrivateKey = ${PRIVATE_KEY}
SaveConfig = true
PostUp = iptables -A FORWARD -i ${WG_INTERFACE} -j ACCEPT; iptables -t nat -A POSTROUTING -o ${UPLINK_INTERFACE} -j MASQUERADE
PostDown = iptables -D FORWARD -i ${WG_INTERFACE} -j ACCEPT; iptables -t nat -D POSTROUTING -o ${UPLINK_INTERFACE} -j MASQUERADE
EOF

cat > /etc/sysctl.d/99-vpn-forwarding.conf <<EOF
net.ipv4.ip_forward=1
EOF

sysctl --system >/dev/null
systemctl enable --now "wg-quick@${WG_INTERFACE}"

registration_payload="$(cat <<EOF
{
  "nodeName": "${NODE_NAME}",
  "region": "${NODE_REGION}",
  "publicHost": "${PUBLIC_HOST}",
  "publicKey": "${PUBLIC_KEY}",
  "port": ${WG_PORT},
  "subnetCidr": "${WG_SUBNET}",
  "interfaceName": "${WG_INTERFACE}",
  "dnsServers": [
    "${WG_DNS_PRIMARY}",
    "${WG_DNS_SECONDARY}"
  ]
}
EOF
)"

NODE_ID="$(
  printf '%s' "${registration_payload}" |
    curl -fsS -X POST "${CONTROL_PLANE_BASE_URL%/}/api/v1/node/register" \
      -H "Content-Type: application/json" \
      --data @- |
    jq -r '.id'
)"

if [ -z "${NODE_ID}" ] || [ "${NODE_ID}" = "null" ]; then
  echo "Failed to register node in the control plane." >&2
  exit 1
fi

cat > /etc/default/vpn-control-plane <<EOF
CONTROL_PLANE_BASE_URL=${CONTROL_PLANE_BASE_URL%/}
NODE_ID=${NODE_ID}
WG_INTERFACE=${WG_INTERFACE}
EOF

# Reuse the generated environment for the immediate sync run below.
export CONTROL_PLANE_BASE_URL="${CONTROL_PLANE_BASE_URL%/}"
export NODE_ID
export WG_INTERFACE

cat > /etc/systemd/system/vpn-sync-peers.service <<EOF
[Unit]
Description=Sync WireGuard peers from VPN control plane
After=network-online.target wg-quick@${WG_INTERFACE}.service
Wants=network-online.target

[Service]
Type=oneshot
EnvironmentFile=/etc/default/vpn-control-plane
ExecStart=/usr/local/bin/vpn-sync-peers.sh
EOF

cat > /etc/systemd/system/vpn-sync-peers.timer <<EOF
[Unit]
Description=Periodic WireGuard peer sync

[Timer]
OnBootSec=30s
OnUnitActiveSec=${SYNC_INTERVAL}
Unit=vpn-sync-peers.service

[Install]
WantedBy=timers.target
EOF

systemctl daemon-reload
systemctl enable --now vpn-sync-peers.timer
/usr/local/bin/vpn-sync-peers.sh

echo "Node ${NODE_NAME} registered as ${NODE_ID}. Peer sync timer is active."

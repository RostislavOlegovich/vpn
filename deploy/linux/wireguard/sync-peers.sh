#!/usr/bin/env bash
set -euo pipefail

: "${CONTROL_PLANE_BASE_URL:?Set CONTROL_PLANE_BASE_URL}"
: "${NODE_ID:?Set NODE_ID}"
: "${WG_INTERFACE:=wg0}"

if ! command -v jq >/dev/null 2>&1; then
  echo "jq is required for peer sync." >&2
  exit 1
fi

if ! wg show "${WG_INTERFACE}" >/dev/null 2>&1; then
  echo "WireGuard interface ${WG_INTERFACE} is not active." >&2
  exit 1
fi

tmp_json="$(mktemp)"
cleanup() {
  rm -f "${tmp_json}"
}
trap cleanup EXIT

curl -fsS "${CONTROL_PLANE_BASE_URL%/}/api/v1/nodes/${NODE_ID}/sync" > "${tmp_json}"

mapfile -t current_keys < <(wg show "${WG_INTERFACE}" peers)
mapfile -t desired_keys < <(jq -r '.peers[].clientPublicKey' "${tmp_json}")

contains_key() {
  local needle="$1"
  local key
  for key in "${desired_keys[@]}"; do
    if [ "${key}" = "${needle}" ]; then
      return 0
    fi
  done
  return 1
}

for key in "${current_keys[@]}"; do
  if ! contains_key "${key}"; then
    wg set "${WG_INTERFACE}" peer "${key}" remove
  fi
done

while IFS= read -r peer; do
  public_key="$(jq -r '.clientPublicKey' <<<"${peer}")"
  client_address="$(jq -r '.clientAddress' <<<"${peer}")"
  wg set "${WG_INTERFACE}" peer "${public_key}" allowed-ips "${client_address}"
done < <(jq -c '.peers[]' "${tmp_json}")

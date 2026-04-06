CREATE TABLE IF NOT EXISTS vpn_nodes (
    id TEXT PRIMARY KEY,
    node_name TEXT NOT NULL,
    region TEXT NOT NULL,
    public_host TEXT NOT NULL,
    public_key TEXT NOT NULL,
    port INTEGER NOT NULL,
    subnet_cidr TEXT NOT NULL,
    interface_name TEXT NOT NULL,
    dns_servers_json TEXT NOT NULL,
    health_endpoint TEXT,
    status TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_vpn_nodes_region ON vpn_nodes (region);
CREATE INDEX IF NOT EXISTS idx_vpn_nodes_name_host ON vpn_nodes (LOWER(node_name), LOWER(public_host));

CREATE TABLE IF NOT EXISTS client_devices (
    device_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    device_name TEXT NOT NULL,
    platform TEXT NOT NULL,
    status TEXT NOT NULL,
    preferred_region TEXT,
    assigned_peer_id TEXT,
    assigned_node_id TEXT,
    assigned_region TEXT,
    last_provisioned_at_iso TEXT
);

CREATE INDEX IF NOT EXISTS idx_client_devices_user ON client_devices (user_id);
CREATE INDEX IF NOT EXISTS idx_client_devices_user_name ON client_devices (user_id, LOWER(device_name));

CREATE TABLE IF NOT EXISTS provisioned_peers (
    peer_id TEXT PRIMARY KEY,
    node_id TEXT NOT NULL REFERENCES vpn_nodes(id) ON DELETE CASCADE,
    user_id TEXT NOT NULL,
    device_name TEXT NOT NULL,
    client_public_key TEXT NOT NULL,
    client_address TEXT NOT NULL,
    client_allowed_ips_json TEXT NOT NULL,
    dns_servers_json TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_provisioned_peers_node ON provisioned_peers (node_id);
CREATE INDEX IF NOT EXISTS idx_provisioned_peers_user_name ON provisioned_peers (user_id, LOWER(device_name));

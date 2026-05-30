-- PSDK Database Schema
-- This file is the single source of truth for all database tables.
-- The plugin reads this at startup and auto-migrates existing databases.

CREATE TABLE IF NOT EXISTS _meta (
    key   TEXT PRIMARY KEY,
    value TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS settings (
    key   TEXT PRIMARY KEY,
    value TEXT
);

CREATE TABLE IF NOT EXISTS crate_keys (
    player_uuid TEXT NOT NULL,
    crate_name  TEXT NOT NULL,
    saldo       INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (player_uuid, crate_name)
);

CREATE TABLE IF NOT EXISTS crates (
    name                  TEXT PRIMARY KEY,
    tipo                  TEXT NOT NULL,
    visual                TEXT NOT NULL,
    custom_hologram_item  TEXT DEFAULT '',
    cor                   TEXT DEFAULT '<#fcc850>',
    titulo_menu           TEXT,
    limite_global         INTEGER DEFAULT -1,
    mundo                 TEXT DEFAULT '',
    loc_x                 REAL DEFAULT 0,
    loc_y                 REAL DEFAULT 0,
    loc_z                 REAL DEFAULT 0,
    block_display_uuid    TEXT DEFAULT '',
    interaction_uuid      TEXT DEFAULT '',
    key_material          TEXT DEFAULT 'TRIPWIRE_HOOK',
    key_display_name      TEXT DEFAULT '',
    key_lore              TEXT DEFAULT '',
    key_nbt_key           TEXT DEFAULT ''
);

CREATE TABLE IF NOT EXISTS crate_items (
    crate_name TEXT NOT NULL,
    slot       INTEGER NOT NULL,
    item_data  TEXT NOT NULL,
    PRIMARY KEY (crate_name, slot)
);

CREATE TABLE IF NOT EXISTS player_data (
    uuid           TEXT PRIMARY KEY NOT NULL,
    name           TEXT NOT NULL,
    level          INTEGER DEFAULT 1,
    xp             INTEGER DEFAULT 0,
    kills          INTEGER DEFAULT 0,
    deaths         INTEGER DEFAULT 0,
    blocks_placed  INTEGER DEFAULT 0,
    blocks_broken  INTEGER DEFAULT 0,
    last_updated   INTEGER DEFAULT 0
);

CREATE TABLE IF NOT EXISTS arena_meta (
    id     TEXT PRIMARY KEY DEFAULT 'main',
    world  TEXT,
    pos1_x INTEGER, pos1_y INTEGER, pos1_z INTEGER,
    pos2_x INTEGER, pos2_y INTEGER, pos2_z INTEGER
);

CREATE TABLE IF NOT EXISTS arena_blocks (
    x          INTEGER NOT NULL,
    y          INTEGER NOT NULL,
    z          INTEGER NOT NULL,
    block_data TEXT NOT NULL,
    PRIMARY KEY (x, y, z)
);

CREATE TABLE IF NOT EXISTS player_economy (
    uuid  TEXT PRIMARY KEY NOT NULL,
    name  TEXT NOT NULL DEFAULT '',
    reais REAL NOT NULL DEFAULT 0,
    coins REAL NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS thepit_kit_loot (
    slot      INTEGER NOT NULL,
    idx       INTEGER NOT NULL,
    item_data TEXT NOT NULL,
    amount    INTEGER NOT NULL DEFAULT 1,
    chance    INTEGER NOT NULL DEFAULT 100,
    PRIMARY KEY (slot, idx)
);

CREATE TABLE IF NOT EXISTS regions (
    name           TEXT PRIMARY KEY,
    world          TEXT NOT NULL,
    x1 INTEGER, y1 INTEGER, z1 INTEGER,
    x2 INTEGER, y2 INTEGER, z2 INTEGER,
    priority       INTEGER DEFAULT 0,
    flags          TEXT DEFAULT '',
    entry_tp_world TEXT, entry_tp_x REAL, entry_tp_y REAL, entry_tp_z REAL, entry_tp_yaw REAL, entry_tp_pitch REAL,
    exit_tp_world  TEXT, exit_tp_x REAL, exit_tp_y REAL, exit_tp_z REAL, exit_tp_yaw REAL, exit_tp_pitch REAL
);

CREATE TABLE IF NOT EXISTS colina (
    id    TEXT PRIMARY KEY DEFAULT 'main',
    world TEXT,
    x     REAL,
    y     REAL,
    z     REAL,
    dono  TEXT DEFAULT 'Sem Dono'
);

CREATE TABLE IF NOT EXISTS player_settings (
    uuid    TEXT NOT NULL,
    setting TEXT NOT NULL,
    value   INTEGER NOT NULL DEFAULT 1,
    PRIMARY KEY (uuid, setting)
);

CREATE TABLE IF NOT EXISTS clans (
    id       INTEGER PRIMARY KEY AUTOINCREMENT,
    tag      TEXT NOT NULL UNIQUE,
    name     TEXT NOT NULL,
    leader   TEXT NOT NULL,
    color    TEXT NOT NULL DEFAULT '#FFFFFF',
    public   INTEGER NOT NULL DEFAULT 0,
    created  INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS clan_allies (
    clan_id       INTEGER NOT NULL,
    ally_clan_id  INTEGER NOT NULL,
    PRIMARY KEY (clan_id, ally_clan_id)
);

CREATE TABLE IF NOT EXISTS clan_members (
    clan_id     INTEGER NOT NULL,
    player_uuid TEXT NOT NULL,
    player_name TEXT NOT NULL,
    role        TEXT NOT NULL DEFAULT 'membro',
    joined_at   INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (clan_id, player_uuid)
);

CREATE TABLE IF NOT EXISTS clan_invites (
    clan_id     INTEGER NOT NULL,
    player_uuid TEXT NOT NULL,
    invited_at  INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (clan_id, player_uuid)
);

CREATE TABLE IF NOT EXISTS clan_permissions (
    clan_id     INTEGER NOT NULL,
    player_uuid TEXT NOT NULL,
    perm_invite INTEGER NOT NULL DEFAULT 0,
    perm_kick   INTEGER NOT NULL DEFAULT 0,
    perm_chest  INTEGER NOT NULL DEFAULT 1,
    perm_market INTEGER NOT NULL DEFAULT 1,
    PRIMARY KEY (clan_id, player_uuid)
);

CREATE TABLE IF NOT EXISTS clan_chest (
    clan_id   INTEGER PRIMARY KEY,
    inventory TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS clan_market_items (
    id        INTEGER PRIMARY KEY AUTOINCREMENT,
    clan_id   INTEGER NOT NULL,
    seller    TEXT NOT NULL,
    item_data TEXT NOT NULL,
    price     REAL NOT NULL,
    listed_at INTEGER NOT NULL DEFAULT 0
);


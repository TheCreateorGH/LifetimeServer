PRAGMA user_version = 1;

CREATE TABLE ore_veins (
    id INTEGER PRIMARY KEY,
    player_uuid TEXT NOT NULL,
    player_name TEXT NOT NULL,

    ts INTEGER NOT NULL,                  -- epoch ms, first block of the vein broken
    world TEXT,
    x_first INTEGER,
    y_first INTEGER,
    z_first INTEGER,

    ore TEXT NOT NULL,                    -- normalised type, variant ignored: COAL, IRON, COPPER, GOLD, NETHER_GOLD, REDSTONE, LAPIS, DIAMOND, EMERALD, QUARTZ, ANCIENT_DEBRIS
    deepslate INTEGER CHECK (deepslate IN (0,1)),  -- 1 if the first block broken was a deepslate variant, 0 otherwise (always 0 for nether ores)
    count INTEGER NOT NULL,               -- blocks of this vein actually broken

    tool_enchant TEXT,                    -- NONE, FORTUNE_1..3, SILK_TOUCH
    min_fortune_count INTEGER,            -- expected minimum drops for this count (not measured)
    max_fortune_count INTEGER,            -- expected maximum drops for this count (not measured)

    vein_size INTEGER,                    -- connected blocks of the same ore type, capped at 64
    vein_truncated INTEGER CHECK (vein_truncated IN (0,1)),        -- 1 if the flood fill hit the cap
    vein_exposed_air INTEGER CHECK (vein_exposed_air IN (0,1)),    -- 1 if any face touched air not made by the player
    vein_exposed_fluid INTEGER CHECK (vein_exposed_fluid IN (0,1)),-- 1 if any face touched fluid

    same_ore_streak INTEGER,              -- ore blocks of this type in a row (a different ore type resets it, stone does not), value at vein end
    blocks_since_last_ore INTEGER,        -- natural stone-type blocks broken since the previous vein
    time_since_last_ore INTEGER,          -- seconds since the previous ore block was broken, capped at 300, NULL if none this session
    last_vein_same_as_this_vein INTEGER CHECK (last_vein_same_as_this_vein IN (0,1)), -- 1 if the previously finalised vein had the same ore type

    turn_angle REAL,                      -- degrees the view snapped to reach the ore
    turned_toward INTEGER CHECK (turned_toward IN (0,1)),          -- 1 if turn_angle passed the configured threshold

    vein_score REAL,                      -- this vein alone
    suspicion_value REAL                  -- player rolling score right after this vein
);

CREATE TABLE ore_player_state (
    player_uuid TEXT PRIMARY KEY,
    score REAL,
    level INTEGER,
    updated INTEGER,
    last_alert INTEGER
);

CREATE TABLE ore_review (
    player_uuid TEXT,
    status TEXT,
    reviewer TEXT,
    note TEXT,
    ts INTEGER
);

CREATE INDEX idx_ore_player_ts ON ore_veins(player_uuid, ts);
CREATE INDEX idx_ore_ts ON ore_veins(ts);
CREATE INDEX idx_review_player ON ore_review(player_uuid, ts);
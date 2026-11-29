# Skript → Paper Plugin: Complete Recreation Index

Source: `skfiles.zip` (41 entries: 38 files + 3 directories, ~194 KB).
Original runtime: **Skript 2.17.1 + skript-yaml 1.7.2** on a Paper server (Minecraft 1.21+, uses `minecraft:scale`, `jump_strength`, mace, wind charge, structure void, etc.).

> Convention in this document: `&x` = legacy colour codes (use `LegacyComponentSerializer.legacyAmpersand()`), `{var}` = Skript global variable, `{_x}` = local. "Message" strings are given verbatim so the plugin can reproduce them 1:1.

> **Scope of this file:** behaviour/spec per Skript module only. Where to put each piece in the plugin (classes, managers, event routing, plugin.yml, data schema, build order) is in `PLUGIN_STRUCTURE.md`. Strings not repeated here must be copied 1:1 from the original `.sk` files.

---

## 0. How to read the file names

- **A leading `-` disables a Skript script.** So `-disable-private-messages.sk` and `minigames-world/-fix-teleports-minigameworld.sk` were **disabled** in the original. `-ideas.md` / `-assistant-memory.md` are plain notes. Implement the disabled ones as **config toggles defaulting to `false`**.
- `spleef.sk` is only a debug stub, not a real Spleef game (see §3.38).
- Completed migrations are removed from `oldSkScripts`; the manifest below remains the source of truth for migration status.
- Skript "options" (`{@name}`) → plugin constants/config.
- Skript "every N ticks" → `BukkitScheduler` repeating tasks. "wait" → delayed task.

---

## 1. File manifest

| #   | Spec  | Path                                 | Module                         | Done  |
| --- | ----- | ------------------------------------ | ------------------------------ | ----- |
| 1   | 3.1   | scripts/scale.sk                     | Player scale                   | **y** |
| 2   | 3.2   | scripts/custom-chat.sk               | Chat areas                     | **y** |
| 3   | 3.2   | config.yml (`customchat:` section)   | Chat areas config              | **y** |
| 4   | 3.3   | scripts/marionette.sk                | Admin control                  | n     |
| 5   | 3.4   | scripts/saferoom.sk                  | Saferoom TP + allowlist        | **y** |
| 6   | 3.5   | scripts/help.sk                      | `/serverhelp`                  | **y** |
| 7   | 3.6   | scripts/yeet.sk                      | `/yeet`                        | **y** |
| 9   | 3.7   | scripts/item-wishes.sk               | Item wishes                    | n     |
| 10  | 3.8   | scripts/custom-items.sk              | `/citems` catalog              | n     |
| 11  | 3.9.3 | scripts/items/stormbreaker.sk        | Item                           | n     |
| 12  | 3.9.4 | scripts/items/almost_sniper.sk       | Item                           | n     |
| 13  | 3.9.2 | scripts/items/magnet.sk              | Item + settings GUI            | n     |
| 14  | 3.9.6 | scripts/items/amethyst-waystone.sk   | Item + settings GUI            | n     |
| 15  | 3.9.5 | scripts/items/harvest_hoe.sk         | Item                           | n     |
| 16  | 3.10  | scripts/-disable-private-messages.sk | Block /msg etc. (**disabled**) | n     |
| 18  | 3.12  | scripts/pvp-settings.sk              | Global protection modes        | **y** |
| 19  | 3.14  | scripts/restart-server.sk            | Restart countdown              | **y** |
| 20  | 3.15  | scripts/setname.sk                   | Display names                  | n     |
| 21  | 3.16  | scripts/silent-join.sk               | Silent join                    | **y** |
| 22  | 3.17  | scripts/settings.sk                  | `/settings` GUIs               | n     |
| 23  | 3.18  | scripts/minigames-world/spleef.sk    | Area debug                     | n     |
| 26  | 3.19  | scripts/airtime.sk                   | `/airtime`                     | n     |
| 27  | 3.20  | scripts/server-lock.sk               | Lockdown                       | **y** |
| 28  | 3.21  | scripts/freeze.sk                    | `/freeze`                      | **y** |
| 29  | 3.22  | scripts/findblock.sk                 | `/findblock`                   | n     |
| 30  | 3.13  | scripts/pvp-choice.sk                | Personal PvP opt-in            | n     |
| 31  | 3.23  | scripts/anvil-repair.sk              | Iron repairs anvil             | **y** |
| 32  | 3.24  | scripts/groups.sk                    | Groups + tab names             | n     |
| 33  | 3.25  | scripts/name-colors.sk               | Name colours                   | n     |
| 34  | 3.26  | scripts/composter-nuuh.sk            | "Weed" item                    | **y** |
| 35  | 3.27  | scripts/dnd.sk                       | Do Not Disturb                 | n     |
| 36  | 3.28  | scripts/actionbar-manager.sk         | Action bar priority            | **y** |
| 37  | 3.29  | scripts/front-follow.sk              | Front-follow tools             | n     |
|     |       |                                      |                                | 13/34 |


---

## 3. Module specifications

### 3.1 scale.sk — `/scale [number]`
- Players only. No permission.
- No arg: `&8[&dScale&8] &7Your current scale is &e<scale>&7.` + `&8[&dScale&8] &7Usage: &e/scale <0.1-16>`. (Skript prints `{scale::uuid}` raw, which would be blank if unset → use 1.0.)
- Range check 0.1 ≤ n ≤ 16, else `… &cScale must be between &e0.1 &cand &e16&c.`
- Sets attributes: `scale = n`, `movement_speed = 0.1*n`, `jump_strength = 0.42*n`, `gravity = 0.08*n`, `step_height = 0.6*n`, `safe_fall_distance = 3*n`, and `fall_damage_multiplier = 1/n` (base values; no potion effects).
- Stores `{scale::<uuid>}`; success: `… &aYour size is now &e<n>&a. &7Walk speed and jump height were scaled proportionally.`
- **On join:** re-apply the three attributes if stored.
- Prefix: `&8[&dScale&8]`.

### 3.2 custom-chat.sk + customchat.yml — Chat Areas
**Config:** the `customchat:` section in `config.yml` contains `global-trigger "!%"`, `default-global-visibility`, `maximum-message-length 256`, `history-enabled`, `history-size 20`, `history-on-entry`, `notifications-enabled`, `participant-notices`, `player-count-indicator`, `intercepted-message-commands "msg,tell,w,whisper,m,r"`, `area-list "saferoom"`, `permissions.admin/toggle`, a `messages.*` block, and `areas.saferoom` = world `minigames`, pos1 (99,-61,240), pos2 (86,-50,251), priority 10, enabled. Existing standalone `customchat.yml` files are migrated automatically when the main config has no `customchat:` section.
Note: the script's *own* `permissions.admin/toggle` lookups use `cc_message("permissions.admin")` → the YAML values (not the `options` constants).
Caveat: the script's fallback trigger when config missing is the odd literal `!%%`; with YAML present it's `!%`.

**Area resolution (`cc_active_area`)**: iterate `area-list` (comma-split, spaces stripped); skip disabled; same world; inclusive min/max cuboid on x/y/z (Skript `between` is inclusive); highest `priority` wins (default 0, initial best = −2147483648).

**Chat format** `cc_chat_format(sender, body)`: if sender in group: `&d[<group>] &f<name>&7: &f<body>` else `&f<name>&7: &f<body>`.

**Events**
- *Load:* load YAML, clear active/indicator/history, refresh all players silently.
- *Join:* default `global::<uuid>` from `default-global-visibility` (false → false else true); wait 2 ticks; refresh with announce.
- *Every 5 ticks:* refresh all players (announce = true).
- *Every 1 s:* for each player: no area → drop indicator; else compute member count and `ab_show(player, "&7Private chat: &f<display> &8(1 player)" | "&8(N players)", priority 10, 2 s)` (suffix only if `player-count-indicator` != false).
- *Refresh (`cc_refresh_player(viewer, announce)`):* if area unchanged → stop. On leaving old area: if `notifications-enabled` != false send `messages.left`; if `participant-notices` true tell other members `&7<name> &eleft the private chat area.`. If new = none → clear and stop. Set active. If announce: send `entered` + `explanation` (with `{trigger}`→global trigger); if history enabled & `history-on-entry` != false & history exists: send `&8--- Recent chat in <display> &8---` then every stored line; if `participant-notices` true tell other members `&7<name> &ahas entered the private chat area.`
- *Chat:* 
  1. Blank/whitespace-only → cancel, send `empty-message`.
  2. If starts with global trigger → global=true, strip first occurrence; blank → cancel, send `global-empty-message`.
  3. Length > max → cancel, send `message-too-long` with `{maximum}`.
  4. Global: cancel; body = colour-stripped (`uncolored`); format via `cc_chat_format`; players **outside any area** get the normal line; players **inside an area** with global visibility true get `&7&o<line>` (grey italic); others get nothing.
  5. Non-global: set chat format; if player in area → recipients = area members only; if history enabled append formatted line to `history[area]`, trimming oldest until size ≤ `history-size`.
- *Command (private-message interception):* normalise command (strip `/`); if in `intercepted-message-commands` list and `/cmd <target>` where target (arg 2) is an online player: if sender-area == target-area (including both none) → allow; else cancel and send `direct-message-denied`. (Condition `{_sender-area} is "" and {_target-area} is ""` also allows.)
- **Command `/customchat` alias `/cc`** (players): subcommands
  - `global [on|off]` – perm = `permissions.toggle`; sets `{customchat::global::<uuid>}`; no arg → status messages.
  - `reload` – perm admin; reload YAML, clear history+active, refresh all with announce, send `reload`.
  - `debug` / `info` – perm admin; prints the 8 debug lines in order (header, world/coords, matches, selected area+priority, local, global, history, notifications). `{matches}` are all areas currently equal to selected (effectively 0 or 1).
  - `history <area> export` – perm admin; usage `&cUsage: /customchat history <area> export`; invalid → `no-such-area`; logs each line to console as `[CustomChat export <area>] <line>`; sends `history-exported` with `{file}`=`server log`.
  - Otherwise help: `&7/customchat global on|off|status`, `&7/customchat debug`, `&7/customchat reload`, `&7/customchat history <area> export`.
- History is in-memory only (cleared on reload/load).

Action-bar indicators in this module use the shared priority queue described in
§3.28 (`ActionbarHandler`), so chat indicators yield to higher-priority server
protection or DND messages and resume when those messages expire.

### 3.3 marionette.sk — `/marionette [player|stop]`
- Players only; permission `marionette.admin` (checked manually; message `&8[&dMarionette&8] &cYou do not have permission to use this command.`).
- Tab-complete: `stop` + online player names.
- `stop`: if not controlling → `&7You are not controlling a player.`; else `marionette_stop` then `&aMarionette control stopped and your original position was restored.`
- Start validations: target online; not self (`You cannot control yourself.`); target not already controlled; if controller already controlling → stop old first.
- Saves controller's location, gamemode, helmet/chest/legs/boots; clears armour; applies Invisibility 999 days; teleports controller onto target; stores `target::<controller>` and `controller::<target>`.
- Messages: controller `&aYou are now controlling &e<target>&a. Their position and facing follow you. Use &e/marionette stop &ato release control.`; target `&eYou are being controlled by &a<controller>&e.`
- **Every tick:** for each controller → teleport target to controller's location with controller's yaw/pitch; if target offline → `marionette_stop` + `&cMarionette control ended because the target disconnected.`
- `marionette_stop`: clear mappings; target gets `&eMarionette control ended.`; restore location/gamemode/armour; remove invisibility.
- *Quit:* clears both directions; if target quits → controller stopped with the disconnect message.
- Prefix: `&8[&dMarionette&8]`.

### 3.4 saferoom.sk
- `/saferoom` (players, no declared permission): teleport to **(92.99, −60.00, 249.41) world `minigames`, yaw −180, pitch 0.90** if player has `saferoom.admin` OR name is in `{erlaubte_namen::*}`. (Silent no-op otherwise.)
- `/saferoomlist <add|remove> <offline player>` (perm `saferoom.admin`): add (dup → `&c<arg> steht bereits auf der Liste.`; ok → `&a<arg> wurde zur Saferoom-Liste hinzugefügt.`), remove (`&c<arg> wurde von der Saferoom-Liste entfernt.` / `&c<arg> steht nicht auf der Liste.`), else `&7Verwendung: /saferoomlist <add|remove> <spieler>`.
- `/saferoomlistview` (perm `saferoom.admin`): `&6Erlaubte Spieler für /saferoom:` then `&e- <name>` per entry, or `&7Keine Spieler erlaubt.`
- **Data stores names (not UUIDs).** Recommend UUIDs + migrate; for 1:1 keep names.

### 3.5 help.sk — `/serverhelp [admin]` (aliases `/shelp`, `/hilfe`)
German UI, prefix `&8[&bHelp&8]`, separator `&8&m` + 40 dashes. Default page lists the player commands (serverhelp, settings, citems, pvp on|off|status, pvp request|accept|deny, dnd, dnd alias, group, namecolor, waystone teleport, itemwish, itemwishes); `admin` page (ops only, else `&cDieser Hilfe-Bereich ist nur für Operatoren verfügbar.`) lists all admin commands. Footer differs for ops vs non-ops. Copy the exact lines from `help.sk`. Not listed in help: `/scale`, `/saferoom`, `/findblock`, `/yeet`, `/customchat`.

### 3.6 yeet.sk — `/yeet <player>`
Players; no permission. Velocity of target = shooter's look direction, length 2.5. (No messages.) Note: no perm → any player can launch others — flag as questionable; keep 1:1 but make a permission configurable.

### 3.7 item-wishes.sk
- File `plugins/Skript/item-whishes.yaml` (typo "whishes" retained; new plugin may use its own file). YAML structure: `wishes.<id>.{id,player,uuid,time,status,description}`; `status` initial `pending`. `next-id` held in `{itemwish::next-id}` (**bug: `next-id` is a Skript global NOT reloaded from file, reset to 1 on every restart if unset → colliding IDs**; persist it properly).
- `/itemwish <text>`: 3–500 chars (`&8[&bItem-Wunsch&8] &cDeine Beschreibung muss mindestens 3 Zeichen lang sein.` / `…höchstens 500 Zeichen lang sein.`); success `&aDein Item-Wunsch wurde unter der ID &e#<id> &agespeichert.`
- `/itemwishes`: lists own (match by name OR uuid): `&e#<id> &7[<status>]&f <description>`; none → `&7Du hast noch keine Item-Wünsche eingereicht.`
- `/itemwish-delete <number>` / `/itemwish-edit <number> <text>`: perm `item-wishes.admin`; not found → `&cDer Item-Wunsch &e#<n> &cwurde nicht gefunden.`; deleted `&aDer Item-Wunsch &e#<n> &awurde gelöscht.`; edit validates 3–500 chars (`&cDie Beschreibung muss mindestens 3 Zeichen lang sein.` / `…höchstens 500…`), success `&aDer Item-Wunsch &e#<n> &awurde bearbeitet.`

### 3.8 custom-items.sk — `/citems`
- Title `&8Custom Items`, 6 rows, prefix `&8[&bItems&8]`, admin perm `custom-items.admin`.
- Slot 4: nether star `&b&lCustom Items` lore `&7Inspect every custom item and its recipe.` / `&7Admins can take preview items.`
- Slots → catalog items (with catalog lore, see each item below): **10** Magnet Part · **12** Magnet · **14** Stormbreaker · **28** Harvest Hoe · **30** Amethyst Waystone · **32** Almost Sniper.
- Slot 16: book `&eHow this catalog works` lore: `&7All players can view recipes here.` / `&7Only admins can take preview items.` / `&7No command gives catalog items to regular players.` / `&8Add future entries in the marked section.`
- Slot 49: barrier `&cClose`. Fill remaining 54 with grey stained glass pane named `" "`.
- Click logic: non-admin → cancel + actionbar `&eThis catalog is view-only. &7Only admins can take preview items.`; admin: index > 53 → cancel; indexes {10,12,14,28,30,32} → **allowed (they can take the item)**; others cancelled; 16 → message `&8[&bItems&8] &7Add future custom items in the marked section of &ecustom-items.sk&7.`; 49 → close. Drag cancelled.
- Catalog items use *different lore* (description + `&7Recipe:` + recipe line + footnote) than the in-world items; copy from the `catalog_*()` functions in `custom-items.sk`.

### 3.9 Item system (shared mechanics for all 5 custom items)
**Recognition is by display name + lore (no PDC).** In the plugin, prefer PersistentDataContainer keys but keep identical names/lore. Crafting = **dropped-item entities** near an Anvil/Enchanting Table, checked **every 2 ticks** across all worlds' dropped items.
Anvil damage helper: `anvil → chipped_anvil → damaged_anvil → air` (set via block replace, drops nothing).
Item consumption: `kill` the item entities (whole stack consumed, requires exact amounts).

#### 3.9.1 Magnet Part
- `amethyst_shard` named `&bMagnet Part`; lore `&7A charged piece of a magnet.` / `&8Combine two parts on an anvil.`
- **Craft:** a dropped stack of **exactly 64 iron_block** with a dropped stack of **exactly 16 copper_ingot** within **1.5 blocks**, with an **enchanting_table** within radius 1 of the iron stack → both entities killed, Magnet Part dropped at the iron location; particle enchanted_hit; sound `block.enchantment_table.use` v1 p1.4.

#### 3.9.2 Magnet
- `lodestone` named `&5Magnet`, glint; lore `&7Pulls dropped items toward its holder.` / `&7Range: &f<range> blocks` (range = `{magnet::range}`, default 8).
- **Craft:** two dropped Magnet Parts within 1.5 blocks; first part must have anvil/chipped/damaged anvil within radius 1 → both killed; anvil damaged (block *below* first part's location); Magnet dropped; particles electric_spark+enchanted_hit; sound `block.anvil.use` v1 p0.8.
- **Effect:** every 2 ticks, each player holding Magnet (main/off hand) pulls all dropped items in same world within `range` blocks and >1 block away: velocity = vector toward player, length 0.45. (Original loops all dropped items on the server.)
- **Cannot be placed:** cancel place; message `&8[&bMagnet&8] &cThe Magnet cannot be placed.`
- **Settings GUI** `&8Magnet Settings` (3 rows) via `/magnet-settings` (perm `magnet.admin`) or from `/settings`: slot 4 lodestone `&5&lMagnet Settings`; slot 11 compass `&bMagnet range: &f<n> blocks` lore `&7Left-click: &a+1 block` / `&7Right-click: &c-1 block` / `&7Allowed range: 2-32 blocks`; slot 15 compass `&eReset range` lore `&7Reset to 8 blocks`; slot 22 arrow `&eBack` (→ admin settings menu). Filler grey pane. Range clamped 2–32. Messages: `&8[&bMagnet&8] &7Range set to &e<n> blocks&7.` / `&aMagnet range reset to 8 blocks.` / no-perm `&cYou do not have permission to change magnet settings.` (closes inventory).

#### 3.9.3 Stormbreaker
- `mace` named `&b&lStormbreaker`, glint; lore `&7Launches lightning at a distance.` / `&8Cooldown: 8 seconds` / `&8Crafted at an anvil.`
- **Craft:** dropped **1 mace** (non-Stormbreaker) + **1 nether_star** + **4 lightning_rod** (each own stack, within 1.5 of the mace) with **an anvil (only plain `anvil`)** within radius 1 of the mace. Anvil below the mace is damaged. Particles electric_spark+enchanted_hit; sound `block.anvil.use` v1 p1.2.
- **Use (right-click with item in either hand):** cancel; blocked (action bar `&cStormbreaker is disabled while server protection is active.`) if `pvp_restrict_mode` ∈ {hazard-restricted, damage-isolated, no-player-contact}; cooldown 8 s (`&bStormbreaker &7is on cooldown.`); else shoot a **snowball at speed 2**, mark owner token, sound `entity.lightning_bolt.impact` v0.8 p1.6, action bar `&bStormbreaker &7launched a lightning bolt.`; token auto-expires after 10 s.
- **Hit:** snowball by a marked player → record blast location (2 s), **safe explosion force 4** (no block damage), damage all **non-player** living entities within 5 blocks for **14**, lightning effect, particles, sounds `entity.lightning_bolt.thunder` v1.5 p1 and `…impact` v1.2 p1.2.
- **Damage immunity:** players take no explosion damage within `blast_radius+1`=6 blocks of any recorded blast.
- Options: `cooldown: 8 seconds`, `blast_radius: 5`, `blast_damage: 14`, permission `stormbreaker.admin` (unused).

#### 3.9.4 Almost Sniper
- `bow` named `&b&lAlmost Sniper`, glint; lore `&7Fires an arrow in a straight line.` / `&7Damage increases with flight distance.` / `&7Ignores armor and never reduces a player below half a heart.` / `&8Cooldown: 1 second | Crafted at an anvil.`
- **Craft:** dropped **1 bow** + **1 echo_shard** + **4 prismarine_shard** within **2 blocks**, with any of **anvil/chipped/damaged** within radius 2 → crafted at the bow's location; anvil damaged (the matched anvil); particle enchanted_hit; sound `block.anvil.use` v1 p1.4.
- **Use:** right-click (either hand) cancels normal use; blocked if `pvp_restrict_mode` in {hazard-restricted, damage-isolated, no-player-contact}: `&8[&bAlmost Sniper&8] &cThis bow is disabled while server protection is active.`; 1 s cooldown message `… &7The bow is on cooldown.`; sets "ready" flag; sound `entity.arrow.shoot` v0.8 p1.2; **shoots an arrow at speed 3**; bow loses **1 durability**.
- **Launch:** arrow with "ready" flag → gravity **disabled**; records launch location + shooter UUID.
- **Damage (arrow hit):** cancel vanilla damage; ignore self-hit; `damage = distance_from_launch * 0.25`, min 1. For **players**: blocked with action bar `&cPlayer damage is disabled while protection is active.` if mode ∈ {pvp-disabled, grief-restricted, hazard-restricted, damage-isolated, no-player-contact}; shooter must have `pvp_choice` true (`&cPvP is disabled for the shooter.`); victim must have opted in (`&cPvP cannot start because you have not opted in.`); remaining HP = health − damage, **floored at 0.5** (never kills players). Non-players: remaining = health − damage (can kill). Sets health directly (ignores armour; **no combat tag, no damage event for other plugins**); sound `entity.arrow.hit_player` v0.8 p1.
- Arrow tracking cleaned 1 tick after a projectile hit; on quit clears ready/last_used.

#### 3.9.5 Harvest Hoe
- `netherite_hoe` named `&a&lHarvest Hoe` (not glinting, not unbreakable); lore `&7Harvests mature crops and replants them.` / `&7Normal harvests consume a matching seed.` / `&eSneak + right-click a crop: &farea harvest` / `&7Area harvests replant without consuming seeds.` / `&8Durable, but not unbreakable.` / `&8Crafted at an anvil.`
- **Craft:** dropped **1 netherite_hoe** (non-Harvest) + **4 diamond** + **2 gold_block**, within 1.5 blocks, **anvil (plain)** within radius 1; anvil below hoe damaged; particle enchanted_hit; sound `block.anvil.use` v1 p1.2.
- **Crops:** wheat, carrots, potatoes, beetroot, nether_wart. Mature: nether wart age 3, others age 7. Seeds: wheat→wheat_seeds, carrots→carrot, potatoes→potato, beetroot→beetroot_seeds, nether_wart→nether_wart.
- **Break (with hoe in main hand, mature crop):** cancel; if player has seed: drop drops, set age 0, remove 1 seed; if no seed: drop drops, **block becomes air**. Hoe −1 durability. Action bar: `&8[&aHarvest Hoe&8] &7Crop harvested and replanted.` or `… &7Crop harvested. &cNo matching seed to replant it.`
- **Sneak + right-click crop (main hand):** area harvest in radius **3** around clicked block: all mature crops harvested, age reset to 0 (no seed consumption; seed check skipped); hoe −1 durability **per crop**; action bar `&7Harvested and replanted &f<n> &7crops.` or `&7No mature crops in range.` (Spherical radius per Skript `blocks in radius`.)
- **Enchanting blocked:** `&8[&aHarvest Hoe&8] &cThis hoe cannot be enchanted.` (action bar, cancel).

#### 3.9.6 Amethyst Waystone (largest module)
- `amethyst_shard` named `&5&lAmethyst Waystone`, glint, lore: `&7Right-click a block to bind it.` / `&7Right-click again to teleport there.` / `&8Cooldown: 30 seconds | XP cost by distance` / `&8ID: <random uuid>`.
- Identification: first lore line (colour stripped, lowercase) starts with `right-click a block to bind it`. ID read from lore line containing `ID: `.
- **Craft:** dropped **1 amethyst_shard** (non-waystone) + **1 ender_pearl** + **1 chorus_fruit**; **enchanting_table** within radius 1; items within 1.5; all killed; drop new waystone (new UUID); particle enchanted_hit; sound `block.enchantment_table.use` v1 p1.2.
- **Defaults (persisted, editable):** `max_range` 500, `blocks_per_xp` 25, `minimum_xp` 5, `maximum_xp` 40, `cross_dimension_fee` 10, `cross_dimension_enabled` true. Option constants: cooldown 30 s, prefix `&8[&5Waystone&8]`, admin perm `waystone.admin`.
- **Right-click (either hand holding waystone):** cancel; ensure item has ID (add one if missing and write back to hand).
  - If a block was clicked and **no destination yet**: set clicked block to **budding_amethyst**, put **structure_void** on the block above, store destination = clicked block location; `&aWaystone bound to the new budding amethyst.`; sound `block.amethyst_block.place` v1 p1.2.
  - If a block was clicked and destination exists → execute `/waystone teleport`.
  - No block clicked: if cooldown active → action bar `&7Waystone is on cooldown.` else `/waystone teleport`.
- **`/waystone [teleport|reset|settings] …`** (tab complete: teleport/reset/settings; settings: status, range, blocks-per-xp, minimum-xp, maximum-xp, cross-fee, dimensions → on/off).
  - `teleport`: require held waystone (`&cYou must hold an Amethyst Waystone.`); ID present (`&cThis waystone has no valid item ID. Craft a new one.`); destination bound (`&eRight-click a block first to bind your waystone.`); destination block must still be budding_amethyst (`&cYour budding amethyst is missing. Bind a new destination by clearing the old one with an admin.`); target = block above; must be unobstructed (feet & head air/structure_void; `&cThe destination is obstructed.`); cooldown (action bar); cross-dimension if worlds differ (disabled → `&cCross-dimensional travel is disabled.`).
    - Distance: cross-dim → 0; else `distance(player, target)`; if > `max_range` (same dim): `&cThat destination is <d> blocks away, beyond the &e<range> block &crange limit.` + `&7At most, you could teleport <range> blocks for &e<cost> XP&7.`
    - Cost = `ceil(distance / blocks_per_xp)` clamped to [min,max], plus `cross_dimension_fee` if cross-dim.
    - Insufficient XP (uses `total experience` **points**): `&cYou need &e<cost> XP &cto travel <round(distance)> blocks, but only have &e<round(avail)> XP&c.` + `&7With your XP, you could travel about &e<round(maxDist)> blocks &7at most.` (maxDist = (avail − min_xp) × blocks_per_xp, floored 0, capped at range; 0 for cross-dim).
    - Success: console `experience add <player> -<cost> points`, teleport, store cooldown, sound `block.amethyst_block.chime` v1 p1.1, `&aTeleported for &e<cost> XP&a.`
  - `reset <id>` (perm): deletes destination + cooldown for that ID; `&aReset the waypoint with ID &e<id>&a. Its holder must bind a new destination.` / usage `&cUsage: &e/waystone reset <waystone UUID>` / no-perm `&cYou do not have permission to reset waypoints.`
  - `settings` (perm): no arg or `status` prints 6 lines (Range, XP price, Minimum XP, Maximum XP, Cross-dimensional fee, Cross-dimensional travel enabled/disabled). Setters with validation (range>0, blocks-per-xp>0, min≥0 & ≤max, max≥0 & ≥min, cross-fee≥0; dimensions on/off); messages end with `. GUI limits are bypassed.` for numeric setters. Unknown: `&cUnknown setting. Use &e/waystone settings status&c for the available settings.`; missing value: `&cUsage: &e/waystone settings <range|blocks-per-xp|minimum-xp|maximum-xp|cross-fee|dimensions> <value>`.
  - No args: `&7Right-click a block while holding the waystone to bind it, then right-click again to teleport.`
- **Settings GUI** `&8Amethyst Waystone Settings` (3 rows, perm `waystone.admin`): slot 4 amethyst shard `&5&lWaystone Settings`; 10 compass `&bRange: &f<n> blocks` (left +25, right −25, clamp 100–1000); 12 experience bottle `&eXP price: &f<n> blocks/XP` (±5, min 5); 14 gold nugget `&6Minimum XP: &f<n>` (±1, min 1, pushes max up if exceeded); 18 emerald `&aMaximum XP: &f<n>` (±1, ≥ min); 16 redstone `&cCross-dimensional travel: &aENABLED|&cDISABLED` lore `&7Extra fee: &e<n> XP` (click toggles); 22 arrow Back (→ admin settings). **Note slot 18 is the first slot of row 2 — layout oddity retained from original.**
- Known quirk: waystone sets budding amethyst without drops; cooldown applies per waystone ID.

### 3.10 -disable-private-messages.sk (**disabled by `-`**)
On command: strip `/`; if in `{msg,tell,w,whisper,m,r}` or `minecraft:<same>` → cancel + `&cPrivate messaging commands are disabled.` Implement as config `block-private-messages: false`.

### 3.12 pvp-settings.sk — Global protection modes
Variable `{pvp_restrict_mode}` default `unrestricted`. Options: perm `pvp-settings.admin` (**declared but `/pvp-restrict` checks `executor has permission`**), no-perm msg `&cYou do not have permission to use this command.`, prefix `&8[&cPvP-Protect&8]`.
Modes (ordered): `unrestricted`, `pvp-disabled`, `grief-restricted`, `hazard-restricted`, `damage-isolated`, `no-player-contact`.
- **Join:** 10 blank lines; wait 2 ticks; welcome message per mode:
  - unrestricted `&aWelcome! &7Global PvP protection is &einactive&7. All actions are allowed.`
  - pvp-disabled `&eWelcome! &7Global PvP protection is active: player damage is disabled.`
  - grief-restricted `&6Welcome! &7Active restrictions: PvP damage, TNT, and explosions are disabled.`
  - hazard-restricted `&cWelcome! &7Active restrictions: PvP, explosions, TNT, fire, lava, end crystals, wind charges, and other hazards are restricted.`
  - damage-isolated `&4Welcome! &7Active restrictions: all player damage, PvP, explosions, TNT, and hazards are disabled.`
  - no-player-contact `&4Welcome! &7EMERGENCY protection is active: all damage and hazards are disabled. Keep at least 10 blocks away from other players.`
- **`/pvp-restrict [mode] [--silent]`:** no arg → current mode + 6 explanation lines (`&8- &a<mode>&7: …`). Valid mode → set + broadcast unless arg2 is `silent`/`--silent`; invalid → `&cInvalid mode! Usage: /pvp-restrict <…> [--silent]`. Broadcasts:
  unrestricted `&aPvP protection is now unrestricted. &7All gameplay actions are enabled.` · pvp-disabled `&ePvP protection is now active. &7Player-versus-player damage is disabled.` · grief `&6PvP protection is now active. &7PvP damage, TNT, and explosions are disabled.` · hazard `&cPvP protection is now active. &7PvP, explosions, TNT, fire, lava, end crystals, wind charges, and other hazards are restricted.` · isolated `&4Damage isolation is now active. &7All player damage, PvP, explosions, TNT, and hazards are disabled.` · contact `&4Emergency protection is now active. &7All damage and hazards are disabled, and players must keep 10 blocks apart.`
- **Damage of player:** modes grief/hazard/isolated/contact: cancel explosion damage (action bar `&cSorry! Explosion damage is disabled while the &e<mode> &cPvP restrictions mode is active.`); isolated/contact: cancel **all non-player-attacker damage** (`&cSorry! Taking damage is disabled while the &e<mode> &cPvP restrictions mode is active.`); any player attacker with mode ≠ unrestricted: cancel + attacker action bar `&cSorry! You can't attack other players while the &e<mode> &cPvP restrictions mode is active.`
- **Explode / Ignition:** cancel in grief/hazard/isolated/contact.
- **Right-click (hazard/isolated/contact):** cancel lava_bucket (`Lava placement`), end_crystal (`End crystals`), powder_snow_bucket (`Powder snow placement`), tool named containing `Flint and Steel` (`Fire and flint`), tool named containing `Wind Charge` (`Wind charges`) — message template `&cSorry! <X> are/is disabled while the &e<mode> &cPvP restrictions mode is active.` (exact wording per item in source: "Lava placement is disabled", "End crystals are disabled", "Powder snow placement is disabled", "Fire and flint are disabled", "Wind charges are disabled").
  (Original matches Flint/Wind Charge by **custom name**, so vanilla unnamed flint/wind charges are NOT blocked – likely bug; 1:1 = keep, recommended = block by material.)
- **Place (hazard/isolated/contact):** cancel TNT (`TNT placement`), powder snow (`Powder snow placement`), fire (`Fire placement`).
- **Every 5 ticks (no-player-contact):** detect which player has moved toward another player within the configurable `restrictions.emergency-distance` (default 10 blocks) and push only that approaching player away: vector from other→self, length 1.5, y = 0.2; stationary players are not pushed. Show the configured distance to the approaching player in the existing `restrictions.keep-distance` action bar.

### 3.13 pvp-choice.sk — Personal PvP opt-in
Prefix `&8[&bPvP&8]`, perm `pvp-choice.admin`, cooldown 30 s, combat tag 30 s.
Data: `{pvp_choice::uuid}` (true/false), `{pvp_cooldown}`, `{pvp_combat_started}`, `{pvp_temporary_until}`, `{pvp_temporary_token}`, `{pvp_request::<target uuid>}` = requester uuid, `{pvp_admin_log::*}` (max 100 entries, `"<now> &8- &f<text>"`).
`pvp_is_combat(p)`: true while <30 s since tag (clears tag otherwise).
**`/pvp [on [duration] | off | request <p> | accept | deny | time | status [p]]`** (tab: on, off, status, request, accept, deny, time; request→players)
- `on`: refuse during combat (action bar `&cYou cannot change PvP while you are in combat.`); cooldown message `&cPlease wait before changing your PvP status again.`; set true; if duration (timespan like `10m`/`1h`) → `pvp_temporary_until = now+duration`, token-guarded auto-off after duration if not in combat (`&7Your temporary PvP period has ended.`), message `&aPvP enabled for <arg>. &7Both players must opt in.`; invalid duration → `&cInvalid duration. Use examples such as &e10m&c or &e1h&c.` (note: PvP stays enabled but cooldown not set in that error path — original ordering); else `&aPvP is now enabled for you. &7Both players must opt in.`; set cooldown.
- `off`: same checks; `&cPvP is now disabled for you. &7Other players cannot deal PvP damage to you.`
- `request <p>`: usage `&cUsage: &e/pvp request <player>`; not found `&cPlayer not found or not online.`; self `&cYou cannot send a PvP request to yourself.`; sender `&aPvP request sent to &e<name>&a.`; target `&e<sender> &7wants to PvP with you. Use &e/pvp accept &7or &e/pvp deny&7.`
- `accept`: none → `&cYou have no pending PvP request.`; sets **both** to true (bypasses cooldown/combat); `&a<name> accepted your PvP request.` / `&aPvP request accepted. Both players are opted in.`
- `deny`: `&7PvP request declined.` / requester `&c<name> declined your PvP request.`
- `time`: `&7Temporary PvP expires in &e<timespan>&7.` or `&7Your PvP does not have a temporary expiry.`
- `status [p]`: other → `&7PvP status of &e<name>&7: &aenabled&7.|&cdisabled&7.`; self → `&7Your PvP: &aenabled&7. Server protection: &e<mode>&7.` / `&7Your PvP status: &cdisabled&7. Enable PvP with &e/pvp on&7.`; no arg → `&7Your PvP status: &aenabled&7. PvP is only possible when the other player has also opted in.` / `…disabled…`; unknown → `&cUnknown option. Use &e/pvp on [duration]&c, &e/pvp off&c, &e/pvp status&c, or &e/pvp request <player>&c.`
**`/pvp-admin [list|status|log|on <p>|off <p>|set <p> <on|off>] [--silent]`** (perm `pvp-choice.admin`; no-perm `&cYou do not have permission to do that.`): list/status/no-arg → `&7PvP status of currently online players:` + `&8- &f<name>&7: &aenabled|&cdisabled`; log → `&7Recent admin PvP changes:` + `&8- &f<entry>`; set/on/off target must be **online**; log entry `"<admin> enabled|disabled PvP for <target>"`; messages `&aPvP for &e<t> &awas enabled.` / `&cPvP for &e<t> &cwas disabled.`; target notice unless `--silent`: `&eAn administrator set your PvP status to &aenabled&e.` / `&cdisabled`.
**Join (after 5 ticks):** status line (`&7Your PvP status is still: &aenabled&7. Use &e/pvp off &7to disable it.` / `&7Your PvP status is: &cdisabled&7. Use &e/pvp on &7to opt in to PvP.`) + action bar `&ePvP: &f<true|false|<none>> &8| &eServer protection: &cACTIVE|&aINACTIVE` (via direct action bar).
**Damage of player (attacker player):** if mode ≠ unrestricted → (no cancel here; `pvp-settings` cancels) attacker bar `&cPvP is currently disabled by server protection.`; else attacker not opted in → cancel + `&cPvP is disabled for you. Use &e/pvp on &cto opt in.`; victim not opted in → cancel + `&cPvP cannot start because your opponent has not opted in.`; else set combat tags for both + bars `&cCombat tag active for 30 seconds. PvP cannot be disabled.`
Notes: PvP state persists; combat tag is lost on logout (no logout penalty). Ideas file §3.38.

### 3.14 restart-server.sk — `/restart-server <time|cancel>`
Perm `lts.restart`. Prefix `&8[&cServer&8]`. `cancel`: `&aThe scheduled server restart was cancelled.` / `&7There is no scheduled server restart.`; usage `&cUsage: /restart-server <time|cancel> &7(for example: 1 minute)`; parse Skript timespan (`1 minute`, `60 seconds`; invalid → `&cUse a valid timespan, for example: &f1 minute &cor &f60 seconds&c.`; ≤1 s → `&cThe restart time must be greater than one second.`); already scheduled → `&cA server restart is already scheduled.`; broadcast `&eServer restart scheduled in &c<dur>&e.`; action bar `&cServer restart in &e<remaining>` every second to all; at end broadcast `&cThe server is restarting now.` and console `stop`. (Plugin: accept `30s`, `5m`, `1 minute` formats.)

### 3.15 setname.sk — `/setname <player> <name|reset>`
Players; perm `setname.admin`. Sets `{setname::uuid}`, display name + tab list name; messages `&aThe display name of &e<player> &awas changed to &e<name>&a.` / `&aYour display name was changed to &e<name>&a by an admin.`; reset: `&aThe display name of &e<name> &awas reset.` / `&aYour display name was reset by an admin.` On join (+10 ticks) re-apply stored names. (Single-word names only due to `<text>`.) Note: this overrides group tab names set by groups.sk depending on timing (groups updates 2 ticks after join, setname 10 ticks) → setname wins on join.

### 3.16 silent-join.sk — `/silent-join <offline player>`
Console only. Stores `{silent_join::uuid}`; next join message set to empty and flag deleted. Message to sender `&aThe next join message for &f<name> &awill be suppressed.`

### 3.17 settings.sk — `/settings` GUIs
Prefix `&8[&bSettings&8]`; admin perm `settings.admin`. Five menus; all filled with grey stained glass pane named `" "`, all clicks/drags cancelled. Use an `InventoryHolder` per menu instead of title matching.

| Menu (title)                        | Rows    | Slots                                                                                                                                                                                                                                                                                                                                                                                          |
| ----------------------------------- | ------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Main `&8Settings`                   | 6       | 4 nether star · 10 PvP&Safety (diamond sword) · 12 Profile&Appearance (name tag → name colour menu) · 14 Groups (purple banner → prints group info) · 16 Admin (shield, admin only) · 20 Magnet (lodestone, admin only) · 22 DND distance (paper) · 49 Close                                                                                                                                   |
| PvP `&8PvP & Safety`                | 6       | 4 title · 10 toggle (diamond sword ENABLED / wooden sword DISABLED; combat + 30 s cooldown checks) · 12 status · 14 check-other info · 16 requests info · 28 temp PvP info · 30 combat tag (iron bars) · 32 cooldown info · 49 Back · 53 Close                                                                                                                                                 |
| DND `&8DND Settings`                | 3       | 4 title · 10 red concrete −1 · 13 compass current · 16 lime concrete +1 · 22 Back · 26 Close; range 1–100                                                                                                                                                                                                                                                                                      |
| Admin `&8Admin & Server Protection` | 6       | 10 unrestricted (emerald) · 11 pvp-disabled (golden apple) · 12 grief-restricted (tnt) · 13 hazard-restricted (lava bucket) · 14 damage-isolated (iron bars) · 15 no-player-contact (barrier) · 19 list PvP states (player head) · 21 server-lock toggle (redstone torch / torch) · 23 PvP log (writable book → runs `/pvp-admin log`) · 25 Magnet · 27 Waystone settings · 49 Back · 53 Close |
| Name colours                        | → §3.25 |                                                                                                                                                                                                                                                                                                                                                                                                |

Mode clicks in the admin menu broadcast short variants of the `/pvp-restrict` messages (see `settings.sk`) and reopen the menu. Non-admin click in Admin menu → close + `&cYou do not have permission to do that.` Copy lore/message strings from `settings.sk`.

### 3.18 minigames-world
- **spleef.sk (stub, not Spleef):** options `posStart` = `location(20, 42, 135, "minigames")`, `posEnd` = `location(9, 40, 148, "minigames")`. `isInArea(player)` returns true if x ≥ start.x AND x ≤ end.x AND y ≥ start.y AND y ≤ end.y AND z ≥ start.z AND z ≤ end.z (**note: start x=20 > end x=9, so the inequality can never be true → bug**; correct impl should normalise min/max). Prints debug broadcasts `X-coordinate is within range` etc. `/checkPosition` broadcasts `Position 1: …`, `Position 2: …`, then the result.
- **-fix-teleports-minigameworld.sk (disabled):** options `main_world: "mainworld"`, `minigame_world: "minigames"`. On teleport: leaving mainworld to another world saves `{last_location::uuid}`; entering minigames forces target to (0.5, 0, 0.5) with same yaw/pitch; entering mainworld restores last location. Make config toggle `minigame-teleport-fix: false`.
- **minigame-ideas.md:** design doc (see §3.38). The `/spleef …` command set (`setlobby`, `setspawn <1-6>`, `join`, `leave`, `status`, `start`, `stop`, perm `spleef.admin`, WorldGuard region `spleef_arena` with `build` flags) is *documented but not implemented* in the zip.

### 3.19 airtime.sk — `/airtime <player> <seconds>`
Players; **op-only** (manual check; `&cOnly operators can use this command.`). Not self (`&cYou cannot select yourself.`); seconds >0 (`&cThe duration must be greater than 0 seconds.`); not already (`&cThat player is already in airtime.`). Saves location, teleports target to (0, 100000, 0) in same world, sender `&a<name> was sent into the air for <n> seconds.`, after N seconds teleport back if online and clear flag. Fall damage cancelled while flagged. (If target quits/dies the original has edge cases — flag persisted; clear on quit in plugin.)

### 3.20 server-lock.sk — `/server-lock [on|off|status]`
Perm `lts.lockserver`; prefix `&8[&cServer Lock&8]`. Lock state defaults false. On join: players without `lts.lockserver.bypass` are kicked. Messages: `&cServer lock enabled. &7Only players with bypass permission may join.` / `&aServer lock disabled. &7All players may join.` / status enabled/disabled / usage `&7Usage: &e/server-lock <on|off|status>`. (Plugin improvement: use `AsyncPlayerPreLoginEvent`/`PlayerLoginEvent`.)

### 3.21 freeze.sk — `/freeze <player>`
Perm `freeze.admin`. Toggle `{frozen::uuid}`; sender `&c<name> &7has been frozen.` / `&a<name> &7can move again.`; target `&cYou have been frozen.` / `&aYou have been unfrozen.` `PlayerMoveEvent` cancelled while frozen (blocks look rotation too).

### 3.22 findblock.sk — `/findblock <radius> <block>`
Prefix `&8[&bFindBlock&8]`; max radius 32; scan batch 256 blocks/tick; highlight 5 s. No permission. Player only. Validation: `&cThe radius must be at least 1.`, `&cThe maximum radius is 32 blocks.`, `&cUnknown block type: &f<arg>`. Starts a new generation (cancels previous); sends `&7Searching a radius of &f<r>&7 for &f<block>&7...`. Scans spherical radius around the player, in batches (wait 1 tick per 256), spawns a **glowing `block_display`** entity at each match (block data copied, positioned at block corner `x−0.5`? — i.e. original offsets; recommended: place at block min corner `(bx, by, bz)`); stores markers; after scan `&aFound &f<n> &ablock(s). Highlighting them for 5 seconds.`; expiry loop (each tick) kills all markers. On quit and on plugin unload kill all markers. Display entities should be non-persistent/ marked invisible-to-saves to avoid orphan entities.

### 3.23 anvil-repair.sk
Right-click on anvil/chipped/damaged with **iron_ingot** (main hand first, else off hand): cancel; damaged→chipped, chipped→anvil, plain anvil → action bar `&8[&6Anvil Repair&8] &7This anvil is already undamaged.` (nothing consumed); consumes 1 ingot; sound `block.anvil.use` v0.8 p1.3; particle enchanted_hit; action bar `&aAnvil repaired by one level.` Preserve facing when changing material (Skript's `set block … to` resets facing? In Paper keep BlockData facing).

### 3.24 groups.sk
Prefix `&8[&5Groups&8]`; admin perm `groups.admin`. Data: `{groups::*}` (names), `{group::<name>::owner}` (uuid), `{group::<name>::owner_name}`, `{group::<name>::members::*}` (uuids), `{group_of::<uuid>}`, `{group_invite::<uuid>}` (one pending invite, group name).
**`/group [create|invite|accept|leave|info|kick|disband]`** aliases `/groups`, `/g`:
- `create <name>`: one-word name; errors `&cYou are already in a group.` / `&cThat group already exists.` / usage `&cUsage: &e/group create <name>`; broadcast `&d<player> &7created group &d<name>&7.`; tab updated.
- `invite <p>`: owner only (`&cOnly the group owner can send invitations.`; not in group `&cYou are not in a group.`); target online; target not in group (`&cThat player is already in a group.`); `&7You were invited to group &d<g>&7. Use &e/group accept&7.` / `&aInvitation sent to &e<name>&a.` (no expiry).
- `accept`: errors `&cYou have no pending group invitation.` / already in group; join; broadcast `&d<name> &7joined group &d<g>&7.`
- `leave`: owner blocked `&cAs the owner, you must disband the group with &e/group disband&c.`; `&7You left group &d<g>&7.`
- no arg / `info`: `&7You are not currently in a group.` or info (below).
- `kick <p>`: owner only (`&cOnly the group owner can remove members.`); target online; **no check that target is in the same group** (original quirk); `&c<name> was removed from the group.` / `&cYou were removed from group &d<g>&c.`
- `disband`: owner only (`&cOnly the group owner can disband the group.`); broadcast `&7Group &d<g> &7was disbanded.`
- Fallback usage: `&7/group create <name> | invite <spieler> | accept | leave | info | kick <spieler> | disband`
- `send_group_info`: `&7Group: &d<g>`, `&8- &7Owner: &f<owner_name>`, `&8- &7Members: &f<n>`, then `&8  • &f<member name>` per member.
**`/group-admin [list|info <g>|remove <player>|disband <g>]`** alias `/gadmin` (perm): list `&7Existing groups:` / `&8- &d<g> &7(<n> members, owner: <name>)`; errors `&cThat group does not exist.`, `&cThat player is not in a group.`; remove `&c<name> was removed from &d<g> &cby an administrator.` / `&cYou were removed from group &d<g> &cby an administrator.`; disband broadcast `&cGroup &d<g> &cwas disbanded by an administrator.` (does not refresh tab names of online members — original bug).
**Tab name** (`update_group_tab`): `&d[<group>] <colour><name>` or `<colour><name>`; colour from `{pvp_name_color}` mapped: black &0, dark_blue &1, dark_green &2, dark_aqua &3, dark_red &4, dark_purple &5, gold &6, gray &7, dark_gray &8, blue &9, green &a, aqua &b, red &c, light_purple &d, yellow &e; default (white) `&f`. Applied 2 ticks after join.

### 3.25 name-colors.sk — `/namecolor` (alias `/namecolour`)
Prefix `&8[&dName&8]`. Per player team `pvpname_<uuid>` created via console: `team add`, `team modify <team> color <color>`, `team join <team> <name>` (Paper: use `Scoreboard` API; team names have a 16-char limit in old versions — vanilla team names allow up to 16? In 1.21 limit removed. Use shorter ids if needed). Default colour `white` set at join (+5 ticks) and applied.
GUI `&8Name Colors` (6 rows): 4 name tag `&d&lYour Name Color`; wool slots: 10 black `&0Black`, 11 blue `&1Dark Blue`, 12 green `&2Dark Green`, 13 cyan `&3Dark Aqua`, 14 red `&4Dark Red`, 15 purple `&5Dark Purple`, 16 orange `&6Gold`, 19 gray `&7Gray`, 20 gray `&8Dark Gray`, 21 blue `&9Blue`, 22 green `&aGreen`, 23 cyan `&bAqua`, 24 red `&cRed`, 25 purple `&dLight Purple`, 28 yellow `&eYellow`, 29 white `&fWhite`; 49 arrow Back (→ main settings); 53 barrier Close; filler grey pane. Click → set colour, apply team colour, `update_group_tab`, message `&8[&dName&8] &aYour name color has been updated.`, reopen.

### 3.26 composter-nuuh.sk — "Weed"
Name constant `&r&lWeed`.
- Java config: `composter-nuuh.enabled` toggles the feature; `item-name`, `scan-interval-ticks`,
  `food-amount`, `saturation`, `effect-duration-seconds`, `effect-amplifier`,
  `particles-enabled`, `sounds-enabled`, `consume-sound-volume`, and
  `consume-sound-pitch`, and `consume-duration-seconds` customize its behavior.
  Weed uses Paper's real food/consumable components, so the client shows a short
  eating animation and effects are applied when consumption finishes. Disabling the feature cancels its
  scan task and ignores Weed interactions. The generated item is also marked with
  plugin metadata so configured names remain unambiguous.
- **Every 2 ticks:** a dropped `short grass`, `tall grass`, `fern`, or `large fern`
  directly in or above a composter is **renamed to `&r&lWeed`**. Grass dropped
  elsewhere is unchanged.
- **Right-click holding Weed (either hand), food level < 20:** cancel; +2 food, +1 saturation; potion effects for **10 seconds** each (amplifier 1 in Skript's "strength 1" syntax = level I): strength, speed, regeneration, haste, weakness, nausea; particles electric_spark + enchanted_hit; sounds `entity.generic.eat` v1 p1.2 and `block.enchantment_table.use` v0.7 p1.6; consumes 1 item.
(Original matches by *toString containing*; in plugin match `Material.SHORT_GRASS, TALL_GRASS, FERN, LARGE_FERN` and convert when dropped as items.)

### 3.27 dnd.sk — Do Not Disturb
Prefix `&8[&6DND&8]`; defaults: warning distance 10, interval 1 s. Data: `{dnd::enabled::uuid}`, `{dnd::aliases::uuid::*}`, `{dnd::warning-distance::uuid}` (persisted per player, 1–100), test entity vars. **Enabled & aliases are cleared on every join.**
- **`/dnd [on|off|status|alias add|remove|list <name>|clear]`** alias `/donotdisturb`. `on`: `&aDo Not Disturb is now enabled.` + `&7Nearby players will be informed when they mention your name.`; `off`: `&aDo Not Disturb is now disabled.` and **deletes aliases**; `clear`: `&7All of your DND aliases have been removed.`; `status`: `&7Status: &aenabled&7.` + `&7Aliases: &f<list>`/`&fnone`, or `&7Status: &cdisabled&7. Use &e/dnd on&7 to enable it.`; alias add `&aAdded &e<n> &aas a DND alias.`, remove `&aRemoved &e<n> &afrom your DND aliases.`, list `&7Aliases: &f…` / `&7You have no DND aliases.`; usage `&7Use &e/dnd alias add <name>&7, &e/dnd alias remove <name>&7, or &e/dnd alias list&7.`; no-arg `&7/dnd on|off|status` + `&7/dnd alias add|remove|list <name>`; unknown `&cUnknown option. Use &e/dnd status&c for help.` (`aliases` accepted as synonym for `alias list`).
- **Chat matching** `dnd_is_match(text, candidate)`: lower-case both; required = max(3, ceil(len(candidate)/2)) capped to len(candidate); true if **any substring of the candidate of length `required`** (sliding window) is contained in the message. For each *other* player with DND enabled, if the message matches their name or any alias → `tellraw` to the sender: `[{text:'[DND] ',color:'gold'},{text:'<name>',color:'yellow'},{text:' is currently not accepting interruptions.',color:'gray'}]`. (Message is still delivered normally.)
- **Every 1 s:** per viewer, collect names of DND players (other, same world, within viewer's warning distance) (+ test armour stand); format 1: `A`, 2: `A and B`, 3+: `A, B, and C` (Skript: `A, B, and C`); show via `ab_show(viewer, "&6DND &8| &e<names> &7is currently not accepting interruptions.", priority 20, 2 s)`.
- **`/dnd-test [summon|remove]`** (perm `dnd.test`): spawns a gravity-less armour stand named `DNDTest-<1000-9999>` at the player; `&aSpawned test DND armor stand &e<name>&a.` / `&cA DND test armor stand already exists.` / `&aRemoved the test DND armor stand.`; chat-mention gives `&e<name> &7is currently not accepting interruptions.`

### 3.28 actionbar-manager.sk — shared service
API: `ab_show(viewer, message, priority, duration)`; `ab_clear(viewer)`.
Rules: if an unexpired message with **higher** priority exists → ignore new; else replace. Rendered every **2 ticks**; clears when expired. On quit clear.
Priorities in use: Chat indicator **10**, DND **20**, no-player-contact **30**.

Java implementation: `com.tyct.lifetimeserverplugin.utils.ActionbarHandler`.
Every module can access the shared instance with `ActionbarHandler.get()` (or
`ActionbarHandler.get(plugin)`) and call `send(...)`/`show(...)`. These methods
queue a message; the highest-priority
unexpired message is rendered every 2 ticks, and lower-priority messages become
visible after higher-priority messages expire. The overload with `overwrite = true`
replaces queued messages at the same or lower priority while preserving higher
priority messages, preventing lower-priority scripts from flickering them.
`clear(player)`
removes all queued messages and clears the action bar. Durations must be positive;
player quit and plugin shutdown clear the associated state.

### 3.29 front-follow.sk — OP-only tools
Option `frontfollow_distance: 3`. Commands (players; manual `op` check `&cOnly operators can use this command.`): `/frontfollow <player|stop>`, `/frontspin <player|stop>`, `/frontaway <player|stop>`; self → `&cYou cannot select yourself.`; not online → `&cThat player is not online.`
- followed: target teleported every tick to 3 blocks in front of the OP, `yaw = OP yaw + 180`, `pitch = −OP pitch`. Message `&a<target> will now stay 3 blocks in front of you and face you.` Stop: `&aFront-follow stopped.`
- spin: same position, yaw increments 18°/tick (wrap at 360), pitch 0; `&d<target> is now spinning dramatically in front of you.`; stop `&aFront-spin stopped.`
- away: yaw = OP yaw, pitch = OP pitch; `&e<target> will now stay 3 blocks in front of you and face away from you.`; stop `&aFront-away stopped.`
- Offline target auto-clears.

### 3.30–3.32 Notes files (`-assistant-memory.md`, `-ideas.md`, `minigame-ideas.md`)
Docs only, no runtime behaviour. PvP ideas still unimplemented: arenas/whitelist, `/duel`, offline-player admin, `/pvp on confirm`, stats. Minigame doc: lifecycle (Lobby → Prep → Countdown → Running → Ending → Cleanup), arena-namespaced state, Spleef/KotH/Tag/Hot Potato/Parkour/Sumo roadmap, WorldGuard region `spleef_arena` + `/spleef setlobby|setspawn|join|leave|status|start|stop` (perm `spleef.admin`) — documented, not implemented.

---

## 6. Known quirks in the original (decide 1:1 vs fix)

- `spleef.sk` area check is inverted (start x 20 > end x 9) → never true; normalise min/max.
- Item-wish `next-id` is not reloaded → IDs restart at 1; persist the counter.
- Hazard blocking of Flint & Steel / Wind Charge matches custom **names**, not materials.
- `/yeet`, `/findblock`, `/scale`, `/saferoom` etc. have no permission; `/airtime`, `/frontfollow|spin|away` use a hard `isOp()` check.
- Saferoom allowlist stores **names**, not UUIDs.
- `indicator-interval-seconds` in customchat.yml is unused (indicator refreshes every 1 s).
- `/group kick` doesn't verify same group; `/group-admin remove|disband` don't refresh tab names.
- Waystone settings GUI puts Max-XP in slot 18 (first slot of row 2).
- Almost Sniper sets health directly (bypasses other plugins, no combat tag).
- `/pvp on <invalid duration>` leaves PvP enabled; GUI toggle ignores temp-PvP token.
- Magnet / crafting watchers scan all dropped items every 2 ticks (perf).
- Server lock kicks on join instead of at login.

## 7. Plugin-only additions

### No-snow blocks

`/nosnow <add|remove|list> [block]` (alias `/snowfree`) persists a list of block
materials in `no-snow-blocks` in `config.yml`. During weather-based block
formation, new `snow` above a configured block is cancelled; existing snow is
not removed, and entity-created block forms such as snow-golem trails remain
unaffected. Requires `lts.nosnow`.
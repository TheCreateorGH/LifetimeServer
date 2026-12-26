# Plan: Paper 26.3 Subplugin – Player Information

A complete overview of all data that can be read about a player via a command.

## 1. Identity & Connection

* [ ] **Name & DisplayName:** The actual Minecraft name and any nicknames/prefixes from chat.
* [ ] **UUID:** The account's unique identifier.
* [ ] **Online status:** Online or offline (for offline players, only saved data is available).
* [ ] **IP address & port:** Current connection *(warning: only show this to admins/mods with the appropriate permission!)*.
* [ ] **Ping:** Current latency in milliseconds.
* [ ] **Client info:** Language/locale used (e.g. `en_us`), client brand (e.g. Vanilla, Fabric, Lunar, Badlion), and protocol version.

## 2. Position & Environment

* [ ] **World & dimension:** Name of the current world (Overworld, Nether, End, custom world).
* [ ] **Coordinates:** Exact position (`X`, `Y`, `Z`) and look direction (`Yaw`, `Pitch`).
* [ ] **Biome:** Current biome at the player's position.
* [ ] **Respawn point:** Coordinates of the set bed or respawn anchor.
* [ ] **Environment:** Block directly below the player, current light level, weather at their position.

## 3. Status & Vitals

* [ ] **Health:** Current hearts / maximum hearts.
* [ ] **Food & saturation:** Food level, saturation, and exhaustion.
* [ ] **XP:** Current level and progress bar (`0.0` to `1.0`).
* [ ] **States:** Game mode (`Survival`, `Creative`, `Spectator`, etc.), air under water, fire ticks (is the player on fire?), fall distance.
* [ ] **Movement (basic):** Is the player flying, swimming, sneaking, sprinting, or riding?
* [ ] **Active effects:** List of all active potion effects, including strength and remaining duration.

## 4. Inventory & Equipment

* [ ] **Hands:** Item in the main and off hand (including enchantments/metadata).
* [ ] **Armor:** Helmet, chestplate, leggings, boots.
* [ ] **Ender chest:** Contents of the ender chest (or number of occupied slots).
* [ ] **Open GUI:** Which inventory/menu the player currently has open (e.g. chest, crafting table, anvil).

## 5. History & Statistics

* [ ] **Timestamps:** First join (`firstPlayed`), last login/logout (`lastSeen`).
* [ ] **Play time:** Total play time on the server (via `Statistic.PLAY_ONE_MINUTE`).
* [ ] **Combat & survival:** Number of deaths, player kills, mob kills.
* [ ] **Activity:** Blocks broken/placed, distance traveled (walking, boat, elytra).

## 6. Permissions & Moderation

* [ ] **OP status:** Whether the player is an operator.
* [ ] **Whitelist & ban:** Whether they are on the whitelist or have been banned currently/in the past.
* [ ] **Visibility:** Whether the player is hidden by a vanish plugin or spectator mode.

## 7. Movement: WASD input vs. external knockback

> **Note:** In the Bukkit/Paper API this should be separated via events and vectors, since `PlayerMoveEvent` fires on every position change.

* [ ] **Active input vs. external knockback:** Distinguish whether the player controls themselves (WASD/jump) or is moved passively (water current, bubble column, piston, knockback, vehicle/mount).
* [ ] **WASD / input state:** Read via `PlayerInputEvent` / `Input` which direction keys (`forward`, `backward`, `left`, `right`, `jump`, `sneak`, `sprint`) are currently pressed.
* [ ] **Movement vector & speed (`Vector`):** Current velocity (`player.getVelocity()`) plus horizontal and vertical speed in blocks/second.
* [ ] **Last own movement:** Timestamp of the last *active* position change (useful for AFK or anti-cheat checks).
* [ ] **Water & current influence:** Check whether the player is in water/lava, being pushed by a current, or accelerated by a knockback.

## 8. Current session

> **Note:** Data for the current session must be stored in memory (e.g. `Map<UUID, Long>`) on `PlayerJoinEvent`.

* [ ] **Session start time:** Exact time/timestamp of the current login.
* [ ] **Current session duration:** Elapsed time since login (e.g. `1h 24m 10s`), calculated live when running the command.
* [ ] **AFK / idle time in this session:** Time since the last active input or movement during the current session.
* [ ] **Session count / history today:** How many times the player has joined today or during this server runtime.

## 9. Network & anti-cheat / client behavior

* [ ] **TPS feel / packet rate:** How many packets the player sends per second (useful against spam/lag/crashing attempts).
* [ ] **Reach / click behavior (CPS):** Average clicks per second (left and right) over a short period.
* [ ] **Client brands & mods:** Known plugin channels (`getListeningPluginChannels()`), indicating certain mods (e.g. Voice Chat, LabyMod, Replay Mod).
* [ ] **Chunk load status:** Number of chunks loaded around the player plus their personal view/simulation distance.

## 10. Interaction & world actions

* [ ] **Last interactions:** Last block broken, last block placed, last item used (including timestamps).
* [ ] **Last damage:** Who or what damaged the player last (player, mob, fall damage, lava) and how much.
* [ ] **Last chat message / last command:** *(admin permission only)* the player's last inputs.
* [ ] **Current focus (`getTargetEntity` / `getTargetBlock`):** Which block or entity the player is currently looking at (including distance).

## 11. Economy, plugins & progression (soft dependencies)

* [ ] **Vault / economy:** Current balance.
* [ ] **LuckPerms / permissions:** Primary group, all assigned groups, temporary ranks, and active prefixes/suffixes.
* [ ] **PlaceholderAPI:** Any custom placeholders displayed directly.
* [ ] **Claims / land:** Whether the player is currently in someone else's or their own claim (e.g. WorldGuard, GriefPrevention).

## 12. Technical output & comfort features

* [ ] **Live monitor mode (`/pinfo <player> --watch`):** Update key values (position, speed, WASD input, ping, HP) live in the action bar or boss bar.
* [ ] **Export / snapshot:** Export all current information on demand as JSON or text paste (or via a Discord webhook).
* [ ] **Offline fallback:** A clearly separate view for offline players with saved data (last position, IP history, play time, bans).
# Skript → Paper Plugin: Migration Index (remaining work)

Source: `skfiles.zip` (41 entries: 38 files + 3 directories, ~194 KB).
Original runtime: **Skript 2.17.1 + skript-yaml 1.7.2** on a Paper server (Minecraft 1.21+, uses `minecraft:scale`, `jump_strength`, mace, wind charge, structure void, etc.).

> Convention in this document: `&x` = legacy colour codes (use `LegacyComponentSerializer.legacyAmpersand()`), `{var}` = Skript global variable, `{_x}` = local. "Message" strings are given verbatim so the plugin can reproduce them 1:1.

> **Scope of this file:** behaviour/spec per Skript module **NOT YET implemented**. Implemented modules are documented in `DOCS.md`. Where to put each piece in the plugin (classes, managers, event routing, plugin.yml, data schema, build order) is in `cindex.md` (§2); conventions are in `AGENTS.md`. Strings not repeated here must be copied 1:1 from the original `.sk` files.

---

## 0. How to read the file names

- **A leading `-` disables a Skript script.** `-ideas.md` and `-assistant-memory.md` are plain notes. Implement disabled scripts as **config toggles defaulting to `false`**.
- Completed migrations are removed from `oldSkScripts`; the manifest below remains the source of truth for migration status.
- Skript "options" (`{@name}`) → plugin constants/config.
- Skript "every N ticks" → `BukkitScheduler` repeating tasks. "wait" → delayed task.

---

## 1. File manifest

| #   | Spec  | Path                               | Module                    | Done  | Notes                   |
| --- | ----- | ---------------------------------- | ------------------------- | ----- | ----------------------- |
| 1   | 3.1   | scripts/scale.sk                   | Player scale              | **y** | → DOCS.md §3.1          |
| 2   | 3.2   | scripts/custom-chat.sk             | Chat areas                | **y** | → DOCS.md §3.2          |
| 3   | 3.2   | config.yml (`customchat:` section) | Chat areas config         | **y** | → DOCS.md §3.2          |
| 5   | 3.4   | scripts/saferoom.sk                | Saferoom TP + allowlist   | **y** | → DOCS.md §3.4          |
| 6   | 3.5   | scripts/help.sk                    | `/serverhelp`             | **y** | → DOCS.md §3.5          |
| 7   | 3.6   | scripts/yeet.sk                    | `/yeet`                   | **y** | → DOCS.md §3.6          |
| 9   | 3.7   | scripts/item-wishes.sk             | Item wishes               | n     | spec below (§3.7)       |
| 10  | 3.8   | scripts/custom-items.sk            | `/citems` catalog         | **y** | → DOCS.md §3.8          |
| 11  | 3.9.3 | scripts/items/stormbreaker.sk      | Item                      | **y** | → DOCS.md §3.9.3        |
| 12  | 3.9.4 | scripts/items/almost_sniper.sk     | Item                      | **y** | → DOCS.md §3.9.4        |
| 13  | 3.9.2 | scripts/items/magnet.sk            | Item; settings deferred   | **y** | → DOCS.md §3.9.2        |
| 14  | 3.9.6 | scripts/items/amethyst-waystone.sk | Item; settings deferred   | **y** | → DOCS.md §3.9.6        |
| 15  | 3.9.5 | scripts/items/harvest_hoe.sk       | Item                      | **y** | → DOCS.md §3.9.5        |
| 18  | 3.12  | scripts/pvp-settings.sk            | Global protection modes   | **y** | → DOCS.md §3.12         |
| 19  | 3.14  | scripts/restart-server.sk          | Restart countdown         | **y** | → DOCS.md §3.14         |
| 20  | 3.15  | scripts/setname.sk                 | Nicknames (display names) | **y** | → DOCS.md §3.15         |
| 21  | 3.16  | scripts/silent-join.sk             | Silent join               | **y** | → DOCS.md §3.16         |
| 22  | 3.17  | scripts/settings.sk                | `/settings` GUIs          | n     | spec below (§3.17)      |
| 27  | 3.20  | scripts/server-lock.sk             | Lockdown                  | **y** | → DOCS.md §3.20         |
| 28  | 3.21  | scripts/freeze.sk                  | `/freeze`                 | **y** | → DOCS.md §3.21         |
| 29  | 3.22  | scripts/findblock.sk               | `/findblock`              | **y** | → DOCS.md §3.22         |
| 30  | 3.13  | scripts/pvp-choice.sk              | Personal PvP opt-in       | n     | spec below (§3.13)      |
| 31  | 3.23  | scripts/anvil-repair.sk            | Iron repairs anvil        | **y** | → DOCS.md §3.23         |
| 32  | 3.24  | scripts/groups.sk                  | Groups + tab names        | **y** | → DOCS.md §3.24         |
| 33  | 3.25  | scripts/name-colors.sk             | Colored names             | **y** | → DOCS.md §3.25         |
| 34  | 3.26  | scripts/composter-nuuh.sk          | "Weed" item               | **y** | → DOCS.md §3.26         |
| 35  | 3.27  | scripts/dnd.sk                     | Do Not Disturb            | **y** | → DOCS.md §3.27         |
| 36  | 3.28  | scripts/actionbar-manager.sk       | Action bar priority       | **y** | → DOCS.md §3.28         |
| 37  | 3.29  | scripts/front-follow.sk            | Front-follow tools        | n     | spec below (§3.29)      |
|     |       |                                    |                           | 25/30 | 4 remaining             |

---

## 3. Module specifications (not yet implemented)

### 3.7 item-wishes.sk

- File `plugins/Skript/item-whishes.yaml` (typo "whishes" retained; new plugin may use its own file). YAML structure: `wishes.<id>.{id,player,uuid,time,status,description}`; `status` initial `pending`. `next-id` held in `{itemwish::next-id}` (**bug: `next-id` is a Skript global NOT reloaded from file, reset to 1 on every restart if unset → colliding IDs**; persist it properly).
- `/itemwish <text>`: 3–500 chars (`&8[&bItem Wish&8] &cYour description must be at least 3 characters long.` / `…at most 500 characters long.`); success `&aYour item wish was saved under ID &e#<id> &a.`
- `/itemwishes`: lists own (match by name OR uuid): `&e#<id> &7[<status>]&f <description>`; none → `&7You have not submitted any item wishes yet.`
- `/itemwish-delete <number>` / `/itemwish-edit <number> <text>`: perm `item-wishes.admin`; not found → `&cThe item wish &e#<n> &cwas not found.`; deleted `&aThe item wish &e#<n> &awas deleted.`; edit validates 3–500 chars (`&cYour description must be at least 3 characters long.` / `…at most 500…`), success `&aThe item wish &e#<n> &awas updated.`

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

### 3.29 front-follow.sk — OP-only tools

Option `frontfollow_distance: 3`. Commands (players; manual `op` check `&cOnly operators can use this command.`): `/frontfollow <player|stop>`, `/frontspin <player|stop>`, `/frontaway <player|stop>`; self → `&cYou cannot select yourself.`; not online → `&cThat player is not online.`

- followed: target teleported every tick to 3 blocks in front of the OP, `yaw = OP yaw + 180`, `pitch = −OP pitch`. Message `&a<target> will now stay 3 blocks in front of you and face you.` Stop: `&aFront-follow stopped.`
- spin: same position, yaw increments 18°/tick (wrap at 360), pitch 0; `&d<target> is now spinning dramatically in front of you.`; stop `&aFront-spin stopped.`
- away: yaw = OP yaw, pitch = OP pitch; `&e<target> will now stay 3 blocks in front of you and face away from you.`; stop `&aFront-away stopped.`
- Offline target auto-clears.

---

## 6. Known quirks in the original (decide 1:1 vs fix)

- Item-wish `next-id` is not reloaded → IDs restart at 1; persist the counter.
- Hazard blocking of Flint & Steel / Wind Charge matches custom **names**, not materials.
- `/yeet`, `/findblock`, `/scale`, `/saferoom` etc. have no permission; `/frontfollow|spin|away` use a hard `isOp()` check.
- Saferoom allowlist stores **names**, not UUIDs.
- `indicator-interval-seconds` in customchat.yml is unused (indicator refreshes every 1 s).
- `/group kick` doesn't verify same group (preserved quirk); Java implementation refreshes tab names on `/group-admin remove` and `/group-admin disband`.
- Waystone settings GUI puts Max-XP in slot 18 (first slot of row 2).
- Almost Sniper sets health directly (bypasses other plugins, no combat tag).
- `/pvp on <invalid duration>` leaves PvP enabled; GUI toggle ignores temp-PvP token.
- Magnet / crafting watchers scan all dropped items every 2 ticks (perf).
- Server lock kicks on join instead of at login.

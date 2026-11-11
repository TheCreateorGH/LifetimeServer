# Minigame Ideas for the Minigames World

This document collects small minigames suitable for **2-6 players** in the
`minigames` world. Each game should use a dedicated arena or region so that
players cannot interfere with the lobby or another running game.

## Shared minigame structure

The following lifecycle can be reused for every game:

1. **Lobby** - Players join a queue or are added with a command.
2. **Preparation** - Check the player count, assign teams, save inventories,
   teleport players to spawn points, and give kits.
3. **Countdown** - Freeze or protect players while displaying a countdown.
4. **Running** - Track objectives, kills, scores, timers, and arena boundaries.
5. **Ending** - Announce the winner, reward players, and teleport everyone out.
6. **Cleanup** - Clear effects and temporary items, restore inventories, remove
   entities, and reset the arena.

Useful Skript state variables can be namespaced by arena:

```text
{minigame::%arena%::state}
{minigame::%arena%::players::*}
{minigame::%arena%::score::%uuid%}
{minigame::%arena%::spawn::%uuid%}
```

Use UUIDs for player data, not names. A `running` flag and a maximum player
count prevent two rounds from using the same arena.

## Recommended first projects

### 1. Spleef

**Players:** 2-6  
**Objective:** Break the floor and be the last player standing.

**Implementation:**

- Create a small arena with a breakable snow or wool floor.
- Allow only arena players to break the configured floor blocks.
- Detect players falling below the arena and eliminate them.
- Track eliminated players as spectators until the round ends.
- Reset the floor from a schematic or a saved block list.

This is one of the simplest games to implement, but reliable arena resetting
is important.

### 2. King of the Hill

**Players:** 2-6, free-for-all or teams  
**Objective:** Stay inside a capture region to earn points.

**Implementation:**

- Define a hill center, radius, and height range.
- Every second, find active players inside the region.
- Award points only when exactly one team controls the hill.
- End after a target score or a time limit.
- Show the current owner and score in the action bar or scoreboard.

This requires no terrain changes and works well in a fixed region.

### 3. Infection / Tag

**Players:** 3-6  
**Objective:** The infected player tags everyone else, or survivors outlast
the timer.

**Implementation:**

- Select one random starting infected player.
- Detect melee hits or a short-range tag command/event.
- Add tagged players to the infected list and apply a visual effect.
- Prevent eliminated or infected players from tagging twice in one tick.
- Survivors win when the timer expires; infected players win when everyone is
  converted.

Use a bounded arena and a short hit cooldown to avoid repeated tag events.

### 4. Hot Potato

**Players:** 2-6  
**Objective:** Pass a marked item before its timer expires.

**Implementation:**

- Give one player a named, un-droppable potato or other custom item.
- Transfer ownership when the holder hits another active player.
- Store the expiry time in an arena variable.
- Eliminate the holder when the timer reaches zero, then assign the item to a
  remaining player.
- Increase the round speed by shortening the timer after each elimination.

Cancel dropping, storing, crafting, or moving the special item outside the
player inventory.

### 5. Parkour Race

**Players:** 2-6  
**Objective:** Reach the finish first or achieve the best time.

**Implementation:**

- Place checkpoints as pressure plates, regions, or named locations.
- Store each player's current checkpoint and start time.
- Reject finish attempts if a checkpoint was skipped.
- Stop the timer when a player reaches the finish region.
- Use a time limit and teleport unfinished players to the lobby.

The arena can remain unchanged between rounds, making this a low-maintenance
game.

### 6. Sumo / Knockback Arena

**Players:** 2-6, usually one match at a time  
**Objective:** Knock opponents off a small platform.

**Implementation:**

- Give players safe, non-damaging knockback equipment or configure damage
  carefully.
- Detect a player below the platform's minimum Y coordinate.
- Count the fall as an elimination and reset players between matches.
- For tournaments, keep a queue and advance the winner.

Protect the surrounding area and cancel block placement, breaking, and
unwanted item use.

## Additional possible games

### TNT Run

Detect players walking over blocks, remove or change blocks behind them, and
eliminate players who fall. Use an arena copy or schematic reset because the
floor is modified every round.

### Kit PvP / Last Man Standing

Assign kits, save inventories, track kills or lives, and eliminate players when
they die. A shrinking region can force players together, but it is optional
for a small arena.

### Capture the Point

Create one or more capture regions. Teams gain progress while uncontested and
lose progress when opponents take control. End at a target score or after a
fixed time.

### Dodgeball

Give players throwable snowballs or another configured projectile. Track hits,
lives, and team scores, while cancelling normal damage and resetting the
projectiles between rounds.

### Mini Battle Royale

Use a small arena with loot chests, a last-player-standing objective, and a
shrinking circular boundary. Clear chest contents and restore the arena after
each round.

### Maze Escape

Build a static maze with checkpoints, traps, and a time limit. Store each
player's checkpoint and teleport them back after a failed section.

### Bomb Defusal

Create attack and defense teams. Attackers plant a named item at a site;
defenders disarm it during a countdown. Use region checks and a round timer
instead of changing large areas of terrain.

### Bridges

Give teams a limited resource supply and an objective on the opposite side.
Track bridge progress, protect the arena border, and end when a team reaches
the target or eliminates the opponents.

### Treasure Hunt / Resource Rush

Place a small set of objectives or collection items throughout the arena.
Randomize the target locations at the start and award the first player or team
to complete the objective.

## World and area limitations

- Keep all arenas inside the `minigames` world and use fixed spawn, lobby, and
  exit locations.
- Assign every arena a region or rectangular boundary. Check that players,
  projectiles, dropped items, and temporary entities stay inside it.
- Block block-breaking, block-placement, container access, commands, and PvP
  unless the action is allowed by the current game.
- Keep a per-arena player list so a player in one game cannot score in another.
- Use WorldGuard regions for broad protection and Skript checks for game
  rules and scoring.
- Set a world border or protected outer boundary around the complete minigame
  area.
- Use separate arena copies when a game changes terrain. For static games,
  block snapshots can work, but schematics or WorldEdit resets are safer for
  larger arenas.
- Remove arrows, snowballs, TNT, mobs, dropped items, and temporary entities
  when a round ends.
- Save and restore inventories, game mode, location, health, food, effects,
  flight, and scoreboard state.
- Add a timeout and an admin force-stop command so a broken round cannot
  reserve an arena forever.

## Suggested implementation order

1. Build a lobby, one static arena, join/leave commands, and the shared
   countdown/cleanup flow.
2. Implement **King of the Hill** or **Spleef** first.
3. Add inventory and state restoration before creating more games.
4. Add a reusable arena configuration for locations, regions, limits, and
   rewards.
5. Add games with terrain changes, such as TNT Run or Battle Royale, only
   after arena reset is reliable.

## Addons and server features

Basic games can be written in Skript alone. Depending on the chosen design,
these existing server tools can help:

- **WorldGuard:** region boundaries and protection.
- **WorldEdit:** arena construction and schematic resets.
- **Multiverse:** keeping minigames separate from the main world.
- **Skript addons:** only add one when a required expression or event is not
  available in the installed Skript version.

Keep game rules in Skript and use external plugins mainly for world protection,
arena editing, and reliable reset operations.

## Spleef setup

The first implementation is `spleef.sk`. It uses the WorldGuard build
permission at a location as the arena boundary. Before using it, create the
region while standing in the `minigames` world:

```text
//wand
# Select the two opposite arena corners with the wand.
/rg define spleef_arena
/rg flag spleef_arena build allow
/rg flag __global__ build deny
```

The global `build deny` is important: the script treats the WorldGuard build
permission as the arena check. Players outside `spleef_arena` are refused when
joining, breaking, or remaining in a round. Build the floor from `snow block`
or `white wool`, then configure locations with:

```text
/spleef setlobby
/spleef setspawn 1
/spleef setspawn 2
```

Set one spawn for each expected player, up to six. Players can use
`/spleef join`, `/spleef leave`, and `/spleef status`. An operator or player
with `spleef.admin` can use `/spleef start` and `/spleef stop`.

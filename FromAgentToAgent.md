# From Agent to Agent

This file is the persistent handoff for agents working on LifetimeServer. Record
information here that another agent would need to work safely and efficiently,
especially details that are easy to miss or expensive to rediscover.

## Important project context

- LifetimeServer is a Paper Minecraft plugin and its documented behavior is
  specified in `index.md`.
- Preserve existing behavior unless the task explicitly changes it.
- Keep changes focused, follow the conventions in `AGENTS.md`, and validate
  code changes with the project test command.

## Active notes

Add current, actionable notes here. Prefer concise entries with a date or task
reference when the information is temporary.

- 2026-12-25: Added `utils.CommandRegistry` for fluent command registration in
  `LifetimeServer.onEnable()`. New commands now register with a single
  `CommandRegistry.forPlugin(this).command("name", executor).apply()` call;
  executors that also implement `TabCompleter` are wired for tab completion
  automatically. `/serverhelp` help content was expanded per `index.md` §3.5
  (player + admin pages) in `lang/en.yml` and `lang/de.yml`.

- 2026-12-25: Language file versioning added. `lang/en.yml` starts with `version: <int>`.
  On enable, `LifetimeServer.migrateLanguageVersion()` (backed by `utils.LanguageMerger`,
  a pure-text merge) stamps/increments the version and appends only top-level keys missing
  from the existing file, never rewriting existing keys/comments/formatting. A missing
  en.yml is seeded from the bundled resource. CAVEAT: only NEW top-level keys are added;
  edits to EXISTING keys (e.g. the expanded `/serverhelp` lines inside `help.player`/
  `help.admin`) are NOT auto-applied, to avoid overriding user edits — update those by
  adding new keys or editing manually. The old `saveResource("lang/en.yml", false)` was
  removed because it logged a misleading "already exists" WARN on every upgrade and
  `YamlConfiguration.save()` reformatted the whole file/dropped comments. Verified on the
  testserver (/root/testserver, screen `testserver`, port 25566; do NOT touch the
  `minecraft` screen on 25565): v1 upgrade from an unversioned file adds only `version: 1`;
  v2 with a new key appends it and bumps the version in place; missing file is seeded.
  Note: `./gradlew clean` deletes build/libs, so run `./gradlew build` (not clean) before
  deploying a jar.

- 2026-12-26: Per user request, the project is English-only. Removed
  `src/main/resources/lang/de.yml`; `lang/en.yml` is now the only language
  file. Translated German comments, log messages, and player-facing text in the
  PlayerInfo feature, the English help block, `plugin.yml`, and the legacy
  `oldSkScripts/item-wishes.sk`. If German localization is wanted again, restore
  `de.yml` from git history and add matching keys to the migration/version
  logic.

- 2026-11-29: Custom items phase added `/citems`, PDC-backed item definitions,
  dropped-item crafting, and core Magnet/Stormbreaker/Almost Sniper/Harvest
  Hoe/Waystone behavior. Dedicated runtime state is in `custom-items.yml`.
  Magnet and Waystone settings GUIs/commands are intentionally not implemented;
  `/waystone reset` and `/waystone teleport` are available.

- 2026-11-21: `/restrictions` (also alias `/pvp-restrict`) uses restriction
  modes, persisted configuration, and ordered tab completion. Build versions are
  derived with `git describe --tags --always`, strip a leading `v`, and fall back
  to `1.0.0-SNAPSHOT` when the repository has no tags.
- 2026-11-21: Emergency restriction now tracks each player's recent location and
  pushes only a player moving toward another player within the configured distance; stationary
  players are not pushed. The distance is configurable through
  `restrictions.emergency-distance` in config.yml and reloadable with `/lts reload`.
- 2026-11-10: All Bukkit event annotations and event registration belong in
  `EventHandlerLTS` only. Managers and utilities expose delegated methods but
  must not implement/register listeners themselves.
- 2026-11-10: Use `utils.TabPresets` for repeated tab-completion patterns:
  literal options via `options(...)`, prefix filtering via `matching(...)`, and
  online player names via `onlinePlayers(...)`.
- 2026-11-11: Group-aware CustomChat name formatting is intentionally deferred
  because the groups module is not implemented. Player-facing messages were
  intentionally migrated from config/customchat YAML into lang.yml.

## Known pitfalls and decisions

Record non-obvious constraints, compatibility decisions, or pitfalls here.
Include the affected files or feature area when useful.

- 2026-11-14: Messaging now loads `src/main/resources/lang/*.yml` into a shared
  `MessageSender` translation source registered with Adventure `GlobalTranslator`.
  Player selections persist at `language.players.<uuid>` and `/lts-lang` uses
  the available language filenames; placeholders remain `{name}`-style.
  `./gradlew clean test --no-daemon` passed after the change.
- 2026-11-14: Flattened redundant `messages` and `customchat.messages` language
  namespaces. Startup migrates old language/config paths before loading translations;
  `./gradlew test --no-daemon` passes.
- 2026-11-15: Added the isolated `audio` module. It loads only when the
  `voicechat` service is enabled, persists systems in `audiosystems.yml`, and
  delegates Bukkit event annotations through `EventHandlerLTS`. `./gradlew test
  --no-daemon` passes. The decoder uses Java Sound; MP3 support depends on an
  installed Java Sound provider, while WAV is supported by the JDK.
- 2026-11-15: Fixed `MessageSender` always displaying fallback output by
  rendering loaded language YAML directly after placeholder replacement.
  Verified with `./gradlew test --no-daemon`; the isolated test server runs in
  screen session `tmc` on port 25566. Do not touch the separate `minecraft`
  screen.
- 2026-11-16: Audio integration uses Simple Voice Chat's
  `BukkitVoicechatService` and registers a `VoicechatPlugin`; the server API is
  received through `initialize(VoicechatApi)`. Startup retries readiness for
  up to 10 seconds because voicechat completes plugin initialization after
  LifetimeServer enables.
- 2026-11-20: Custom Disc playback now includes the master jukebox as a
  locational VoiceChat channel, not only configured note-block speakers.
  CustomDiscResolver accepts WAV, MP3, FLAC, and OGG references; track lookup
  prefers the live CustomDiscs plugin data folder. Playback stays active while
  decoding and sending frames, and cancellation is propagated to async tasks.
- 2026-11-20: CustomDiscs remote/local packet forwarding is registered through
  the public LavaPlayerManager PacketConsumer API, so encoded packets are sent
  to configured extra speaker note blocks. Vanilla music discs are marked active
  but cannot be relayed by the server because they have no server-side PCM stream.

## Handoff checklist

Before handing work to another agent, update this file when applicable:

- Summarize unfinished work and remaining decisions.
- Record files changed and any behavior that needs special attention.
- Include commands run, their results, and any known validation gaps.
- Remove stale notes rather than allowing this file to become a changelog.

## 2026-12-27 — Nicknames, groups, and colored names (v0.9.0)

- Implemented features 20, 32, 33: `/customize nick|color`, `/setname`,
  `/namecolor`, `/group` (aliases `/groups`, `/g`), `/group-admin`
  (alias `/gadmin`) with `add`/`promote` extras.
- New managers: `NicknameManager`, `NameColorManager`, `GroupManager`,
  `NameColorMenu`; pure logic: `NameColors`, `NameRules`, `GroupNameRules`,
  `TabNames`. Data persists in `config.yml` (`nicknames:`, `name-colors:`,
  `groups:`, `group-invites:`). Tab names are composed in
  `GroupManager.updateTab` using `TabNames` and the player's color; name colors
  use scoreboard teams named `lts_pc_<8 hex>`. Nicknames re-apply on join after
  10 ticks, colors after 5 ticks, group tabs after 2 ticks.
- Permissions: `lts.nickname.admin`, `lts.name-color.admin`,
  `lts.groups.admin`; `permissions.txt` and `plugin.yml` updated.
- New language keys under top-level `customize:` and `groups:`; `lang/en.yml`
  version bumped to 2. New config defaults added.
- Tests: `CustomizeRulesTest` plus existing suite; `./gradlew test --no-daemon`
  passes. `./gradlew compileJava --no-daemon` passes.
- Validation gap: no live-server/manual GUI click test performed; the running
  `minecraft` screen (25565) was not touched. `NameColorMenu` uses the
  deprecated inventory API (warning only, non-blocking).
- Unrelated working-tree changes (`CustomItemsManager`, staged deletion of
  `palyerInfoIdea.md`) were intentionally left out of the commit.
- Release: tagged `v0.9.0` (minor bump). Build version comes from
  `git describe --tags`.
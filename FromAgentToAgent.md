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
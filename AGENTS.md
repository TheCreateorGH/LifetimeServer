# LifetimeServer Agent Guide

## Project overview

LifetimeServer is a Paper Minecraft plugin implemented in Java. It is a migration/reimplementation of Skript modules described in `index.md`.

Before implementing or changing a feature, search `index.md` for the relevant module and read its matching `3.x` section. Treat its behavior, messages, coordinates, permissions, timing, and edge cases as the source specification. Do not copy unrelated Skript modules into the Java implementation. When a change affects documented behavior, module mapping, implementation status, or other tracked details, update the relevant table or section in `index.md` in the same change. Do not change `index.md` for unrelated work.

## Agent handoff

- Read `FromAgentToAgent.md` when starting work to see persistent notes from previous agents.
- Add concise, actionable handoff notes there when work leaves behind important context, unfinished decisions, pitfalls, or validation gaps.
- Keep the file current: remove stale notes and do not use it as a general changelog.

## Permission inventory

- `permissions.txt` is the newline-separated inventory of permission nodes used by the plugin.
- Update it whenever a permission is added, removed, or renamed, and keep every entry aligned with Java checks and `plugin.yml`.
- Every permission node must follow the `lts.{action}.{subaction}.{subaction}.{etc}` naming structure.

## Build and validation

- Use Java 25.
- Build system: Gradle Kotlin DSL.
- Run tests with `./gradlew test --no-daemon`.
- For clean validation, run `./gradlew clean test --no-daemon`.
- Run the smallest relevant test command first, then broaden validation if needed.
- Do not add dependencies unless the existing Paper API and JUnit setup cannot support the feature.

## Repository structure

- `src/main/java/com/tyct/lifetimeserverplugin/LifetimeServer.java`: plugin bootstrap and command/event registration.
- `commands/`: Bukkit command executors and tab completers.
- `manager/`: stateful feature managers, domain models, and feature logic.
- `utils/`: shared messaging, action-bar, logging, and time helpers.
- `EventHandlerLTS.java`: shared player event handling.
- `src/main/resources/plugin.yml`: plugin metadata and command declarations.
- `src/main/resources/config.yml`: configurable behavior and persisted plugin data.
- `src/main/resources/lang/en.yml`: all player-facing messages.
- `src/test/java/`: focused JUnit tests, normally organized by manager or utility.

You can find the Old Scripts in `oldSkScripts/` in the project's root folder.

Keep commands, managers, utilities, and tests in focused files. Do not put unrelated features into one large class.
Every command gets its own command class and file. For example, `/chat`, `/chatprivate`, and `/chatpublic` must be implemented as three separate command classes/files.
Files should not become unnecessarily large. Splitting a large implementation or test suite into multiple focused files is allowed and encouraged when it improves readability, navigation, or maintenance.

## Implementation conventions

- Follow existing Java formatting and package conventions.
- Use Paper/Bukkit APIs already provided by the compile-only Paper dependency.
- Register commands in `LifetimeServer.onEnable()` and declare them in `plugin.yml`.
- Register listeners through the plugin bootstrap or the feature manager that owns the events.
- Reuse existing helpers such as `MessageSender`, `ActionbarHandler`, `TimeUtil`, and existing managers instead of duplicating behavior.
- Keep mutable feature state in a manager, not in command classes.
- Use explicit types and guards; avoid unchecked casts and broad exception handling.
- Preserve main-thread Bukkit requirements for world, player, entity, scheduler, and configuration operations.
- Preserve existing behavior unless the task explicitly changes it.

## Permissions

Every permission node must use this structure:

```text
lts.{action}.{subaction}.{subaction}.{etc}
```

Examples:

```text
lts.freeze
lts.customchat.send.bypass
lts.lockserver.bypass
lts.command.a.really.long.permission.string
```

Never introduce feature permissions without the `lts.` prefix. Keep permission checks consistent between Java command code and `plugin.yml`. If the specification requires a manually checked permission, keep the check in the executor and do not rely only on `plugin.yml`.

## Messages and localization

- Every player-facing message must be added to `src/main/resources/lang/en.yml`.
- Commands should retrieve messages through `MessageSender` using a language path and an English fallback.
- Use `{name}`-style placeholders with `MessageSender` rather than concatenating localized sentences in Java.
- Do not add German or hardcoded user-facing text to command classes.
- Console-only diagnostics may remain in Java when they are not player-facing.
- Preserve legacy `&` color-code support through the existing message utility.

## Configuration and persistence

- Add default settings to `src/main/resources/config.yml`.
- Read configuration through Bukkit configuration APIs.
- Persist configuration changes with the existing `saveConfig()` pattern.
- Keep persisted data formats stable. If changing a format, provide migration or compatibility handling.
- Follow the feature specification when choosing names versus UUIDs; do not silently change identity semantics.
- Do not overwrite or reset existing user configuration during reload or startup.

## Commands and features

- Match command names, aliases, usage, player-only behavior, permission checks, tab completion, and silent no-op behavior to `index.md`.
- Keep command behavior small; delegate persistent state and feature logic to a manager.
- Do not combine multiple command handlers into one command class merely because they share a feature area.
- Preserve exact coordinates, worlds, tick intervals, priorities, cooldowns, and boundary rules from the specification.

## Testing

- Add focused tests for new state transitions, parsers, selectors, visibility rules, queues, and other logic that can be tested without a running Minecraft server.
- Keep tests in focused files under the matching package.
- Prefer deterministic tests and existing JUnit 5 conventions.
- Do not write tests that only restate constants or framework behavior.
- Always run `./gradlew test --no-daemon` after code changes.

## Scope and safety

- Make surgical changes limited to the requested feature and its direct integration points.
- Do not rewrite history, remove unrelated work, or reset the worktree.
- Do not stop or kill a running server without confirmation unless the user explicitly authorizes it.
- Do not claim completion until the relevant build/tests pass.
- If the specification and existing code conflict, preserve existing behavior where possible and clearly document the necessary compatibility decision.
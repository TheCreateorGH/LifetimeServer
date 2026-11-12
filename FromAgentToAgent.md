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

- None recorded.

## Handoff checklist

Before handing work to another agent, update this file when applicable:

- Summarize unfinished work and remaining decisions.
- Record files changed and any behavior that needs special attention.
- Include commands run, their results, and any known validation gaps.
- Remove stale notes rather than allowing this file to become a changelog.
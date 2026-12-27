# LifetimeServer

LifetimeServer is a Paper Minecraft plugin (Java 25) that re-implements the
LifetimeServer Skript modules as a single, consolidated plugin.

## Features

- Global restriction modes (`/restrictions`)
- PvP opt-in (`/pvp`)
- Freeze, server lock, timed restarts, silent join
- Custom chat areas, DND (Do Not Disturb), saferoom
- Custom items, waystones, find-block, ore watch
- Nicknames, groups, and colored names (`/customize`, `/group`)
- Scale, yeet, audio system, composter, no-snow blocks, and more

See `index.md` for the full feature specification and module mapping.

## Building

Requires Java 25 and Gradle (wrapper included).

```sh
./gradlew build --no-daemon
```

The plugin jar is produced in `build/libs/`.

## Installation

1. Build the jar (or download a release).
2. Copy `LifetimeServer-<version>.jar` into the server's `plugins/` folder.
3. Restart the server. Default config and language files are created on first
   run (`config.yml`, `lang/en.yml`).

## Commands and permissions

Commands are declared in `plugin.yml`. Permissions follow the
`lts.{action}.{subaction}...` naming convention and are listed in
`permissions.txt`.

## Development

- Tests: `./gradlew test --no-daemon`
- Clean validation: `./gradlew clean test --no-daemon`
- Versioning is derived from git tags (`git describe --tags`); tag a commit
  to produce a release version.

## License

See repository for license details.

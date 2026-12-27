# Changelog

All notable changes to LifetimeServer are documented here. Versions follow
semantic versioning (MAJOR.MINOR.PATCH) and are tagged in git.

## [Unreleased]

## [0.9.1] - 2026-12-27
### Fixed
- Custom items harvest logic (seed consumption and replanting).

## [0.9.0] - 2026-12-27
### Added
- Nicknames (display names), groups, and colored names.
- `/customize nick|color`, `/setname`, `/namecolor`, `/group`,
  `/group-admin` (with `add` and `promote` extras).
- Persistence for nicknames, name colors, groups, and invites in
  `config.yml`.
- Permissions `lts.nickname.admin`, `lts.name-color.admin`,
  `lts.groups.admin`.

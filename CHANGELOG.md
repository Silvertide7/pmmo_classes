# Changelog

## 2.1.0 (1.21.1 NeoForge)

- New class gained, leveled and removed events (`ClassEvent`) so other mods can react to class changes or stop them.
- New startup config `defaultClassesInNewWorlds` to keep the default classes off in new worlds.

For pack makers:
- Remove a single default class with a file at its path that holds only
  `{ "neoforge:conditions": [ { "type": "neoforge:false" } ] }`.
- If two ascended classes share the same parents, the one with the last id now always wins, and the log says which.

For mod developers:
- Listen to `ClassEvent.Gained`, `ClassEvent.Leveled` and `ClassEvent.Removed` (`Pre` or `Post`) on `NeoForge.EVENT_BUS`.
  Cancelling a `Pre` stops the change.

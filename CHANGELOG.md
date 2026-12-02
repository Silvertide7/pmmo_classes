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

## 2.0.0 (1.21.1 NeoForge)

Requires PMMO Skill Books 3.0.0+.

- Classes, subclasses and ascended classes are now set up with datapacks.
- The original classes come as a built-in datapack that's on by default. Existing players keep their classes.
- Insignias are generated from the datapack, and each class now has its own colored insignias. The old
  warrior, priest, mage and expert insignias are still there.
- New loot function `pmmo_classes:set_insignia` for giving insignias through loot tables.
- Class rules now apply to every skill book, not just insignias. Refused books aren't used up.
- Ascended classes can't be granted by items anymore.
- Class names show in each player's language.
- Level requirement configs are no longer capped at 4.
- Bug fixes.

For pack makers:
- Class files go in `data/<namespace>/pmmo_classes/` under `group`, `class`, `subclass` and `ascended`. The file
  name is the PMMO skill name. Changes need a world restart.
- Turn off the original classes by disabling the "PMMO Classes: Default Classes" datapack.
- The class success messages and the `pmmo_skill_books.screen.grant_skill.choose_skill` override were removed
  from the lang file.

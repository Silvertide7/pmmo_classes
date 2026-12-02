# Changelog

## 2.0.0 (1.20.1 Forge)

Requires PMMO Skill Books 1.20.1-3.0.0+.

- Classes, subclasses and ascended classes are now set up with datapacks.
- The original classes come as a built-in datapack that's on by default. Existing players keep their classes.
- Insignias are generated from the datapack, and each class now has its own colored insignias. The old
  warrior, priest, mage and expert insignias are still there.
- New loot function `pmmo_classes:set_insignia` for giving insignias through loot tables.
- Class rules now apply to every skill book, not just insignias. Refused books aren't used up.
- Ascended classes can't be granted by items anymore.
- Class names show in each player's language.
- Level requirement configs are no longer capped at 4.
- New class gained, leveled and removed events (`ClassEvent`) so other mods can react to class changes or stop them.
- Bug fixes.

For pack makers:
- Class files go in `data/<namespace>/pmmo_classes/` under `group`, `class`, `subclass` and `ascended`. The file
  name is the PMMO skill name. Changes need a world restart.
- Turn off the original classes by disabling the "PMMO Classes: Default Classes" datapack.
- The class success messages and the `pmmo_skill_books.screen.grant_skill.choose_skill` override were removed
  from the lang file.

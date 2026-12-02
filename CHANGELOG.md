# Changelog

## 2.0.0 (1.21.1 NeoForge)

Classes are now defined by datapacks instead of being built into the mod. The original classes ship as a
built-in datapack, and their skill names are unchanged, so existing worlds keep their players' classes.

Requires PMMO Skill Books 3.0.0 or newer. Clients and servers must both update.

### Added
- **Datapack classes.** Groups, classes, subclasses and ascended classes are JSON files under
  `data/<namespace>/pmmo_classes/<group|class|subclass|ascended>/`. The file name is the PMMO skill name. Changes
  need a world restart, not `/reload`.
- **Default Classes datapack.** The original 13 classes, 39 subclasses and 78 ascended classes, enabled by default.
  Disable it in the data pack list (or with `/datapack disable "mod/pmmo_classes:packs/default_classes"`) to start
  from nothing.
- **Generated insignias.** A group defines a ladder of items and every class in it gets them automatically:
  - one insignia per class per ladder level, offering only that class;
  - one subclass insignia per class, offering only that class's subclasses;
  - optional combo insignias offering every class in the group.
- **Any color.** Classes and insignias take a PMMO Skill Books color name or a hex color like `"#c77dff"`.
- **Automatic item names.** Names are filled in with the class or group name and level, for example
  "Iron Wizard Insignia", and translate in each player's language.
- **Per-class insignias in the default pack.** Each class has its own color and its own iron, gold, emerald and
  diamond insignias for levels 1 to 4, plus a subclass insignia. The warrior, priest, mage and expert combo
  insignias are still there, with their old colors and names. That is 81 items in the creative tab.
- **Loot function `pmmo_classes:set_insignia`.** Gives any generated insignia from a loot table or loot modifier:
  `{"class": "pmmo_classes:wizard", "level": 2}`, `{"subclasses_of": "pmmo_classes:wizard"}` or
  `{"group": "pmmo_classes:mage", "level": 1}`.
- **Class icons from datapacks.** A class sets its icon texture, and can swap it at higher levels, on the manage
  classes screen.
- **Datapack warnings.** Mistakes such as an unknown parent class, a duplicate ascended pair, a duplicate skill name
  or an unknown color are logged when the world starts.
- Classes with no translation show a readable name ("storm_herald" shows as "Storm Herald").

### Changed
- **The class rules apply to every PMMO Skill Books item**, not just insignias. A refused item is kept, along with the
  player's experience levels, and the reason is shown above the hotbar.
- XP books never grant class skills. Level books are judged by the level the class would reach.
- Ascended classes can't be granted by an item; they are only granted automatically.
- A successful grant shows PMMO Skill Books' own message ("Set Wizard to level 2") instead of "You have gained the
  class…".
- The level requirement settings for a second class, subclasses and ascended classes are no longer capped at 4.
- The login cleanup only removes class skills at level 0 with no XP. It used to remove any PMMO skill in that state.
- The skill picker title is no longer changed to "Choose a Class", which also changed it on every other skill book.

### Fixed
- Class names in messages were in the server's language; they now show in each player's language.
- Cursebringer showed its raw translation key.
- A player whose two classes no longer earn an ascended class now loses the one they held.
- A screen that fails to draw now logs the error instead of closing silently.
- PMMO and PMMO Skill Books are declared as required dependencies, so a missing one gives a clear error at startup.

### For pack makers (breaking)
- Removed lang keys: the
  `primary_success`, `sub_success`, `ascended_success` and `only_one_ascended_class` messages, and the
  `pmmo_skill_books.screen.grant_skill.choose_skill` override. New insignia names use
  `pmmo_classes.insignia.<rank>`, `pmmo_classes.insignia.group.<rank>`, `pmmo_classes.insignia.level`,
  `pmmo_classes.insignia.subclass` and `pmmo_classes.group.<group>`. The old insignia name keys are kept so insignias
  from earlier versions keep their names.

# PMMO: Classes

NeoForge 1.21.1 mod (Java 21, ModDevGradle) that layers a D&D-style class system on top of
[Project MMO](https://www.curseforge.com/minecraft/mc-mods/project-mmo). Mod id `pmmo_classes`,
package `net.silvertide.pmmo_classes`.

## Core idea

**A class is just a PMMO skill.** There is no player storage of our own: no capabilities,
attachments, or saved data. A player "is a level 3 wizard" when their PMMO xp map has the skill
`wizard` at level 3.

**Classes are defined by datapacks**, in four synced datapack registries. The skill name is the
*path* of the file's id, so `data/<any namespace>/pmmo_classes/class/wizard.json` is the skill
`wizard`. Renaming a file renames the skill and orphans existing player data.

This mod only adds two things on top of those skills:

1. **Items** that grant class skills (insignias), gated by class rules.
2. **Restrictions** that keep a player's set of class skills valid, plus a screen to drop a class.

What a class actually *does* (perks, requirements, bonuses, the skill's colour and max level) is
left to PMMO's own datapack config keyed on the skill name. Nothing in this repo defines that.

## Hard dependencies

- `harmonised.pmmo` (Project MMO): `Core.get(side).getData()` for the xp map, `APIUtils.setLevel`,
  and PMMO's own `CP_SyncData_ClearXp` packet to tell the client a skill is gone.
- `net.silvertide.pmmo_skill_books` (PMMO Skill Books): `ClassGrantItem` extends its
  `SkillGrantItem`; item data components (`DataComponentUtil.addSkillGrantData`), the model predicate
  (`ItemPropertyRegistry`), the item textures, the skill choice screen, and `SkillGrantEvent.Post`
  all come from there.

Both are pulled from cursemaven by file id in `gradle.properties` (`project_mmo_version`,
`pmmo_skill_books_version`). Their sources are not in this repo. Skill Books is the same author's
mod and is checked out at `../pmmo_skill_books` (1.21.1 is the `main` branch).

## Datapack format

Registry keys and registration are in `registry/ClassRegistries`; lookups by skill name are in
`utils/ClassUtil`. Files live at `data/<namespace>/pmmo_classes/<registry>/<name>.json`. References
between files are plain ids, resolved at use, so a pack can extend another pack's classes.
Datapack registries load once per world: changes need a world restart, not `/reload`.

`group/<name>.json` — a set of primary classes that share insignias:

```json
{
  "insignias": [
    { "name": "pmmo_classes.insignia.iron.warrior", "level": 1, "color": "red", "rank": "iron", "experience_cost": 20 }
  ]
}
```

`class/<name>.json` — a primary class:

```json
{
  "group": "pmmo_classes:warrior",
  "icon": "pmmo_classes:textures/classes/fighter.png",
  "level_icons": { "2": "pmmo_classes:textures/classes/fighter_2.png" },
  "subclass_insignia": { "name": "pmmo_classes.insignia.plain.fighter", "color": "red", "experience_cost": 30 }
}
```

`subclass/<name>.json` — `{ "parent": "pmmo_classes:fighter" }`

`ascended/<name>.json` — `{ "parents": ["pmmo_classes:fighter", "pmmo_classes:wizard"] }`

Notes:

- An **insignia** (`data/Insignia`) is one generated grant item. `name` is a translation key or
  plain text. `color`, `rank` (default `plain`) and `texture_type` (default `insignia`) are Skill
  Books enum names and only pick the item texture, so several levels can share a texture and differ
  by name. `level` defaults to 1, `experience_cost` to 0.
- `icon` and `level_icons` are full texture paths from any resource pack or mod. The manage screen
  draws the highest `level_icons` entry at or below the class level, else `icon`, else nothing. Any
  size works; it is scaled into a 21x21 slot.
- Only `group` is required on a class. Ascended classes are optional; a pair with no file simply
  earns nothing.
- Textures and names (`pmmo.<skill>` lang keys) come from resource packs, not datapacks. A class
  with no lang entry shows a prettified skill name.
- Skill Books only ships ranked insignia models for teal, white, red and purple, and ranked books
  for green, blue, black and purple. Other colour/rank mixes fall through to a neighbouring model
  in `models/item/class_grant.json`.

The original 13 classes, 39 subclasses and 78 ascended classes ship as a built-in datapack at
`src/main/resources/packs/default_classes/`, added in `PMMOClasses.addDefaultClassesPack`. It is enabled by
default and can be disabled like any datapack.

`ModEvents.onServerAboutToStart` logs a warning per problem found by
`ClassDatapackValidator.findProblems`:
unknown group, unknown parent, bad or duplicate ascended pair, duplicate skill name, and insignia
colour/rank/texture values Skill Books does not know or has no texture for.

## Class model (`data/`)

| Type | Record | Registry | Notes |
|---|---|---|---|
| Group | `ClassGroup` | `group` | List of insignias. |
| Primary | `PrimaryClassSkill` | `class` | Levels 1..`maxLevelAllowed`. |
| Sub | `SubClassSkill` | `subclass` | Has a parent primary. Only ever level 1. |
| Ascended | `AscendedClassSkill` | `ascended` | Two parents. Only ever level 1. Granted automatically, never by item. |

The three class records pair the registry `id` with a nested `Definition` (what the JSON decodes
to) and implement `IClassSkill` (`getSkillName()`, `getDisplayName()`). Compare them with `equals`,
and compare relationships by id (`subClass.parent().equals(primary.id())`).

`PlayerClassProfile` is the centre of the mod. It is a snapshot built from the PMMO xp map and the
player's registry access (works on both sides) and holds every rule:

- `canAddClassSkill(skill, level)` → `AddClassSkillResult(success, message)`. Validation before a
  grant. `level` is the level the skill would end up at.
- `removeExcessPrimaryClasses`, `removeInvalidSubClasses`, `updateAscendedClass`. Repair after the
  fact. These change PMMO data and re-read the snapshot themselves.
- `getClassesLostWith(primarySkill)`. What giving up a primary class takes with it.

Class names shown to players are `Component`s (`IClassSkill.getDisplayName`,
`ClassUtil.skillDisplayName`) passed as translation arguments, so they resolve in the client's
language. Do not call `getString()` on them on the server.

### Rules

Primary (`canAddPrimaryClass`):
- Level must not exceed `maxLevelAllowed`.
- Existing class: must end up at exactly current level + 1 (no skipping, no repeats).
- New class: must be level 1, must be under `numClassesAllowed`, and if it is the second class the
  first must be at least `secondClassLevelReq`.

Sub (`canAddSubClass`):
- Level 1 only, not already owned, parent primary owned, parent at least `subClassLevelReq`.
- Taking a second subclass for the same parent is allowed and *replaces* the old one (handled after
  the grant in `removeInvalidSubClasses`).

Ascended (`updateAscendedClass`):
- If exactly two primaries are at or above `ascendedClassLevelReq` and an ascended class is defined
  for that pair, it is set to level 1. Any other ascended class the player holds is removed, and
  all of them are if `ascendedClassesActive` is false.

## Flows

**Using an insignia** (server): `ClassGrantItem.applyEffects` works out the level the class would
end up at (`set` uses the value, `level` adds to the current level, `xp` is always refused), runs
`canAddClassSkill`, and only calls `super.applyEffects` (Skill Books does the actual level change
and item/xp consumption) on success. The result message goes to the action bar either way. An
insignia that lists several skills opens Skill Books' choice screen and `applyEffects` receives the
pick.

**After a grant**: `ModEvents.onSkillGrantEvent` (`SkillGrantEvent.Post`) grants/removes the
ascended class and resolves subclass conflicts. Class skills changed any other way (commands, PMMO
xp) are not checked until the next login.

**On login**: `ModEvents.onPlayerJoin` purges zero-level/zero-xp skills from the player's xp map
(all skills, not just classes), then trims excess primaries (lowest level first), orphaned or
duplicate subclasses, and re-evaluates the ascended class. This is what enforces config and
datapack changes on existing players.

**Removing a class**: key `O` opens `ManageClassesScreen` → delete button →
`DeleteConfirmationScreen` → `SB_RemoveClassSkill(skill)` to the server. The server asks its own
profile what is lost (`getClassesLostWith`), calls `PMMOUtil.deleteSkills`, and replies with
`CB_ClassRemoved` so the open screen rebuilds its cards.

`PMMOUtil.deleteSkills` is the only way skills are removed: set xp to 0, remove the map entry, send
PMMO's clear-xp packet.

## Layout

- `PMMOClasses` — mod entry; registers items, creative tab, class registries, the built-in pack,
  server config, client setup (item property + keybind).
- `config/ServerConfig` — `pmmo_classes-server.toml`; all values are `worldRestart`.
- `data/` — the class records, `PlayerClassProfile` (rules), `ClassDatapackValidator`.
- `items/ClassGrantItem` — the single registered item, `pmmo_classes:class_grant`. Every insignia
  is this item with different data components, so loot tables, recipes and `/give` can make them
  too.
- `registry/` — `ItemRegistry`, `ClassRegistries` (datapack registry keys), and `TabRegistry`,
  which generates the creative tab from the class registries.
- `events/ModEvents` — the server-side handlers above.
- `network/` — `SB_` = serverbound, `CB_` = clientbound. Clientbound handlers delegate to
  `client/network/ClientPayloadHandler` so the packet records never reference client classes.
- `client/` — keybinding, client tick handler, client packet handling.
- `gui/` — hand-drawn screens (blits from `textures/gui/*.png`, manual hover/click handling) and
  their helper `GUIUtil`. Client only.
- `utils/` — `ClassUtil` (skill ↔ class lookups, display names), `PMMOUtil`.
- `gametest/ClassRulesGameTest` — the rule tests.

Server-side code must not reference `gui/` or `net.minecraft.client`; the mod runs on dedicated
servers.

## Build, run, test

```bash
./gradlew build
```

```bash
./gradlew runClient
```

```bash
./gradlew runGameTestServer
```

`runGameTestServer` starts a headless server, loads every datapack, and runs
`ClassRulesGameTest` against the default classes and default config using fake players. It fails
the build if a test fails, and a "Registry loading errors" block in its output means a class file
is invalid. It leaves `run/world` and `run/server.properties` behind; delete them afterwards. The
screens and the creative tab have no tests and are checked in game.

Version lives in `gradle.properties` as `mod_version` (`<mc>-<mod>`, e.g. `1.21.1-1.0.2`). `run/`
is the dev game directory and is gitignored.

## Known quirks

- A class removed from a datapack leaves its PMMO skill on players. The mod no longer sees it as a
  class, so it stops counting toward their slots; nothing cleans it up.
- The ascended rule requires *exactly* two qualifying primaries and the manage screen is laid out
  for two cards. Both rely on `numClassesAllowed` being capped at 2.
- The game test class and its `structure/empty.nbt` ship in the mod jar. They only register when
  game tests are enabled for the `pmmo_classes` namespace, as the dev run configs do.

# PMMO: Classes

Forge 1.20.1 mod (Java 17, ForgeGradle) that layers a D&D-style class system on top of
[Project MMO](https://www.curseforge.com/minecraft/mc-mods/project-mmo). Mod id `pmmo_classes`,
package `net.silvertide.pmmo_classes`.

This is the `1.20.1-Forge` branch. The `main` branch is the NeoForge 1.21.1 version; both carry the
same features and should be kept in step. Most 1.20.1 differences are API names (`RegistryObject`,
`new ResourceLocation`, `player.level().registryAccess()`, `SimpleChannel` packets, Gson loot
serializers); the ones that change behaviour are noted below. When porting a change between
branches, `claude_reference/forge_1201_port.md` (gitignored, local only) has the full table of API
differences.

## Core idea

**A class is just a PMMO skill.** There is no player storage of our own: no capabilities,
attachments, or saved data. A player "is a level 3 wizard" when their PMMO xp map has the skill
`wizard` at level 3.

**Classes are defined by datapacks**, in four synced datapack registries. The skill name is the
*path* of the file's id, so `data/<any namespace>/pmmo_classes/class/wizard.json` is the skill
`wizard`. Renaming a file renames the skill and orphans existing player data.

This mod only adds two things on top of those skills:

1. **Items** that grant class skills (insignias), generated from the datapacks and gated by class rules.
2. **Restrictions** that keep a player's set of class skills valid, plus a screen to drop a class.

What a class actually *does* (perks, requirements, bonuses, the skill's color and max level) is
left to PMMO's own datapack config keyed on the skill name. Nothing in this repo defines that.

## Hard dependencies

- `harmonised.pmmo` (Project MMO): `Core.get(side).getData()` for the xp map (raw XP per skill on
  1.20.1), `APIUtils.getLevel`/`setLevel` for levels, and PMMO's own `CP_SyncData_ClearXp` packet to
  tell the client a skill is gone.
- `net.silvertide.pmmo_skill_books` (PMMO Skill Books, 1.20.1-3.0.0+): `ClassGrantItem` extends its
  `SkillGrantItem`. The item data (`data.SkillGrantData`, stored in the stack's NBT, read with
  `SkillGrantData.read`), the model property
  (`client.SkillGrantModelProperty`), the tinted item textures, the scrolling skill choice screen,
  the grant itself, and `events.custom.SkillGrantEvent.Pre`/`Post` all come from there. Skill Books
  1.20.1 keeps its enum and color parsing private, so `utils/SkillBooksUtil` does the same parsing. Skill Books only registers
  the model property and tint for its own item, so `client/events/ClientModEvents` registers both for
  `class_grant`, and `models/item/class_grant.json` is a copy of its `skill_grant.json` (model
  overrides are not inherited from a parent model).

Both are pulled from cursemaven by file id in `gradle.properties` (`project_mmo_version`,
`pmmo_skill_books_version`). Their sources are not in this repo. Skill Books is the same author's
mod and is checked out at `../pmmo_skill_books` (this version is its `1.20.1-Forge` branch).

## Datapack format

Registry keys and registration are in `registry/ClassRegistries`; lookups by skill name are in
`utils/ClassUtil`. Files live at `data/<namespace>/pmmo_classes/<registry>/<name>.json`. References
between files are plain ids, resolved at use, so a pack can extend another pack's classes.
Datapack registries load once per world: changes need a world restart, not `/reload`.

`group/<name>.json` — a set of primary classes that share how their items are generated. Every
key is optional:

```json
{
  "class_insignias": [
    { "name": "pmmo_classes.insignia.iron", "level": 1, "rank": "iron", "experience_cost": 20 },
    { "name": "pmmo_classes.insignia.gold", "level": 2, "rank": "gold", "experience_cost": 25 }
  ],
  "subclass_insignia": { "experience_cost": 30 },
  "group_insignias": [ { "level": 1, "rank": "iron", "color": "#a52633" } ]
}
```

- `class_insignias`: a ladder. Every class in the group gets one item per entry, offering only that
  class.
- `subclass_insignia`: every class in the group that has subclasses gets one item offering exactly
  its subclasses.
- `group_insignias`: one item per entry offering every class in the group (the player picks).

`class/<name>.json` — a primary class:

```json
{
  "group": "pmmo_classes:warrior",
  "color": "red",
  "icon": "pmmo_classes:textures/classes/fighter.png",
  "level_icons": { "2": "pmmo_classes:textures/classes/fighter_2.png" }
}
```

`subclass/<name>.json` — `{ "parent": "pmmo_classes:fighter" }`

`ascended/<name>.json` — `{ "parents": ["pmmo_classes:fighter", "pmmo_classes:wizard"] }`

Notes:

- An **insignia** (`data/Insignia`) is how one generated item looks and what it costs; which classes
  it offers comes from the list it is in. Every generated item *sets* the chosen class to `level`
  (default 1). `rank` (default `plain`) and `texture_type` (default `insignia`, or `skillbook`) are
  Skill Books enum names. `color` is a Skill Books color name or a hex like `"#c77dff"`; it falls
  back to the class's `color`, then blue. `experience_cost` defaults to 0.
- `name` is a translation key or plain text with `%1$s` = the class (or group) name and `%2$s` = the
  level. It is stored as a text component in the stack's `pmmo_classes` NBT tag and read back by
  `ClassGrantItem.getName`, so it translates on each client. Items without it (such as insignias
  from 1.0.1) use Skill Books' own name key. Defaults: `pmmo_classes.insignia.level` ("Level %2$s %1$s Insignia") for ladders,
  `pmmo_classes.insignia.subclass` for subclass insignias. Group names come from
  `pmmo_classes.group.<name>`, falling back to the name in title case.
- `icon` and `level_icons` are full texture paths from any resource pack or mod. The manage screen
  draws the highest `level_icons` entry at or below the class level, else `icon`, else nothing. Any
  size works; it is scaled into a 21x21 slot.
- A file at the same path in a higher-priority pack replaces the entry. A file holding only
  `{ "forge:conditions": [ { "type": "forge:false" } ] }` removes it (Forge checks conditions on
  datapack registry entries). Removing a primary class leaves its subclasses and ascended classes
  without a parent; the validator warns and they can never be granted.
- Two ascended classes with the same parents: the one with the last id wins
  (`ClassUtil.getAscendedClass`), and the validator warns.
- Only `group` is required on a class. Ascended classes are optional; a pair with no file simply
  earns nothing.
- Textures and names (`pmmo.<skill>` lang keys) come from resource packs, not datapacks. A class
  with no lang entry shows a prettified skill name.

Generated items are built by `items/InsigniaFactory`, which the creative tab (`TabRegistry`) and the
loot function use. To give them in survival, use the loot function `pmmo_classes:set_insignia` on a
`pmmo_classes:class_grant` entry, in any loot table or Forge loot modifier:

```json
{ "function": "pmmo_classes:set_insignia", "class": "pmmo_classes:wizard", "level": 2 }
{ "function": "pmmo_classes:set_insignia", "subclasses_of": "pmmo_classes:wizard" }
{ "function": "pmmo_classes:set_insignia", "group": "pmmo_classes:mage", "level": 1 }
```

Exactly one of `class`, `subclasses_of` or `group` is allowed. If the datapacks define no such item,
nothing drops and a warning is logged. Recipes cannot run loot functions, so a recipe result still
has to spell out the Skill Books `pmmo_skill_books` NBT tag by hand.

The original 13 classes, 39 subclasses and 78 ascended classes ship as a built-in datapack at
`src/main/resources/packs/default_classes/`, added in `PMMOClasses.addDefaultClassesPack` (Forge 1.20.1
has no helper for this, so it builds the `Pack` itself with `PathPackResources`; `pack_format` 15). It is enabled by
default in new and existing worlds and can be disabled like any datapack (pack id
`mod/pmmo_classes:packs/default_classes`); once disabled it stays off for that world. With
`defaultClassesInNewWorlds = false` (`config/CommonConfig`) the pack's source is not added
automatically, so new worlds start without it. Unlike NeoForge, Forge 1.20.1 puts a newly found pack on
top of the others, so in a new world the default classes outrank datapacks that came with it; to
change or remove default classes there, move the pack down (or disable it, or turn the config off). Its four groups (warrior, priest, mage, expert) share
one iron/gold/emerald/diamond ladder for levels 1-4. Each class has its own color and gets 4
insignias plus a subclass insignia; each group also gets 4 combo insignias in its own color that
offer every class in the group, as the mod had before datapacks. That is 81 items in all.

`ModEvents.onServerAboutToStart` logs a warning per problem found by
`ClassDatapackValidator.findProblems`:
unknown group, unknown parent, bad or duplicate ascended pair, duplicate skill name, a level listed
twice in one ladder, and colors, ranks or texture types Skill Books does not know.

## Class model (`data/`)

| Type     | Record               | Registry   | Notes                                                                    |
|----------|----------------------|------------|--------------------------------------------------------------------------|
| Group    | `ClassGroup`         | `group`    | Insignia ladders for its classes, their subclasses and the whole group.  |
| Primary  | `PrimaryClassSkill`  | `class`    | Levels 1..`maxLevelAllowed`.                                             |
| Sub      | `SubClassSkill`      | `subclass` | Has a parent primary. Only ever level 1.                                 |
| Ascended | `AscendedClassSkill` | `ascended` | Two parents. Only ever level 1. Granted automatically, never by item.    |

The three class records pair the registry `id` with a nested `Definition` (what the JSON decodes
to) and implement `IClassSkill` (`getSkillName()`, `getDisplayName()`). Compare them with `equals`,
and compare relationships by id (`subClass.parent().equals(primary.id())`).

`PlayerClassProfile` is the center of the mod. It is a snapshot built from the PMMO xp map and the
player's registry access (works on both sides) and holds every rule:

- `canAddClassSkill(skill, level)` → `AddClassSkillResult` (`allowed()` or `refused(key, args)`
  with the message for the player). `level` is the level the skill would end up at. Ascended classes
  are always refused here; only `updateAscendedClass` grants them.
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

## Class events (public API)

`api/ClassEvent` is the one supported way for other mods to follow or stop class changes. It fires on
`MinecraftForge.EVENT_BUS`, server side only, in three kinds, each with a cancellable `Pre` (before
the change; cancelling stops it) and a `Post` (after it happened):

- `ClassEvent.Gained` — a class the player did not hold, with its level. Fired for item grants
  (`ModEvents.onSkillGrantPre`/`Post`) and for automatic ascended grants (`updateAscendedClass`).
- `ClassEvent.Leveled` — a held primary class going from `oldLevel` to `newLevel` through an item.
- `ClassEvent.Removed` — a class lost, with its level and a `Reason`: `PLAYER_REMOVED` (manage
  screen), `REPLACED` (new subclass or ascended class), `RULES` (no longer allowed; cancelling leaves
  the player outside the rules until the next login check).

Every removal goes through `PlayerClassProfile.removeClasses`, which is all or nothing: classes that
go together (a primary and its subclass) are kept together if any `Removed.Pre` is cancelled. The
grant check in `onSkillGrantPre` runs at `EventPriority.LOWEST` so the class `Pre` events only fire for
grants no other listener has already stopped. `onSkillGrantPost` reports the old level as new level
minus one, which the rules guarantee. Level-0 class skills purged at login fire no events, since they
were never really held. Any new code that changes class skills should go through these paths so the
events stay complete.

## Flows

**Using any grant item** (server): Skill Books runs the grant and fires the cancellable
`SkillGrantEvent.Pre` first. `ModEvents.onSkillGrantPre` checks every grant of a class skill, from
any Skill Books item: it works out the level the class would end up at (`set` uses the value, `level`
adds to the current level, `xp` is always refused), runs `canAddClassSkill`, and on refusal cancels
the event (Skill Books keeps the item and the player's experience levels) and shows the reason above
the hotbar. On success Skill Books shows its own effect message. A multi-skill item opens Skill
Books' scrolling choice screen first, and the check runs on the pick.

**After a grant**: `ModEvents.onSkillGrantPost` (`SkillGrantEvent.Post`) grants/removes the
ascended class and resolves subclass conflicts. Class skills changed any other way (commands, PMMO
xp) are not checked until the next login.

**On login**: `ModEvents.onPlayerJoin` purges class skills at level 0 with no xp, then trims excess
primaries (lowest level first), orphaned or duplicate subclasses, and re-evaluates the ascended class. This is what enforces config and
datapack changes on existing players.

**Removing a class**: key `O` opens `ManageClassesScreen` → delete button →
`DeleteConfirmationScreen` → `SB_RemoveClassSkill(skill)` to the server. The server calls
`PlayerClassProfile.giveUpPrimaryClass`, which removes what `getClassesLostWith` lists (firing
`ClassEvent.Removed`), and replies with `CB_ClassRemoved` so the open screen rebuilds its cards.

`PMMOUtil.deleteSkills` is the only way skills are removed: set xp to 0, remove the map entry, send
PMMO's clear-xp packet. Outside the login purge, only `PlayerClassProfile.removeClasses` calls it.

## Layout

- `PMMOClasses` — mod entry; registers items, creative tab, class registries, loot function, the
  built-in pack and the server config.
- `config/ServerConfig` — `pmmo_classes-server.toml`; all values are `worldRestart`.
- `config/CommonConfig` — `pmmo_classes-common.toml`, loaded at game start before any world:
  `defaultClassesInNewWorlds`. Forge 1.20.1 has no startup config type, so it is a common config.
- `data/` — the class records, `PlayerClassProfile` (rules), `ClassDatapackValidator`.
- `items/ClassGrantItem` — the single registered item, `pmmo_classes:class_grant`, a plain Skill
  Books grant item. Every insignia is this item with different NBT.
- `items/InsigniaFactory` — builds insignias from the class registries.
- `loot/SetInsigniaFunction` — the `pmmo_classes:set_insignia` loot function (Gson `Serializer`).
- `registry/` — `ItemRegistry`, `ClassRegistries` (datapack registry keys), `LootFunctionRegistry`,
  and `TabRegistry` (the creative tab, filled by `InsigniaFactory`).
- `events/ModEvents` — the server-side handlers above.
- `network/` — `PacketHandler` (the `SimpleChannel`, registered in common setup; client and server
  must have the same protocol version, so bump `PROTOCOL_VERSION` when a packet changes). `SB_` =
  serverbound, `CB_` = clientbound. Clientbound handlers delegate to
  `client/network/ClientPayloadHandler` so the packet records never reference client classes.
- `client/` — keybinding, `ClientModEvents` (item model property, item tint, keybinding
  registration), `ClientGameEvents` (opens the manage screen on key press), client packet handling.
- `gui/` — hand-drawn screens (blits from `textures/gui/*.png`, manual hover/click handling) and
  their helper `GUIUtil`. Client only.
- `utils/` — `ClassUtil` (skill ↔ class lookups, display names), `PMMOUtil`, `SkillBooksUtil`.
- `api/ClassEvent` — the class events other mods listen to.
- `gametest/ClassRulesGameTest` — tests for the rules, the grant check, generated insignias, the
  loot function and the class events.

Server-side code must not reference `gui/` or `net.minecraft.client`; the mod runs on dedicated
servers.

## Build, run, test

Gradle 8.8 runs on Java 21 and compiles with a Java 17 toolchain (found or downloaded by the
foojay resolver in `settings.gradle`), like the other mods' 1.20.1 branches.

Dev runs use a copy of PMMO with its `CampfireMixin` removed (`pmmoDevJar` in `build.gradle`),
because that mixin crashes ForgeGradle's recompiled Minecraft. The release jar is unaffected; in dev,
campfire cooking gives no PMMO XP.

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
`ClassRulesGameTest` against the default classes and default config using fake players. The
expected "found no item" warning in its log comes from the missing-level loot test. It fails
the build if a test fails, and a "Registry loading errors" block in its output means a class file
is invalid. It leaves `run/world` and `run/server.properties` behind; delete them afterward. A
plain `runServer` stops at the EULA check before Minecraft finishes booting, so it can't stand in for
the game tests. The
screens and the creative tab have no tests and are checked in game.

Version lives in `gradle.properties` as `mod_version` (just the mod version, e.g. `2.1.0`). `run/`
is the dev game directory and is gitignored.

## Releasing

Publishing is done by GitHub releases, not by pushing. `.github/workflows/build.yml` only builds on
every push and pull request. Publishing a release on GitHub runs `.github/workflows/publish.yml`,
which calls `./gradlew publishMods` (modmuss50's mod-publish-plugin, configured in the `publishMods`
block of `build.gradle`): it uploads the jar to CurseForge project `1201414` (`project-mmo-classes`)
with Project MMO and PMMO Skill Books as required dependencies, and posts to Discord. The upload
tasks depend on `reobfJar`, since ForgeGradle reobfuscates the jar in place after building it.

1. Bump `mod_version` in `gradle.properties` and replace `CHANGELOG.md` with the new version's notes;
   the whole file is the release notes on CurseForge and Discord, so it only ever holds the latest version.
2. Commit and push.
3. On GitHub, draft a release on a new tag (e.g. `1.20.1-2.1.0`) targeting the `1.20.1-Forge` branch and
   publish it. The release runs the workflow files from that tag's commit.

`Actions → Publish → Run workflow` on the `1.20.1-Forge` branch with `dry_run` checked builds and validates
without uploading, and posts to the test Discord webhook if one is set. Unchecked, it publishes for real,
which is also the fallback if GitHub drops the release event. The repo needs the secrets `CF_TOKEN` and
`DISCORD_WEBHOOK_URL` (`DISCORD_WEBHOOK_TEST_URL` optional). Locally,
`PUBLISH_DRY_RUN=true DISCORD_WEBHOOK_URL=https://example.invalid ./gradlew publishCurseforge` shows
what would be uploaded without sending anything.

`publishMods` prefixes `minecraft_version` for the CurseForge version and display name, like the
other mods: `1.20.1-2.1.0` and `pmmo_classes-1.20.1-2.1.0`.

`CHANGELOG.md` entries are short and plain: one line per player-facing change, a closing "Bug fixes."
line instead of listing small fixes, and a brief "For pack makers" list for datapack or lang changes.
Internal refactors are left out.

## Known quirks

- A class removed from a datapack leaves its PMMO skill on players. The mod no longer sees it as a
  class, so it stops counting toward their slots; nothing cleans it up.
- The ascended rule requires *exactly* two qualifying primaries and the manage screen is laid out
  for two cards. Both rely on `numClassesAllowed` being capped at 2.
- The game test class and its `structures/empty.nbt` ship in the mod jar. They only register when
  game tests are enabled for the `pmmo_classes` namespace, as the dev run configs do.
- `PMMOUtil.deleteSkills` uses PMMO's internal `CP_SyncData_ClearXp` packet because PMMO has no
  public way to delete a skill. A PMMO update could break it; check it when bumping
  `project_mmo_version`.
- Insignias given out by 1.0.1 and earlier carry the name keys `pmmo_classes.insignia.<rank>.<group>`
  and `pmmo_classes.insignia.plain.<class>`. Nothing generates these any more, but the lang file keeps
  them so those items still show their names.
- Skill Books 1.20.1 ignores item data that offers no skills (the item then shows as a plain, untinted book), so
  the creative tab icon names a placeholder skill, `pmmo_classes_tab_icon`, that no class uses.
- `ClassGrantItem.getName` falls back to Skill Books' name if the stored name tag is not valid JSON,
  since a hand-edited tag would otherwise throw every frame the item is drawn.

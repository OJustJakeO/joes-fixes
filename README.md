# Joe's Fix's

Standalone custom gameplay plugin for **Paper 26.4.1**, built with **Java 25** and integrated with **GriefPrevention**. It is a separate project with its own source, configuration and JAR.

## Build

```sh
mvn clean package
```

Requires JDK 25 and Maven. The JAR is generated in `target/`. GitHub Actions compiles the plugin and uploads a build artifact.

## Install / update safely

1. Stop the server cleanly.
2. Back up your world folders and `plugins/JoesFixes/`.
3. Replace the old JAR in `plugins/` with the new build.
4. Start the server and inspect the console for errors.
5. Test the custom mechanics in a copy of your world before using them on the live world.

Do not replace the JAR while the server is running.

## Audit update

This review fixed or tightened several high-risk areas:

- 54-slot barrels now use one shared inventory per barrel, stage saves atomically, store all 54-slot contents in atomic plugin data files rather than chunk NBT, autosave every 5 seconds, save on plugin shutdown, refuse to open unreadable data, block breaking while viewers are using them, and preserve stored contents against explosions and fire. Inventory click/drag changes are saved immediately, with a 5-second backup autosave. Hopper transfers are stopped while the custom inventory is open.
- Personal loot inventories use separate atomic files in the plugin data folder (migrating legacy chest PDC data), autosave, save on plugin shutdown, refuse to overwrite unreadable data, block chest breaking while a personal loot view is open, and protect saved personal-loot chests from explosions. Hoppers cannot access single personal-loot chests.
- New double chests are left to vanilla handling by the per-player loot feature. If an older development build already saved personal-loot data on a double chest, Joe's Fix's blocks opening, breaking, fire and explosions for that chest rather than silently losing the legacy data; an administrator should recover it with the previous build.
- Named public containers/villagers use GriefPrevention's permission-check event instead of clearing a cancelled interaction; other plugin cancellations are preserved.
- Custom player-driven block changes check GriefPrevention build permission. Custom dispenser edits are skipped when the target is claimed because a dispenser event has no dependable acting-player identity.
- Copper oxidation consumes one copper block and one water level per operation, not an entire stack.
- Custom recipes are reload-safe and removed on plugin disable. Vines now explicitly drop with Silk Touch.
- Beacon evaluation is debounced; the 1×1 villager check no longer schedules scans for every physics event.
- Special block breaking uses the player block-breaking API to preserve other protection plugins.
- Pet unclaim is restricted to wolves, cats, parrots and horses; structure respawn checks are throttled.
- Configuration toggles for dragon drops/monthly egg, glow berries, furnace filtering, public containers, claim integration and loot refill are honored.

## Important test notes

This build targets Paper 26.4.1 and must pass the GitHub Actions compile/package workflow before testing. Paper 26.4.1 is currently documented as an alpha API build; treat this as a compatibility test, not a stable production release. That is **not** the same as a live integration test. The plugin has not been exercised against your actual server world, installed plugin versions, or all feature combinations.

Before production use, test at least:
- opening, simultaneous use, closing, restarting and breaking a 54-slot barrel;
- personal loot chest save/reopen for two different players;
- claim owner/trusted/untrusted interactions and public named containers;
- portal creation, copper oxidation, bonemeal and dispenser behavior in claimed and unclaimed areas;
- mob/structure respawns and AFK processing rules.

If any saved custom inventory cannot be decoded, Joe's Fix's blocks access or breaking that container rather than intentionally overwriting the data. Keep regular backups regardless.

## Commands

- `/joesfixes reload` — reload config (`joesfixes.admin`)
- `/sneakclickmending` — toggle sneak-right-click repair using XP (`joesfixes.mending`)
- `/iwanttobreakthisblock` — break a configured special block while inside your own claim (`joesfixes.specialbreak`)

The special-break block list is configurable under `special-break.blocks`.

## Persistent data locations

- `plugins/JoesFixes/large-barrels/` — all 54-slot barrel inventory files.
- `plugins/JoesFixes/personal-loot/` — per-player natural chest inventories.

Back up the entire `plugins/JoesFixes/` folder together with your world folders.

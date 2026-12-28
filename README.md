# Joe's Fix's

Standalone custom gameplay plugin for **Paper 26.4.1**, built with **Java 25** and integrated with **GriefPrevention**. It is a separate project with its own source, configuration and JAR.

## Build

```sh
mvn clean package
```

Requires JDK 25 and Maven. The JAR is generated in `target/`. GitHub Actions compiles the plugin and uploads a build artifact.

## Install / update safely

1. For the first installation, stop the server, back up your world folders and `plugins/JoesFixes/`, then place the JAR in `plugins/`.
2. The updater checks the latest eligible GitHub release every 6 hours by default. It ignores drafts and includes pre-releases by default (`updater.include-prereleases: true`) so beta builds can update. Set that option to `false` to follow full releases only.
3. Downloads are limited to 64 MiB and must match GitHub's published SHA-256 asset digest. The JAR's embedded plugin version is checked before staging.
4. A verified newer JAR is staged in Paper's configured plugin update folder for the next normal restart. The running JAR is never replaced live.
5. One rolling backup of the previous JAR is kept at `plugins/JoesFixes/backup/previous.jar`.
6. The first OP (or `joesfixes.admin`) to join after a download receives a one-time chat notice that the update is ready and a restart is needed.

The updater is enabled by default. Set `updater.enabled: false` in `plugins/JoesFixes/config.yml` to disable it, or change `updater.check-interval-hours` (minimum 1). The first updater-capable version must be installed manually because older versions cannot update themselves.

## Automatic updater

- Polls GitHub's newest non-draft eligible release; pre-releases are included by default for the beta channel and can be disabled in config.
- Requires the release JAR to have a valid GitHub SHA-256 digest and verifies the downloaded bytes before staging.
- Inspects the downloaded `plugin.yml` and stages only a strictly newer semantic version.
- Uses Paper's configured update folder, preserving the current JAR until restart; keeps one rolling backup.
- Persists a pending notification and tells the first joining operator/admin once per downloaded update.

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

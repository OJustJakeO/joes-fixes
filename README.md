# Joe's Fix's

Standalone custom gameplay plugin for **Paper 26.3**, built with **Java 25**, using **GriefPrevention** for claim checks. This repository and its JAR are independent of all other plugins/projects.

## Build

```sh
mvn clean package
```

Requires JDK 25 and Maven. The JAR is generated in `target/`. GitHub Actions runs a build on pushes and pull requests and uploads the resulting JAR as an artifact.

## Install

1. Download the JAR artifact from the latest successful build in the repository's **Actions** tab.
2. Place it in your server's `plugins` directory.
3. Restart Paper.
4. Configure `plugins/JoesFixes/config.yml`.

## Implemented features

### Blocks and world interactions
- Silk-touch glow lichen (vines retain vanilla silk-touch behaviour)
- Axe-strip mushroom caps into mushroom stems
- Bonemeal coral blocks/fans to grow coral structures
- Bonemeal vines and wither roses
- Candles and pink petals can be placed unsupported
- Crying obsidian works in manually ignited Nether portal frames
- Cobblestone → gravel and gravel → sand stonecutter recipes
- Sponges absorb nearby lava; wet sponges use a larger radius; sponge is consumed
- Water cauldrons oxidize copper items by one stage per water level
- Redstone-controlled beacons and effects disabled by an opaque block above
- Glow berries grant glowing
- Daytime turtle egg hatching

### Containers and items
- Diamond toggles item frame visibility; slime ball toggles rotation lock
- 54-slot barrels with persistent custom inventory storage
- Furnace filter routes non-cookable input into the output slot when it can fit
- Dispensers can load campfires, fill/drain cauldrons, place pumpkins and carve pumpkins
- Named `public` containers and villagers bypass claim interaction denial
- Natural loot chests provide independent persistent loot per player
- Grindstone cleans NBT from shulker boxes and beehives
- Empty maps duplicate with paper in cartography tables
- Custom composter chances (see `CompostFeature.java` for the exact chance table)

### Mobs and server rules
- Named mobs can be silenced; `baby` names prevent age-up
- Silenced withers have their boss bar hidden
- Protected named mobs use GriefPrevention trust checks
- Structure respawns for shulkers, piglins, piglin brutes, evokers, vindicators, allays and desert village camels
- Bats spawn only on Halloween and above sea level
- Iron golem rolling cap: 10 within 112 blocks per 60 seconds
- Prevents patrol spawns, portal-spawned zombified piglins, zombies targeting villagers and allay/shulker duplication
- Cancels overlapping raids
- Piston TNT movement/duper patterns are blocked
- Growth, spread, cooking, natural mob spawning and entity block changes are paused near AFK players (EssentialsX AFK detection or `afk` metadata)
- Villager AI is disabled in enclosed 1×1 cells and restored when opened
- Pets owned by players offline for 60+ days can be unclaimed by right-clicking with a lead
- Librarians can offer Swift Sneak; fishermen can offer salmon buckets

### Commands
- `/joesfixes reload` — reload config (`joesfixes.admin`)
- `/sneakclickmending` — toggle sneak-right-click repair using XP (`joesfixes.mending`)
- `/iwanttobreakthisblock` — break a configured special block while inside your own claim (`joesfixes.specialbreak`)

The special-break block list is configurable under `special-break.blocks`.

## Development status

The code is compiling through GitHub Actions. It is still a development build and needs live gameplay testing on a Paper 26.3 test server before being considered production-ready. Some mechanics use Bukkit/Paper events and claim API reflection, so please test with your exact GriefPrevention build and world settings.

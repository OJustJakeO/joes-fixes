# Joe's Fix's

A standalone custom gameplay plugin targeting **Paper 26.3** and **Java 25**, with GriefPrevention claim integration. This repository is independent of any other project.

## Build

Install JDK 25 and Maven, then run:

```sh
mvn clean package
```

The plugin JAR is written to `target/`. GitHub Actions builds the project on pushes and pull requests and publishes the JAR as a workflow artifact.

## Install

1. Download the built JAR from the latest successful GitHub Actions build artifact.
2. Put it in your server's `plugins` folder.
3. Restart the server.
4. Configure `plugins/JoesFixes/config.yml`.

## Implemented modules

- Silk-touch glow lichen
- Diamond-toggle invisible item frames and slime-ball rotation locks
- Named mob silencing and `baby` age lock
- Glow berries grant glowing
- Custom composter chances and bone-meal harvest
- Cobblestone-to-gravel and gravel-to-sand stonecutter recipes
- Sponge lava absorption; wet sponge uses a larger radius
- Bonemeal vine growth and wither-rose spread
- Crying obsidian portal frame support
- Unsupported candle and pink-petal placement
- Cauldron water oxidizes copper items
- Redstone/obstruction beacon control
- 54-slot barrels with persistent storage
- Furnace filter sends non-cookable input to output
- Dispenser campfire, cauldron and pumpkin interactions
- Custom dragon reward drops and a monthly first-kill dragon egg
- Spawn restrictions, iron-golem rate limiting and daytime turtle egg hatching
- Structure-based mob respawns
- Per-player natural loot chest inventories
- Cartography-table empty map duplication with paper
- Swift Sneak librarian offer and fisherman salmon-bucket offer
- Pet unclaim after 60+ days offline by lead interaction
- GriefPrevention-aware protected mobs, natural loot chest owner-only breaking and special block command

## Commands

- `/joesfixes reload` — reload configuration (permission `joesfixes.admin`)
- `/sneakclickmending` — toggle sneak-right-click mending (permission `joesfixes.mending`)
- `/iwanttobreakthisblock` — break a configured special block while standing in your own claim (permission `joesfixes.specialbreak`)

## Claim integration

GriefPrevention is a soft dependency. Claim API access is resolved at runtime so the plugin can load without bundling GriefPrevention classes.

## Notes

This is still under active implementation. Some requested features remain to be completed and the JAR should be treated as a development build until tested on a live Paper 26.3 test server.

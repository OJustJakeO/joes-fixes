# Joe's Fix's

A standalone custom gameplay plugin for **Paper 26.3** and **Java 25**, designed for a server using **GriefPrevention**.

This repository contains only Joe's Fix's. It is independent of any other project.

## Build

Install JDK 25 and Maven, then run:

```sh
mvn package
```

The plugin JAR will be in `target/`.

## Install

1. Build the plugin.
2. Put the JAR from `target/` into the server's `plugins` folder.
3. Restart the server.
4. Edit `plugins/JoesFixes/config.yml` as needed.

## Admin command

`/joesfixes reload` reloads the configuration.

## Planned feature modules

- Block behaviour and custom recipes
- Container, dispenser and furnace behaviour
- Exact composting chances
- Dragon rewards and monthly egg persistence
- Mob spawning, naming rules and structure respawns
- Server restrictions and anti-exploit rules
- GriefPrevention claim-aware interactions
- Per-player loot refill and map duplication
- Commands, permissions, configuration and persistence

Claim-dependent features will use GriefPrevention's claim data and trust rules. Feature modules will be added incrementally and tested against the target Paper version.
# DirectXP — Instant XP, Zero Orbs

Lightweight Minecraft mod for **1.20.1 (Forge)** and **1.21.1 (NeoForge)** that eliminates experience orb lag by routing all XP directly to the player.

## Features

- **Universal Kill Attribution:** Kills with melee, bows, crossbows, tridents, **TaCZ guns**, modded projectiles, explosions, bleed/fire finish-offs, and tamed pets all award XP directly to the killer at any distance — zero XP orbs dropped.
- **Instant Bottles o' Enchanting:** Right-click to absorb XP directly (`3–11` vanilla range, configurable). **Sneak + Right-click** absorbs the entire held stack in one click.
- **Modded XP Items & All Other Sources:** Mining ores, smelting, villager trading, breeding, fishing, thrown XP bottles, and modded XP items (Create Experience Nuggets, Mystical Agriculture, etc.) have their XP orbs intercepted and credited straight to the player.
- **Full Mending Support:** Direct XP repairs damaged Mending gear at vanilla's `2 durability / 1 XP` rate (including multi-item overflow on large bursts) before adding the remainder to your XP bar.
- **Zero Multi-Kill XP Loss:** Fixes vanilla `takeXpDelay` drop-off — killing 20 mobs in one blast or absorbing a 64-stack of bottles awards 100% of the XP.
- **Ender Dragon Direct Split:** Splits boss XP evenly across participating players with no laggy orb rain and no double-granting.
- **Zero Mixins / Server-Friendly:** Pure event-based implementation with full `directxp-common.toml` configuration.

## Project Layout

- `1.20.1-forge/` — Minecraft `1.20.1`, Forge `47.4.0`, Java `17`
- `1.21.1-neoforge/` — Minecraft `1.21.1`, NeoForge `21.1.233`, Java `21`

## Build

```powershell
# Build both versions into dist/
.\build-all.ps1

# Or build individually:
cd 1.20.1-forge; .\gradlew.bat build
cd 1.21.1-neoforge; .\gradlew.bat build
```

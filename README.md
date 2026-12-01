<p align="center">
  <img src="logo.png" alt="DirectXP logo" width="160">
</p>

# DirectXP

A Minecraft mod for 1.20.1 (Forge) and 1.21.1 (NeoForge) that sends experience straight to the player instead of dropping XP orbs.

## What it does

When you kill a mob with melee, a bow, a crossbow, a trident, a TaCZ gun, another modded projectile, an explosion, or a tamed pet, the XP goes directly to you at any distance. If a mob dies a few seconds later to fire, bleed, or fall damage, DirectXP keeps track of who last hurt it (100 ticks by default) so you still get the credit.

Right-clicking a Bottle o' Enchanting absorbs its XP right away (3 to 11 XP, matching vanilla) instead of throwing a bottle. Holding sneak while right-clicking uses the entire held stack in one click.

Other XP sources are intercepted before orbs enter the world. Mining ores, smelting, villager trading, breeding, fishing, thrown XP bottles, and modded XP items (like Create Experience Nuggets or Mystical Agriculture) route their XP directly to the player.

## Gameplay details

- Mending works as expected. Direct XP repairs damaged Mending items first at vanilla's 2 durability per 1 XP rate, and large bursts spill over across multiple damaged pieces before adding the rest to your XP bar.
- Multi-kills and stack bottle uses grant the full amount. DirectXP bypasses vanilla's 2-tick `takeXpDelay`, so blowing up a group of mobs or absorbing 64 bottles at once does not drop XP.
- Ender Dragon XP splits evenly among players within 160 blocks, and the delayed death orbs are cancelled so the boss does not pay out twice.
- Everything runs through standard Forge and NeoForge events with no mixins. Clients do not need the mod installed to join a server running it, and all behavior can be toggled in `directxp-common.toml`.

## Project layout

- `1.20.1-forge/`: Minecraft 1.20.1, Forge 47.4.0, Java 17
- `1.21.1-neoforge/`: Minecraft 1.21.1, NeoForge 21.1.233, Java 21

## Building

```powershell
# Build both jars into dist/
.\build-all.ps1

# Or build one version at a time
cd 1.20.1-forge; .\gradlew.bat build
cd 1.21.1-neoforge; .\gradlew.bat build
```

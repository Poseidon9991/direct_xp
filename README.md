<p align="center">
  <img src="assets/banner-hero.png" alt="DirectXP Banner" width="100%">
</p>

<p align="center">
  <img src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/supported/forge_vector.svg" alt="Supported on Forge" height="44">
  <img src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/supported/neoforge_vector.svg" alt="Supported on NeoForge" height="44">
  <img src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/requires/minecraft_vector.svg" alt="Minecraft 1.18.2 - 1.21.4" height="44">
  <img src="https://img.shields.io/badge/MC-1.18.2%20%7C%201.19.2%20%7C%201.20.1%20%7C%201.21.1%20%7C%201.21.4-22c55e?style=for-the-badge" alt="Minecraft Versions" height="36">
  <img src="https://img.shields.io/badge/License-GPL--3.0-f59e0b?style=for-the-badge" alt="GPL-3.0 License" height="36">
</p>

---

<p align="center">
  <img src="assets/banner-overview.png" alt="Overview" width="100%">
</p>

**DirectXP** is a lightweight Minecraft mod for **Forge** (`1.18.2`, `1.19.2`, `1.20.1`) and **NeoForge** (`1.21.1`, `1.21.4`) that routes experience straight to players instead of dropping XP orbs, eliminating orb lag and missed XP at long range—with a master XP toggle and per-activity multiplier controls.

> **Server-side friendly & zero mixins:** DirectXP runs exclusively on standard Forge and NeoForge events with cached config values on hot paths. Clients do not need DirectXP installed to join a server running it.

### Quick Summary
- Kill mobs from any distance (melee, bows, TaCZ guns, modded projectiles, explosions, tamed pets) and receive XP immediately.
- Right-click **Bottle o' Enchanting** to absorb XP directly; **Sneak + Right-click** to absorb the entire held stack in one click.
- Mining, cooking/smelting, farming/breeding, fishing, villager trading, and modded XP items all route straight to your XP bar (or Mending gear first).
- Toggle all XP gain on/off or tune global and per-activity XP multipliers in `directxp-common.toml`.

---

<p align="center">
  <img src="assets/banner-features.png" alt="Features" width="100%">
</p>

### Direct Combat XP
- Grants mob kill XP directly to the killer across **melee, bows, crossbows, tridents, TaCZ guns, modded projectiles, explosions, and tamed pets**.
- Tracks delayed kills (fire, bleed, fall damage, explosions) within a configurable attribution window (`100` ticks by default).
- Splits **Ender Dragon** XP evenly among participating players within `160` blocks and suppresses the delayed death orb rain so the boss never pays out twice.

### Direct XP Bottles & Modded Items
- Right-clicking a **Bottle o' Enchanting** grants its XP instantly (`3–11` XP by default, matching vanilla's triangular roll) without spawning orbs.
- **Sneak + Right-click** absorbs the entire held stack at once with zero `takeXpDelay` loss.
- Optionally returns empty Glass Bottles (`returnGlassBottle = true`).
- Intercepts thrown XP bottles and modded XP items (such as **Create Experience Nuggets** and **Mystical Agriculture**).

### Activity Interception & Mending
- Intercepts XP orbs from **mining** (ores, spawners, sculk), **cooking/smelting** (furnaces, smokers, blast furnaces), **farming** (animal breeding, modded crop XP), **fishing**, **villager trading**, and other modded sources before orbs enter the world.
- **Full Mending support**: repairs damaged Mending gear first at vanilla's repair ratio (including 1.21+ data-driven `REPAIR_WITH_XP`), spilling across multiple damaged pieces before adding leftover XP to your bar.
- **Zero `takeXpDelay` loss**: multi-kills and stack bottle uses always grant the full amount.

### Configurable XP Toggle & Multipliers
- Disable all XP gain cleanly (`xpGainEnabled = false`)—cancels mob drops, dragon orb rain, and world XP orbs.
- Tune `globalXpMultiplier` and **8 separate activity multipliers** from `0.0` (disabled) up to `100.0`, with unbiased probabilistic rounding for fractional rates (e.g. `0.5` on 1-XP drops averages `0.5`).

---

<p align="center">
  <img src="assets/banner-config.png" alt="Configuration" width="100%">
</p>

Config file location: `.minecraft/config/directxp-common.toml`

### `[general]`
| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Master toggle for DirectXP (disabling restores vanilla orb behavior). |
| `xpGainEnabled` | `true` | Enable or disable all XP gain from any activity when DirectXP is active. |
| `mendingSupport` | `true` | Repair damaged Mending gear before adding remaining XP to the player's bar. |
| `playXpSound` | `true` | Play a soft rate-limited XP pickup chime on direct XP gain. |
| `showActionBarPopup` | `false` | Display a `+N XP` action-bar popup on direct XP gain. |

### `[combat]`
| Key | Default | Description |
| --- | --- | --- |
| `directMobXp` | `true` | Grant mob kill XP directly to the killer. |
| `includeTamedKills` | `true` | Credit XP to the owner when a tamed pet or owned entity gets the kill. |
| `killAttributionWindowTicks` | `100` | Ticks (`10`–`600`) after damaging a mob to keep kill credit. |
| `directDragonXp` | `true` | Split Ender Dragon XP directly among nearby players. |

### `[bottles_and_items]`
| Key | Default | Description |
| --- | --- | --- |
| `directXpBottles` | `true` | Right-clicking Bottle o' Enchanting grants XP directly. |
| `sneakUseWholeStack` | `true` | Sneak + right-click absorbs the entire held stack at once. |
| `bottleXpMin` / `bottleXpMax` | `3` / `11` | Min/max XP rolled per Bottle o' Enchanting (`1`–`10000`). |
| `returnGlassBottle` | `false` | Return an empty Glass Bottle per absorbed XP bottle. |

### `[orbs]`
| Key | Default | Description |
| --- | --- | --- |
| `interceptAllXpOrbs` | `true` | Intercept remaining XP orbs and route XP directly to the player. |
| `orbPickupRadius` | `16.0` | Fallback search radius (`2.0`–`64.0` blocks) for unattributed orbs. |
| `cancelOrphanOrbs` | `true` | Cancel orbs with no player in range (reduces idle farm orb lag). |

### `[multipliers]`
All multipliers range from `0.0` (no XP) to `100.0` (`1.0` = vanilla).

| Key | Default | Applies to |
| --- | --- | --- |
| `globalXpMultiplier` | `1.0` | All XP gained through DirectXP (stacks with activity multipliers). |
| `mobKillXpMultiplier` | `1.0` | Mob and Ender Dragon kills. |
| `miningXpMultiplier` | `1.0` | Breaking ores, spawners, sculk, and other non-crop blocks. |
| `cookingXpMultiplier` | `1.0` | Furnace, Smoker, and Blast Furnace smelting/cooking. |
| `farmingXpMultiplier` | `1.0` | Animal breeding and modded crop-harvest XP. |
| `fishingXpMultiplier` | `1.0` | Fishing catches. |
| `tradingXpMultiplier` | `1.0` | Villager trading. |
| `bottleXpMultiplier` | `1.0` | Bottles o' Enchanting and modded XP items. |
| `otherActivityXpMultiplier` | `1.0` | Grindstone, uncategorized modded orbs, and any other activity. |

---

<p align="center">
  <img src="assets/banner-versions.png" alt="Versions" width="100%">
</p>

| Folder | Minecraft | Loader | Java |
| --- | --- | --- | --- |
| `1.18.2-forge/` | 1.18.2 | Forge 40.3.0 | 17 |
| `1.19.2-forge/` | 1.19.2 | Forge 43.5.0 | 17 |
| `1.20.1-forge/` | 1.20.1 | Forge 47.4.0 | 17 |
| `1.21.1-neoforge/` | 1.21.1 | NeoForge 21.1.233 | 21 |
| `1.21.4-neoforge/` | 1.21.4 | NeoForge 21.4.161 | 21 |

### Building & Testing

```powershell
# Build and test all versions into dist/
.\build-all.ps1

# Or build / test a single version
cd 1.18.2-forge;    .\gradlew.bat build
cd 1.19.2-forge;    .\gradlew.bat build
cd 1.20.1-forge;    .\gradlew.bat build
cd 1.21.1-neoforge; .\gradlew.bat build
cd 1.21.4-neoforge; .\gradlew.bat build
```

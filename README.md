# Herobrine: Herodays (`v1.0.0`)

A four-act *Doomsday / Secret Wars*-inspired multiverse incursion RPG mod for **Minecraft Java Edition `26.4.1`** (**Fabric + Fabric API only** — zero extra library downloads!).

When Herobrine reaches his final heart, he cancels death, fractures the Overworld sky with real world-space fog/sky rendering, and triggers an Incursion. Assemble the **Earth-Prime** squad, enter the colliding **Battleworld / Convergence Rift** (powered by bundled NucleoidMC Fantasy + a custom floating-island `ChunkGenerator`), clash with **Earth-B**'s rival team, and unite both squads into an 8-hero **Coalition Megawar** against Overcharged Prime Herobrine and his multiversal Barons.

## Install (Players Only Need 2 Things)
1. Install **Fabric Loader `0.20.1`** for Minecraft Java **`26.4.1`**.
2. Put **both** of these in `.minecraft/mods/`:
   - **Fabric API `0.170.1+26.4.1`**
   - **`herobrine-herodays-1.0.0.jar`** *(Fantasy `0.8.5+26.4` is already bundled inside!)*

## Key Features
- **Pure Vanilla Java Entities (`64×64` classic/slim + `64×32` Herobrine):** Zero GeckoLib dependency, custom procedural animations (`idle`, `walk`, `attack`, `fly`, `levitate`, `kneel`, `downed`), and your custom skins wired in (Doctor Doom, Iron Man, Spider-Man, Black & Gold Sorcerer, Dark Reaper, Glitch Entity, Tobi Kamui minion, and swarming Buff Villagers).
- **World-Space Sky & Fog Mixins:** `FogRendererMixin` & `SkyRendererMixin` blend sky color, crimson/cyan horizon rings, daylight stars, and storm fog per Act.
- **Dark Souls-Style RPG Layer:**
  - **Dodge-Roll / Rift-Dash (`V` key, rebindable)** with Stamina bar & real `0.5s` i-frames.
  - **Rift Essence** currency & **Bonfire-style Rift Anchor Sanctuary** (Rest & Restore, upgrade **Vitality / Might / Endurance / Command**).
  - **Boss Title Banners** & **1.0s–1.4s readable attack telegraphs** (`OrbitalBeam`, `Dread-Brine`, `Chrono-Brine`).
- **Four-Act Comic Story (`Issue #1`–`#4`):**
  - Caption box HUD panels, full advancement chain (`final_incursion` → `squad_assembled` → `clash_truce` → `megawar_victory`).
  - Real custom Java combat entities (`RiftBolt`, `RicochetShield`, `HomingMissile`, `RuneRing`, `OrbitalBeam`, `ChaosOrb`).
  - Interactive Act II blocks (`Arc Relay Pylon` charged with Redstone Dust, `Stasis Lock Crystal` blocks to shatter).
  - Custom `BattleworldChunkGenerator` for floating fractured sky-islands and monolith spires around the arena.
  - Endgame reward: **Multiverse Recall Emblem** to travel between the Overworld Anchor and Battleworld anytime.

## Admin / Testing Commands (OP Level 2)
- `/incursion spawn_herobrine`
- `/incursion recruit_all`
- `/incursion phase <0..5>`
- `/incursion summon_squad`
- `/incursion teamup_charge`
- `/incursion reset`

## Build
```bash
./gradlew build
```
Output jar: `build/libs/herobrine-herodays-1.0.0.jar`.

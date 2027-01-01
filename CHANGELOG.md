# Changelog

All notable changes to **Herobrine: Herodays** are documented here.
Target: Minecraft Java `26.4.1` · Fabric Loader `0.20.1` · Fabric API `0.170.1+26.4.1` · Java 25.

## [v1.5.1] — 2027-01-01

### Fixed — Black sky on Android / OpenGL-ES translation layers
- The sky sprite atlas (glow, star, ring, nebula, bolt, crescent, white) is now a **pre-baked PNG resource** (`assets/incursion/textures/environment/incursion_sky_atlas.png`) loaded through the vanilla `TextureManager` instead of being created/uploaded at runtime with `GpuDevice.createTexture` + `CommandEncoder.writeToTexture`. This removes the most translation-layer-sensitive GPU call from the sky renderer and also eliminates the first-frame atlas bake hitch.
- The shared sequential `QUADS` index buffer is now fetched **before** binding the `END_SKY` pipeline (matching Doomsday's draw order) so index upload can never disturb pipeline state.
- **Safe fallback on failure:** if the custom sky mesh/pipeline throws on a given renderer, the renderer logs one warning (`Incursion sky prepare/draw failed - falling back to the vanilla sky on this renderer`), disables itself, and **stops darkening the vanilla sky** — so an unsupported renderer now shows the normal vanilla sky instead of a full black sky. Health resets on renderer `close()` / resource reload.

## [v1.5.0] — 2027-01-01

### Fixed — Flat Maroon Sky (Convergence Rift / End Skybox)
- **Root cause:** the Convergence Rift dimension type uses `skybox: "end"`, and the old `SkyRendererMixin.render` injection used `@At("TAIL")`, which only targeted the Overworld branch's return; the End-skybox branch returns early, so the Incursion sky/planets were never drawn there and the flat vanilla maroon End sky showed instead. The old planet quad was also horizontal (XZ plane), making it effectively edge-on to the camera.
- Replaced the old quad renderer with a dedicated full-sky renderer (`CubePlanetSkyRenderer`) that builds a full-sphere `POSITION_TEX_COLOR` mesh and draws it through the same RenderPearl `RenderPipelines.sky(END_SKY)` pipeline Doomsday uses (`core/position_tex_color`, translucent blend, `QUADS`), covering both **Overworld** and **End** skyboxes.
- `SkyRendererMixin` now hooks `extractRenderState` TAIL (handles both skyboxes, no early return on End), `prepare` HEAD (mesh + atlas upload), `render` RETURN (fires for every return opcode), and `close` HEAD (GPU resource cleanup).

### Added — Realistic Planet Skies
- **Earth-Prime**, the **colliding Earths**, a cyan-tinted **Earth-B** (Moods 2/3) and a **far moon** rendered as curved, camera-facing spherical billboards above the horizon (27°–54° elevation, spread across azimuths) using the 512×512 orb artwork, with size variation, slow spin/bob, coloured halos and bloom.
- **Opaque mood-gradient sky dome:**
  - Mood 1 (Final Breath / apocalypse): deep indigo zenith with charcoal-crimson horizon.
  - Mood 2 (Earth-B Rift): cyan-violet deep space.
  - Mood 3 (God Emperor Blood Storm): blood-crimson storm sky.
  - Mood 4 (Victory Dawn): golden dawn sky with warm clouds.
- **Procedural starfield** (~430 twinkling stars with cross-flare sprites + tilted Milky Way band), **fbm-painted nebula/aurora clouds**, drifting embers, **Rift crescent/rings + crackling arcs** (Mood 2), **blood-storm sky lightning** (Mood 3), and explosion **flash overlays**.

### Added — Upgraded VFX (inspired by Catastrophica & Cosmic Disasters)
- New world-space burst kinds in `VfxBurstManager`:
  - **Kind 4 — Singularity / black-hole vortex:** concentric accretion rings tightening inward, rotating vertical polar rings, white-hot core.
  - **Kind 5 — Meteor / comet streak:** blazing multi-plane column, hot head and expanding ground flare ring.
  - **Kind 6 — Rift lightning arc:** jagged multi-segment vertical bolt with glow, hot core, ground discharge ring.
- Added helpers `drawVerticalRing` and `drawBolt`; existing textured shockwaves, crescent slashes, pillars, cracks and glow renders retained.

### Added — Doomsday Mechanics (ported with permission)
- New `IncursionHavoc` server director (wired into `IncursionTickHandler`, reset on server stop):
  - **Cratering / ground rupture** (ported from Doomsday `Havoc.crater`): carved spherical bowls with magma / blackstone / netherrack / obsidian / cobbled-deepslate scar floors, lava cores on large craters, scorched rims and fires. Protects bedrock, barriers, command blocks, portals, structure blocks and block entities.
  - **Lifted debris / structural collapse** (ported from `Havoc.tear` + `Debris.lift`): spheres of terrain torn out and thrown skyward as falling blocks that crash back down.
  - **Meteor showers** (ported from `Debris` + `Shard`): server-simulated fireballs with flame/smoke trails that crater the ground, explode, push nearby players and trigger meteor-streak / shockwave / singularity VFX and camera shake.
  - **Rift lightning strikes** (ported from `Omen.strike`): visual-only lightning bolts with jagged bolt + ground ring VFX.
  - **Sky gravity shifts** (ported from `Gravity`): transient `GRAVITY` + `FALL_DAMAGE_MULTIPLIER` modifiers per sky mood — weight `0.94` (Mood 1), `0.88` (Mood 2), `0.80` (Mood 3), restored on Mood 4 / inactive phases.
- Safety gating: terrain destruction only occurs in the Overworld during active apocalyptic acts (`INCURSION_ACTIVE`, `CLASH`, `MEGAWAR`); effects are visual/particle-only during the prologue / recruitment phase and inside the Convergence Rift arena so player builds and the arena are never damaged.
- Periodic Blood Storm sky flash pulses (`AtmospherePayload` with flash ticks).

### Notes
- Reference mods: Catastrophica (MIT) and Cosmic Disasters (MIT) informed VFX styling; Doomsday (`Dooms-Day-0.4.0-alpha-fabric-26.4.1.jar`, All Rights Reserved) mechanics were ported with the author's explicit permission. World Weaver (`worldweaver-26.4.3.jar`) is a NeoForge world-generation library with no Fabric entrypoint and was not used.
- Dependency surface unchanged: Fabric + Fabric API only; Fantasy `0.8.5+26.4` remains bundled.

## [v1.4.0] — Realistic Earth Skybox, Textured VFX & Stability Pass
- First pass at realistic planet skybox, textured world-space VFX sprites and hero ability renderers.
- Stability fixes: client tick rate, state resets, cutscene timeout/debounce/death handling, Final Breath recovery, Convergence level reopen, Megawar boss NBT/restart repair, arena placement, sanctuary/clash gating, persisted Rift Outposts.

## [v1.3.0] — Keyframe Anime Cutscenes, Colliding Cube Earths & Dynamic World
- Balanced 1–2 minute Prologue boss fight (`180 HP`).
- Built-in multi-bone keyframe animator (no GeckoLib), solo/co-op opening cutscene, branching choices.
- Dark destruction sky, colliding cube Earths, landmark shrines, Rift Pillars, fractured Rift Outposts.

## [v1.2.0] — 3D Volumetric VFX & Game-Feel
- World-space VFX bursts, real renderers for all six hero ability projectiles, trauma camera shake and FOV punch, pixel face portraits in cutscenes, combat callouts.

## [v1.1.0] — Story-Locked Campaign & Cutscene Engine
- Detached-camera prologue, letterbox cutscene UI, dialogue choices, auto-equip Netherite kit and story-lock progression.

## [v1.0.0]
- Initial four-act incursion campaign: Final Breath, Earth-Prime recruitment, Convergence Rift Clash, Endgame Megawar.

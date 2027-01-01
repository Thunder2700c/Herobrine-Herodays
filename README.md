# Herobrine: Herodays (`v1.5.1`)

A four-act *Doomsday / Secret Wars*-inspired multiverse incursion RPG mod for **Minecraft Java Edition `26.4.1`** (**Fabric + Fabric API only** — zero extra library downloads!).

When Herobrine reaches his final heart, he cancels death, fractures the Overworld sky with a planet-filled deep-space backdrop, and triggers an Incursion. Assemble the **Earth-Prime** squad, enter the colliding **Battleworld / Convergence Rift** (powered by bundled NucleoidMC Fantasy + a custom floating-island `ChunkGenerator`), clash with **Earth-B**'s rival team, and unite both squads into an 8-hero **Coalition Megawar** against Overcharged Prime Herobrine and his multiversal Barons.

## Install (Players Only Need 2 Things)
1. Install **Fabric Loader `0.20.1`** for Minecraft Java **`26.4.1`**.
2. Put **both** of these in `.minecraft/mods/`:
   - **Fabric API `0.170.1+26.4.1`**
   - **`herobrine-herodays-1.5.1.jar`** *(Fantasy `0.8.5+26.4` is already bundled inside!)*

## Key Features
- **Milestone 9.1 (`v1.5.1`) — Android / GLES Sky Compatibility & Fallback:**
  - Sky sprite atlas is now a pre-baked PNG loaded via the vanilla `TextureManager` (no runtime `createTexture`/`writeToTexture` GPU upload), index buffer fetch moved before pipeline binding to match Doomsday's draw order, and failed sky pipelines now log once, disable themselves and leave the vanilla sky untouched (no more black sky fallback on unsupported translation layers).
- **Milestone 9 (`v1.5.0`) — Full-Sky Planet Rendering, Cataclysm VFX & Doomsday Mechanics:**
  - **Fixed flat maroon sky (Convergence Rift / End skybox):** replaced the old edge-on single quad that never ran on the End-skybox early return with a dedicated full-sphere `POSITION_TEX_COLOR` sky mesh drawn through the same `RenderPipelines.sky(END_SKY)` pipeline Doomsday uses — covering the entire sky in every dimension for both Overworld and End skyboxes, so the vanilla maroon End sky can never show through again.
  - **Realistic Earth planets in the sky:** Earth-Prime (`earth_prime_orb.png`), the colliding Earths (`earth_collision_orb.png`), a cyan-tinted Earth-B (Rift/Blood Storm) and a far moon are rendered as curved, camera-facing spherical patches above the horizon (27°–54° elevation, spread across azimuths) with size pulsing, slow spin/bob, coloured halos and bloom.
  - **Living deep-space skies per mood:** opaque mood-gradient dome (indigo-crimson apocalypse, cyan-violet Rift, blood-storm crimson, golden Victory Dawn), ~430 twinkling stars + Milky Way band, fbm-painted nebula/aurora clouds, drifting embers, a glowing Rift crescent/ring with crackling arcs (Mood 2), blood-storm sky lightning (Mood 3) and explosion flash overlays.
  - **Upgraded VFX:** new world-space burst kinds — **Singularity / black-hole vortex** (concentric accretion rings + polar rings + white-hot core), **Meteor / comet streak** (blazing column, hot head, ground flare) and **Rift lightning arc** (jagged multi-segment bolts) — alongside the textured shockwaves, slashes, pillars and cracks.
  - **Doomsday mechanics ported (with permission):** `IncursionHavoc` brings cratering/ground rupture (carved bowls, magma/blackstone/netherrack/obsidian scar floors, lava cores, scorched rims and fires), lifted debris blocks (structural collapse), server-simulated meteor showers with trails/impacts/player knockback/camera shake, visual rift lightning strikes, and **mood-based gravity & fall-damage shifts** (`0.94 / 0.88 / 0.80` weight in Moods 1–3). Terrain damage only applies in the Overworld during active apocalyptic acts; it is visual-only during the prologue/recruiting and inside the Convergence Rift arena.
- **Milestone 8 (`v1.4.0`) — Realistic Earth Skybox, Textured VFX & Stability Pass:**
  - **Realistic Planet Skybox:** newly rendered Earth-Prime orb, colliding Earths and Earth-B counterpart now draw in the real sky pass (`SkyRendererMixin` + `RenderPipelines.sky`), visible from both Overworld and End with deep-space mood colors, brighter stars and vanilla clouds hidden during Incursion skies.
  - **Textured VFX:** all world-space burst effects (shockwaves, crescent slashes, pillars, glow, cracks) and hero ability projectiles (`RiftBolt`, `RicochetShield`, `HomingMissile`, `ChaosOrb`, `RuneRing`, `OrbitalBeam`) now use generated textured sprites instead of flat shapes.
  - **Stability & Bugfixes:** fixed client tick running per-frame, reset client state on join/disconnect, cutscene timeout/debounce/frame resend and death-screen handling, restart-safe Final Breath recovery, Convergence level reopen, Megawar boss NBT/restart repair, arena chunk/placement fixes, Sanctuary/Clash gating with the Reality Stabilizer, recruitment/hero/rally fixes, and persisted Rift Outposts.
- **Milestone 7 (`v1.3.0`) — Keyframe Anime Cutscenes, Colliding Cube Earths & Dynamic World:**
  - **1–2 min balanced Prologue Boss Fight** (`180 HP`, fair `3.0–3.5` DMG, Phase 2 backup scouts + sky-lightning telegraph at `50%` HP).
  - **Built-in Multi-Bone Keyframe Animator** (`CinematicPoseManager` + `PlayerModelMixin` + `IncursionHumanoidModel` — zero extra mod downloads!).
  - **Traveler-vs-Wanderer Solo & Co-op Opening Cutscene:** charge run → Herobrine 1-hand block & knockback slide → flank dash behind him (Co-op splits left/right pincer!) → Herobrine `180°` snap-turn wave → mid-air bow jump firing real arrows (`180 → 135 HP`) → superhero landing crouch & choice!
  - **Dark Destruction Sky + 3D Colliding Cube Earths:** two approaching Cube Earths in the North sky + two half-destroyed colliding Cube Planets with magma blast ring & debris chunks in the opposite South sky, plus the **"UNKNOWN SIGNAL" Comms Call** cutscene right after Herobrine disappears.
  - **Dynamic Adventure World:** Upgraded landmark shrines, glowing horizon Rift Pillars above unrecruited heroes, ash/ember weather, distant sky lightning, and fractured **Rift Outposts** with guarded loot chests along routes!
- **3D Volumetric VFX & Game-Feel (`v1.2.0` — zero extra library downloads!):**
  - Clean-room Java adaptations inspired by MIT open-source Fabric VFX patterns (`VFX-Weaver` trauma camera shake & FOV punch, `BBSVFX` crescent slash arcs & energy columns, `orbital-laser` concentric strike rings).
  - Replaced all 6 placeholder `NoopRenderer`s with real glowing 3D renderers (`RiftBolt`, `RicochetShield`, `HomingMissile`, `ChaosOrb`, `RuneRing` golden hexagram mandala, `OrbitalBeam` shrinking reticle → blazing `68m` orbital laser column); upgraded to textured sprites in `v1.4.0`.
  - World-space `VfxBurstManager` (`LevelRenderEvents.COLLECT_SUBMITS`) for expanding **shockwave rings**, **anime crescent slash arcs**, **volumetric sky pillars**, and **sky-crack halos**.
  - **Auto-cropped 2D pixel face portraits** (from all 15 entity skins) inside Cutscenes & Comic Captions, **pitched typewriter voice-blips**, and **mid-fight combat subtitle callouts** (`Dread-Brine`, `Chrono-Brine`, `Orbital Strike`).
- **Genshin-Style Story-Locked Campaign & Cutscene Engine (`v1.1.0`):**
  - Fresh worlds automatically equip you in **Full Netherite gear** (plus **Netherite Pickaxe** & **64 Cobblestone**), keep you in **`SURVIVAL` mode** with **`KEEP_INVENTORY` forced `true`**, and launch a real-time 3D detached-camera **Prologue Cutscene** where your own character lunges in, slashes **Prime Herobrine**, visibly damages him, triggers his counter-shockwave, and opens **branching Genshin-style dialogue choices** before handing combat control straight to you!
  - Full cinematic camera system (`CameraMixin`, `HudMixin`, `KeyboardInputMixin`, `CutsceneScreen`) with animated black letterbox bars, speaker nameplate & diamond divider, typewriter dialogue, `[1]/[2]` or clickable choice pills, `[ESC]`/`[K]`/Skip button, and smooth camera ease-out across **Prologue, Act I Final Breath, Act II Hero Intros, Act III Battleworld Clash, Act IV God Emperor Reveal, and Epilogue Victory**.
  - Unlocks free-roam `SURVIVAL` automatically after clearing the Epilogue (or via `/incursion story_lock false`). Zero soft-locks: punching `Stasis Lock` crystals works in Adventure mode, and Site #2 supplies Redstone Dust automatically.
- **Pure Vanilla Java Entities (`64×64` classic/slim + `64×32` Herobrine):** Zero GeckoLib dependency, custom procedural animations (`idle`, `walk`, `attack`, `fly`, `levitate`, `kneel`, `downed`), and your custom skins wired in (Doctor Doom, Iron Man, Spider-Man, Black & Gold Sorcerer, Dark Reaper, Glitch Entity, Tobi Kamui minion, and swarming Buff Villagers).
- **Sky & Fog Mixins:** `FogRendererMixin`, `SkyRendererMixin` and `CloudRendererMixin` blend deep-space sky colors, horizon rings, brighter stars, storm fog and planet visibility per Act.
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
- `/incursion replay_prologue` — Replay the Full Netherite opening cutscene immediately
- `/incursion story_lock <true|false>` — Toggle story-locked Adventure mode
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
Output jar: `build/libs/herobrine-herodays-1.5.1.jar`.

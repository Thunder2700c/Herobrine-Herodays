# Herobrine: Herodays

A four-act multiverse incursion narrative mod for **Minecraft Java Edition 26.4.1** (Fabric).

When Herobrine reaches his final heart, he cancels death, shatters the sky, triggers an Incursion, and vanishes. Assemble the **Earth-Prime** squad, enter the **Convergence Rift** dimension (powered by NucleoidMC Fantasy), clash with **Earth-B**'s rival team, and unite both squads into an 8-hero **Coalition Megawar** against Prime Herobrine and his multiversal variants.

## Stack & Dependencies
- **Minecraft Java:** `26.4.1` (unobfuscated, Java 25)
- **Fabric Loader:** `0.20.1`
- **Fabric Loom:** `1.19.7`
- **Fabric API:** `0.170.1+26.4.1`
- **NucleoidMC Fantasy:** `0.8.5+26.4` *(bundled via Jar-in-Jar — no separate install needed)*
- **Models & Animations:** Pure vanilla `HumanoidModel` / `PlayerModel` *(zero GeckoLib dependency — supports native `64×64` layered skins + `64×32` classic skins)*
- **Gradle:** `9.8.0`

## Mod ID & Package
- Mod ID: `incursion`
- Base package: `com.incursion`

## Four-Act Progression
1. **Act I — The Final Breath:** Herobrine cancels lethal damage at 2.0 HP, levitates with a shockwave, tints the Overworld sky crimson-violet, vanishes, spawns an Incursion Rift Anchor, and grants a Multiverse Distress Beacon.
2. **Act II — Assemble the Squad:** Track and recruit all 4 Earth-Prime heroes (`Vanguard`, `Apex MK`, `Astral Warden`, `Titan Breaker`) via Signal Site mini-encounters, and command them with the Squad Tactical Relay.
3. **Act III — Clash of Realities:** Open the runtime Convergence Rift dimension with a Reality Stabilizer Core, battle Earth-B's 4 rival heroes (`Iron Sovereign`, `Crimson Weaver`, `Volt Reaper`, `Obsidian Colossus`), and stagger them into a non-lethal truce.
4. **Act IV — The Endgame Megawar:** Both squads unite as `COALITION_ALLY` against the Rift Army, 3 Herobrine Variant Lieutenants (`Dread-Brine`, `Chrono-Brine`, `Phantom-Brine`), and Overcharged Prime Herobrine. Charge the Coalition Team-Up Meter and blow the Coalition Horn for the 8-hero Combined Ultimate.

## Admin / Debug Commands (OP Level 2)
- `/incursion phase <0..5>`
- `/incursion recruit_all`
- `/incursion spawn_herobrine`
- `/incursion teamup_charge`
- `/incursion reset`

## Build
```bash
./gradlew build
```
Output jar is produced under `build/libs/`.

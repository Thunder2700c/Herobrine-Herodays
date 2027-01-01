package com.incursion.combat;

import com.incursion.network.IncursionPackets;
import com.incursion.state.IncursionPhase;
import com.incursion.state.IncursionWorldState;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Doomsday-inspired cataclysm mechanics ported to the Incursion sky moods (v1.5.0).
 *
 * <p>Ported from the Doomsday mod's {@code world.Havoc}, {@code world.Debris}, {@code world.Shard}
 * and {@code world.Gravity} (used with the author's permission):</p>
 * <ul>
 *   <li><b>Cratering / ground rupture</b> — impact craters that carve a spherical bowl, leave a
 *       magma/blackstone/netherrack/obsidian scar floor with lava at the core, scorch the rim and
 *       ignite fires.</li>
 *   <li><b>Lifted debris</b> — chunks of terrain are torn out and thrown skyward as falling blocks
 *       that crash back down (structural collapse).</li>
 *   <li><b>Meteor showers</b> — server-simulated fireballs arcing down from the upper atmosphere
 *       that leave a particle trail, crater the ground, push players and trigger our client-side
 *       meteor-streak / shockwave / singularity VFX.</li>
 *   <li><b>Sky gravity shifts</b> — player gravity and fall-damage multipliers are modulated by the
 *       active sky mood (stronger during the Blood Storm), using transient attribute modifiers.</li>
 *   <li><b>Rift lightning</b> — visual-only lightning strikes with jagged bolt VFX.</li>
 * </ul>
 *
 * <p>Terrain destruction only happens in the Overworld; inside the Convergence Rift arena the
 * effects stay visual/particle-only so the arena structure is never damaged.</p>
 */
public final class IncursionHavoc {
    private static final Identifier GRAVITY_ID = Identifier.fromNamespaceAndPath("incursion", "sky_gravity");
    private static final List<Meteor> METEORS = new ArrayList<>();
    private static final int MAX_METEORS = 28;
    private static int counter = 0;

    private IncursionHavoc() {
    }

    private static final class Meteor {
        final ServerLevel level;
        double x, y, z;
        final double vx, vy, vz;
        final double floorY;
        final float radius;
        final BlockState rock;
        final int life;
        final boolean visualOnly;
        final int color;
        int age;

        Meteor(ServerLevel level, double x, double y, double z, double vx, double vy, double vz,
               double floorY, float radius, BlockState rock, int life, boolean visualOnly, int color) {
            this.level = level;
            this.x = x;
            this.y = y;
            this.z = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.floorY = floorY;
            this.radius = radius;
            this.rock = rock;
            this.life = life;
            this.visualOnly = visualOnly;
            this.color = color;
        }
    }

    public static void reset() {
        METEORS.clear();
        counter = 0;
    }

    /** Called every server tick from {@link IncursionTickHandler}. */
    public static void tick(MinecraftServer server) {
        counter++;
        tickMeteors(server);

        IncursionWorldState ws = IncursionWorldState.get(server.overworld());
        IncursionPhase phase = ws.getPhase();
        int mood = ws.getSkyMood();
        double weight = gravityWeight(mood, phase);

        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            applyGravity(sp, weight);
        }
        if (mood <= 0 || mood > 3 || phase == IncursionPhase.DORMANT || phase == IncursionPhase.VICTORY) {
            return;
        }
        boolean destructivePhase = phase == IncursionPhase.INCURSION_ACTIVE
            || phase == IncursionPhase.CLASH || phase == IncursionPhase.MEGAWAR;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            ServerLevel level = sp.level();
            // Terrain destruction only in the Overworld during active apocalyptic phases; during the
            // prologue / recruiting phase and inside the Convergence Rift arena impacts stay visual-only.
            boolean terrain = destructivePhase && level == server.overworld();
            int id = sp.getId();

            // Rift lightning / blood-storm strikes.
            int arcPeriod = mood == 3 ? 50 : 85;
            if ((mood == 2 || mood == 3) && Math.floorMod(counter + id, arcPeriod) == 0) {
                riftArc(level, sp, mood);
            }

            // Meteor showers.
            int meteorPeriod = mood == 1 ? 150 : (mood == 2 ? 110 : 70);
            if (Math.floorMod(counter + id * 7, meteorPeriod) == 0 && METEORS.size() < MAX_METEORS) {
                spawnMeteor(level, sp, mood, terrain);
            }

            // Lifted debris / structural collapse in the Overworld during apocalyptic moods.
            if (terrain && (mood == 1 || mood == 3)) {
                int liftPeriod = mood == 3 ? 55 : 95;
                if (Math.floorMod(counter + id * 3, liftPeriod) == 0) {
                    lift(level, sp, mood);
                }
            }

            // Periodic sky flash pulses during the Blood Storm.
            if (mood == 3 && Math.floorMod(counter + id, 70) == 0) {
                ServerPlayNetworking.send(sp, new IncursionPackets.AtmospherePayload(mood, 1.0f, 6));
            }
        }
    }

    // =====================================================================
    // Gravity (ported from fr.doomsday.world.Gravity)
    // =====================================================================

    private static double gravityWeight(int mood, IncursionPhase phase) {
        if (phase == IncursionPhase.DORMANT || phase == IncursionPhase.VICTORY) {
            return 1.0;
        }
        return switch (mood) {
            case 1 -> 0.94;
            case 2 -> 0.88;
            case 3 -> 0.80;
            default -> 1.0;
        };
    }

    private static void applyGravity(ServerPlayer player, double weight) {
        double modifier = Math.round((weight - 1.0) * 40.0) / 40.0;
        setAttribute(player, Attributes.GRAVITY, modifier);
        setAttribute(player, Attributes.FALL_DAMAGE_MULTIPLIER, modifier);
    }

    private static void setAttribute(ServerPlayer player, Holder<Attribute> attribute, double amount) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier existing = instance.getModifier(GRAVITY_ID);
        if (amount == 0.0) {
            if (existing != null) {
                instance.removeModifier(GRAVITY_ID);
            }
        } else if (existing == null || existing.amount() != amount) {
            instance.addOrUpdateTransientModifier(
                new AttributeModifier(GRAVITY_ID, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            );
        }
    }

    // =====================================================================
    // Meteor showers (ported from fr.doomsday.world.Debris + Shard)
    // =====================================================================

    private static void spawnMeteor(ServerLevel level, ServerPlayer center, int mood, boolean terrain) {
        RandomSource random = level.getRandom();
        double angle = random.nextDouble() * Math.PI * 2.0;
        double distance = (terrain ? 22.0 : 14.0) + random.nextDouble() * (terrain ? 42.0 : 24.0);
        int tx = (int) Math.floor(center.getX() + distance * Math.cos(angle));
        int tz = (int) Math.floor(center.getZ() + distance * Math.sin(angle));
        if (terrain && !level.isPositionEntityTicking(new BlockPos(tx, center.blockPosition().getY(), tz))) {
            return;
        }
        if (!level.hasChunk(tx >> 4, tz >> 4)) {
            return;
        }
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
        double height = terrain ? 86.0 + random.nextDouble() * 24.0 : 42.0 + random.nextDouble() * 16.0;
        int life = terrain ? 44 + random.nextInt(16) : 32 + random.nextInt(12);
        double sx = tx + 0.5 + (random.nextDouble() - 0.5) * 14.0;
        double sz = tz + 0.5 + (random.nextDouble() - 0.5) * 14.0;
        double sy = surface + height;
        double vx = (tx + 0.5 - sx) / life;
        double vy = -(height + 2.0) / life;
        double vz = (tz + 0.5 - sz) / life;

        float radius;
        if (terrain) {
            radius = mood == 3 ? 1.8f + random.nextFloat() * 1.4f : 1.1f + random.nextFloat() * 1.1f;
        } else {
            radius = 0.8f + random.nextFloat() * 0.7f;
        }
        BlockState rock;
        int roll = random.nextInt(5);
        rock = (mood == 2 && random.nextBoolean())
            ? (random.nextBoolean() ? Blocks.END_STONE : Blocks.CALCITE).defaultBlockState()
            : switch (roll) {
                case 0, 1 -> Blocks.MAGMA_BLOCK.defaultBlockState();
                case 2 -> Blocks.BLACKSTONE.defaultBlockState();
                case 3 -> Blocks.NETHERRACK.defaultBlockState();
                default -> Blocks.OBSIDIAN.defaultBlockState();
            };
        int color = mood == 2 ? 0x58D8FF : (mood == 3 ? 0xFF2B3C : 0xFF6A2B);
        METEORS.add(new Meteor(level, sx, sy, sz, vx, vy, vz, surface, radius, rock, life, !terrain, color));

        // Telegraph the incoming fireball with a client-side meteor-streak VFX at the impact site.
        IncursionPackets.VfxBurstPayload streak = new IncursionPackets.VfxBurstPayload(
            5, tx + 0.5f, surface + 1.0f, tz + 0.5f, 0f,
            Math.max(2.5f, radius * 2.4f), color, 22
        );
        for (ServerPlayer sp : level.players()) {
            ServerPlayNetworking.send(sp, streak);
        }
    }

    private static void tickMeteors(MinecraftServer server) {
        if (METEORS.isEmpty()) {
            return;
        }
        Iterator<Meteor> it = METEORS.iterator();
        while (it.hasNext()) {
            Meteor m = it.next();
            if (m.level == null || !server.getAllLevels().iterator().hasNext()) {
                it.remove();
                continue;
            }
            m.age++;
            m.x += m.vx;
            m.y += m.vy;
            m.z += m.vz;
            boolean arrived = m.y <= m.floorY || m.age >= m.life;
            if (arrived) {
                impact(m);
                it.remove();
                continue;
            }
            if (m.age % 1 == 0) {
                m.level.sendParticles(ParticleTypes.FLAME, true, true, m.x, m.y, m.z, 4, 0.35, 0.35, 0.35, 0.02);
            }
            if (m.age % 3 == 0) {
                m.level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true,
                    m.x - m.vx * 2.0, m.y - m.vy * 2.0, m.z - m.vz * 2.0, 1, 0.3, 0.3, 0.3, 0.005);
            }
        }
    }

    private static void impact(Meteor m) {
        ServerLevel level = m.level;
        double ix = m.x;
        double iy = m.floorY;
        double iz = m.z;
        if (!m.visualOnly) {
            crater(level, ix, iy, iz, m.radius, m.rock);
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, ix, iy + 1.0, iz, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(ParticleTypes.LAVA, true, true, ix, iy + 0.5, iz, 14, 1.4, 0.6, 1.4, 0.2);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, true, true, ix, iy + 1.0, iz, 12, 1.8, 0.9, 1.8, 0.05);
        level.playSound(null, ix, iy, iz, SoundEvents.GENERIC_EXPLODE, SoundSource.AMBIENT,
            5.0f, 0.55f + 0.3f * level.getRandom().nextFloat());

        IncursionPackets.VfxBurstPayload shock = new IncursionPackets.VfxBurstPayload(
            0, (float) ix, (float) iy + 0.4f, (float) iz, 0f,
            Math.max(3.5f, m.radius * 3.0f), m.color, 20
        );
        IncursionPackets.VfxBurstPayload vortex = new IncursionPackets.VfxBurstPayload(
            4, (float) ix, (float) iy + 0.8f, (float) iz, 0f,
            Math.max(2.0f, m.radius * 1.6f), m.color, 26
        );
        for (ServerPlayer sp : level.players()) {
            double dist = sp.distanceToSqr(ix, sp.getY(), iz);
            if (dist > 64.0 * 64.0) {
                continue;
            }
            ServerPlayNetworking.send(sp, shock);
            if (m.radius >= 2.0f && dist < 36.0 * 36.0) {
                ServerPlayNetworking.send(sp, vortex);
            }
            if (dist < 20.0 * 20.0) {
                double closeness = 1.0 - Math.sqrt(dist) / 20.0;
                ServerPlayNetworking.send(sp, new IncursionPackets.ScreenShakePayload(
                    (float) (0.35 + 0.6 * closeness), 12, (float) (2.0 + 4.0 * closeness)));
            }
            if (!sp.isSpectator() && !sp.getAbilities().flying && dist < 14.0 * 14.0) {
                Vec3 push = sp.position().subtract(ix, sp.getY(), iz);
                double len = push.horizontalDistance();
                if (len > 1e-4) {
                    double f = (14.0 - len) / 14.0 * 0.7;
                    sp.push(push.x / len * f, 0.18 * f, push.z / len * f);
                    sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
                }
            }
        }
    }

    // =====================================================================
    // Lifted debris (ported from Havoc.tear + Debris.lift)
    // =====================================================================

    private static void lift(ServerLevel level, ServerPlayer center, int mood) {
        RandomSource random = level.getRandom();
        double angle = random.nextDouble() * Math.PI * 2.0;
        double distance = 9.0 + random.nextDouble() * 26.0;
        int x = (int) Math.floor(center.getX() + distance * Math.cos(angle));
        int z = (int) Math.floor(center.getZ() + distance * Math.sin(angle));
        if (!level.isPositionEntityTicking(new BlockPos(x, center.blockPosition().getY(), z))) {
            return;
        }
        double radius = 1.4 + random.nextDouble() * 1.0;
        List<BlockState> pieces = tear(level, x, z, radius);
        if (pieces.isEmpty()) {
            return;
        }
        int spawned = 0;
        for (BlockState state : pieces) {
            if (spawned >= 14) {
                break;
            }
            spawned++;
            BlockPos at = findSpawnPos(level, x, z);
            if (at == null) {
                continue;
            }
            FallingBlockEntity falling = FallingBlockEntity.fall(level, at, state);
            falling.disableDrop();
            falling.setDeltaMovement(
                (random.nextDouble() - 0.5) * 0.16,
                0.42 + random.nextDouble() * 0.5,
                (random.nextDouble() - 0.5) * 0.16
            );
            level.addFreshEntity(falling);
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, pieces.getFirst()),
            true, true, x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 0.5, z + 0.5,
            26, radius * 0.7, 0.4, radius * 0.7, 0.12);
        int color = mood == 3 ? 0xFF2B5C : 0xC040FF;
        IncursionPackets.VfxBurstPayload burst = new IncursionPackets.VfxBurstPayload(
            3, x + 0.5f, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 0.4f, z + 0.5f,
            0f, (float) (radius * 2.2f), color, 22
        );
        for (ServerPlayer sp : level.players()) {
            ServerPlayNetworking.send(sp, burst);
        }
    }

    private static BlockPos findSpawnPos(ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1;
        return new BlockPos(x, y, z);
    }

    /** Removes a rough sphere of terrain around the surface column, returning the torn blocks. */
    private static List<BlockState> tear(ServerLevel level, int x, int z, double radius) {
        List<BlockState> pieces = new ArrayList<>();
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        int r = (int) Math.ceil(radius);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -r - 1; dy <= r; dy++) {
                    if (dx * dx + dz * dz + dy * dy * 1.4 > radius * radius + 0.3) {
                        continue;
                    }
                    BlockPos pos = new BlockPos(x + dx, surface + dy, z + dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity()
                        || isUnbreakable(level, pos, state)) {
                        continue;
                    }
                    if (level.setBlock(pos, Blocks.AIR.defaultBlockState(), 818)) {
                        if (!state.canBeReplaced()) {
                            pieces.add(state);
                        }
                    }
                }
            }
        }
        return pieces;
    }

    // =====================================================================
    // Cratering (ported from Havoc.crater)
    // =====================================================================

    private static void crater(ServerLevel level, double cx, double cy, double cz, double radius, BlockState rock) {
        RandomSource random = level.getRandom();
        int ox = (int) Math.floor(cx);
        int oz = (int) Math.floor(cz);
        int reach = (int) Math.ceil(radius + 2.0);
        int baseY = (int) Math.floor(cy);
        for (int dz = -reach; dz <= reach; dz++) {
            for (int dx = -reach; dx <= reach; dx++) {
                double dist = Math.hypot(dx, dz);
                if (dist > radius + 1.8) {
                    continue;
                }
                int x = ox + dx;
                int z = oz + dz;
                if (!level.hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                // Keep the crater anchored to the impact altitude so floating trees/structures do not
                // shift the scar up into the sky.
                if (surface > baseY + 6) {
                    surface = Math.min(surface, baseY + 6);
                }
                double jitter = dist + (random.nextDouble() - 0.5) * 0.4;
                if (jitter < radius) {
                    int depth = (int) Math.round(radius * 0.66 * Math.sqrt(Math.max(0.0, 1.0 - (dist * dist) / (radius * radius))));
                    int bottom = surface - depth;
                    for (int y = surface; y > bottom; y--) {
                        BlockPos pos = new BlockPos(x, y, z);
                        BlockState state = level.getBlockState(pos);
                        if (state.isAir() || isUnbreakable(level, pos, state)) {
                            continue;
                        }
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 818);
                    }
                    BlockPos floorPos = new BlockPos(x, bottom, z);
                    BlockState floorState = level.getBlockState(floorPos);
                    if (!floorState.isAir() && !isUnbreakable(level, floorPos, floorState)) {
                        boolean lava = radius > 4.2 && dist < radius * 0.42;
                        double roll = random.nextDouble();
                        Block floorBlock;
                        if (lava) {
                            floorBlock = Blocks.LAVA;
                        } else if (roll < 0.34) {
                            floorBlock = Blocks.MAGMA_BLOCK;
                        } else if (roll < 0.64) {
                            floorBlock = Blocks.BLACKSTONE;
                        } else if (roll < 0.78) {
                            floorBlock = Blocks.NETHERRACK;
                        } else if (roll < 0.86) {
                            floorBlock = Blocks.OBSIDIAN;
                        } else {
                            floorBlock = rock != null && roll > 0.93 ? rock.getBlock() : Blocks.COBBLED_DEEPSLATE;
                        }
                        level.setBlock(floorPos, floorBlock.defaultBlockState(), 818);
                    }
                    // Occasional fires in the crater bowl.
                    if (dist > radius * 0.5 && random.nextDouble() < 0.06) {
                        BlockPos firePos = new BlockPos(x, bottom + 1, z);
                        if (level.isEmptyBlock(firePos) && BaseFireBlock.canBePlacedAt(level, firePos, Direction.UP)) {
                            level.setBlock(firePos, Blocks.FIRE.defaultBlockState(), 3);
                        }
                    }
                } else {
                    // Scorched rim around the crater lip.
                    double roll = random.nextDouble();
                    if (roll < 0.35) {
                        BlockPos rimPos = new BlockPos(x, surface, z);
                        BlockState rim = level.getBlockState(rimPos);
                        if (!rim.isAir() && rim.getFluidState().isEmpty() && !isUnbreakable(level, rimPos, rim)) {
                            Block rimBlock = roll < 0.1 ? Blocks.BLACKSTONE
                                : (roll < 0.22 ? Blocks.MAGMA_BLOCK : Blocks.COBBLED_DEEPSLATE);
                            level.setBlock(rimPos, rimBlock.defaultBlockState(), 818);
                            if (roll < 0.08 && level.isEmptyBlock(rimPos.above())
                                && BaseFireBlock.canBePlacedAt(level, rimPos.above(), Direction.UP)) {
                                level.setBlock(rimPos.above(), Blocks.FIRE.defaultBlockState(), 3);
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean isUnbreakable(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.hasBlockEntity()) {
            return true;
        }
        if (state.is(Blocks.BEDROCK) || state.is(Blocks.BARRIER) || state.is(Blocks.COMMAND_BLOCK)
            || state.is(Blocks.CHAIN_COMMAND_BLOCK) || state.is(Blocks.REPEATING_COMMAND_BLOCK)
            || state.is(Blocks.STRUCTURE_BLOCK) || state.is(Blocks.JIGSAW) || state.is(Blocks.END_PORTAL_FRAME)
            || state.is(Blocks.END_PORTAL) || state.is(Blocks.NETHER_PORTAL)) {
            return true;
        }
        return state.getDestroySpeed(level, pos) < 0.0f;
    }

    // =====================================================================
    // Rift lightning (ported from Omen.strike)
    // =====================================================================

    private static void riftArc(ServerLevel level, ServerPlayer center, int mood) {
        RandomSource random = level.getRandom();
        for (int attempt = 0; attempt < 6; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = 12.0 + random.nextDouble() * 24.0;
            int x = (int) Math.floor(center.getX() + distance * Math.cos(angle));
            int z = (int) Math.floor(center.getZ() + distance * Math.sin(angle));
            if (!level.hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            EntityType<?> lightningType = BuiltInRegistries.ENTITY_TYPE.getValue(
                Identifier.withDefaultNamespace("lightning_bolt"));
            if (lightningType != null) {
                Entity created = lightningType.create(level, EntitySpawnReason.EVENT);
                if (created instanceof LightningBolt bolt) {
                    bolt.setVisualOnly(true);
                    bolt.snapTo(x + 0.5, y, z + 0.5);
                    level.addFreshEntity(bolt);
                }
            }
            int color = mood == 2 ? 0x38E8FF : 0xFF2B5C;
            IncursionPackets.VfxBurstPayload boltVfx = new IncursionPackets.VfxBurstPayload(
                6, x + 0.5f, y, z + 0.5f, (float) (angle * 57.2958), 13.0f, color, 14
            );
            IncursionPackets.VfxBurstPayload ringVfx = new IncursionPackets.VfxBurstPayload(
                0, x + 0.5f, y + 0.3f, z + 0.5f, 0f, 4.0f, color, 16
            );
            for (ServerPlayer sp : level.players()) {
                if (sp.distanceToSqr(x + 0.5, sp.getY(), z + 0.5) < 70.0 * 70.0) {
                    ServerPlayNetworking.send(sp, boltVfx);
                    ServerPlayNetworking.send(sp, ringVfx);
                }
            }
            return;
        }
    }
}

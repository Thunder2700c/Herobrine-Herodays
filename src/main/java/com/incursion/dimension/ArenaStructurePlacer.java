package com.incursion.dimension;

import com.incursion.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Generates the colliding Convergence Rift Arena inside the Fantasy runtime dimension:
 * west half mirrors fractured Overworld stone/moss/grass ruins; east half mirrors
 * Earth-B obsidian, deepslate, prismarine, and crimson-cyan rift architecture.
 */
public final class ArenaStructurePlacer {
    public static final int ARENA_RADIUS = 38;
    public static final int ARENA_Y = 80;

    private ArenaStructurePlacer() {
    }

    public static void ensureArenaBuilt(ServerLevel level) {
        BlockPos center = new BlockPos(0, ARENA_Y, 0);
        if (level.getBlockState(center).is(ModRegistry.INCURSION_ANCHOR)) {
            return;
        }
        BlockState stone = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState mossy = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState deepslate = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState basalt = Blocks.POLISHED_BASALT.defaultBlockState();
        BlockState obsidian = Blocks.CRYING_OBSIDIAN.defaultBlockState();
        BlockState cyan = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState crimson = Blocks.NETHERRACK.defaultBlockState();
        BlockState magma = Blocks.MAGMA_BLOCK.defaultBlockState();

        for (int dx = -ARENA_RADIUS; dx <= ARENA_RADIUS; dx++) {
            for (int dz = -ARENA_RADIUS; dz <= ARENA_RADIUS; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > ARENA_RADIUS) {
                    continue;
                }
                int hash = Math.abs(dx * 31 + dz * 17);
                boolean earthBSide = dx > (int) Math.sin(dz * 0.12) * 3;
                BlockState top;
                BlockState under;
                if (Math.abs(dist - 10.0) < 1.2 || Math.abs(dist - 24.0) < 1.0) {
                    top = earthBSide ? obsidian : Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
                    under = deepslate;
                } else if (dist < 4.5) {
                    top = hash % 3 == 0 ? cyan : obsidian;
                    under = basalt;
                } else if (!earthBSide) {
                    top = hash % 7 == 0 ? grass : (hash % 3 == 0 ? mossy : stone);
                    under = Blocks.COBBLESTONE.defaultBlockState();
                } else {
                    top = hash % 9 == 0 ? magma : (hash % 6 == 0 ? crimson : deepslate);
                    under = basalt;
                }
                // Jagged outer sky-island underside
                int depth = dist > ARENA_RADIUS - 5 ? 2 : (3 + (hash % 3));
                level.setBlock(new BlockPos(dx, ARENA_Y, dz), top, Block.UPDATE_CLIENTS);
                for (int y = 1; y <= depth; y++) {
                    level.setBlock(new BlockPos(dx, ARENA_Y - y, dz), under, Block.UPDATE_CLIENTS);
                }
                // Rim lanterns for readability in the purple rift sky
                if (dist > ARENA_RADIUS - 1.2 && hash % 5 == 0) {
                    level.setBlock(new BlockPos(dx, ARENA_Y + 1, dz), earthBSide ? Blocks.AMETHYST_CLUSTER.defaultBlockState() : cyan, Block.UPDATE_CLIENTS);
                }
            }
        }

        // Central Reality Stabilizer plinth
        level.setBlock(center, ModRegistry.INCURSION_ANCHOR.defaultBlockState(), Block.UPDATE_ALL);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx != 0 || dz != 0) {
                    level.setBlock(new BlockPos(dx, ARENA_Y, dz), Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }

        // 8 perimeter portal pillars for Act IV wave spawns
        for (int i = 0; i < 8; i++) {
            double ang = (Math.PI * 2.0 * i) / 8.0;
            int px = (int) Math.round(Math.cos(ang) * 29.0);
            int pz = (int) Math.round(Math.sin(ang) * 29.0);
            for (int y = 1; y <= 6; y++) {
                level.setBlock(new BlockPos(px, ARENA_Y + y, pz), (i % 2 == 0 ? obsidian : basalt), Block.UPDATE_CLIENTS);
            }
            level.setBlock(new BlockPos(px, ARENA_Y + 7, pz), cyan, Block.UPDATE_CLIENTS);
        }

        // Low cover ruin walls for ranged hero spacing
        buildCoverPillar(level, -14, -10, mossy, stone);
        buildCoverPillar(level, -14, 10, mossy, stone);
        buildCoverPillar(level, 14, -10, deepslate, obsidian);
        buildCoverPillar(level, 14, 10, deepslate, obsidian);
    }

    private static void buildCoverPillar(ServerLevel level, int cx, int cz, BlockState body, BlockState trim) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int y = 1; y <= 3; y++) {
                level.setBlock(new BlockPos(cx + dx, ARENA_Y + y, cz), y == 3 ? trim : body, Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Places the towering Overworld Incursion Rift Anchor shrine near anchorPos without excessive griefing. */
    public static void buildOverworldAnchorShrine(ServerLevel overworld, BlockPos anchorPos) {
        BlockState obs = Blocks.CRYING_OBSIDIAN.defaultBlockState();
        BlockState deepslate = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState lantern = Blocks.SEA_LANTERN.defaultBlockState();

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (Math.abs(dx) + Math.abs(dz) <= 4) {
                    overworld.setBlock(anchorPos.offset(dx, -1, dz), deepslate, Block.UPDATE_ALL);
                    for (int y = 0; y <= 4; y++) {
                        overworld.setBlock(anchorPos.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        // Towering corner obelisks
        int[][] corners = {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}};
        for (int[] c : corners) {
            for (int y = 0; y <= 6; y++) {
                overworld.setBlock(anchorPos.offset(c[0], y, c[1]), y == 6 ? lantern : obs, Block.UPDATE_ALL);
            }
        }
        overworld.setBlock(anchorPos, ModRegistry.INCURSION_ANCHOR.defaultBlockState(), Block.UPDATE_ALL);
    }

    /** Places a distinct mini-dungeon landmark shrine for each Act II Earth-Prime hero. */
    public static void buildSignalSite(ServerLevel overworld, BlockPos sitePos, int heroIndex) {
        BlockState floor = switch (heroIndex) {
            case 0 -> Blocks.POLISHED_DIORITE.defaultBlockState();
            case 1 -> Blocks.RED_NETHER_BRICKS.defaultBlockState();
            case 2 -> Blocks.PURPUR_BLOCK.defaultBlockState();
            default -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        };
        BlockState accent = switch (heroIndex) {
            case 0 -> Blocks.LAPIS_BLOCK.defaultBlockState();
            case 1 -> Blocks.GOLD_BLOCK.defaultBlockState();
            case 2 -> Blocks.SEA_LANTERN.defaultBlockState();
            default -> Blocks.EMERALD_BLOCK.defaultBlockState();
        };
        BlockState wall = switch (heroIndex) {
            case 0 -> Blocks.STONE_BRICKS.defaultBlockState();
            case 1 -> Blocks.IRON_BLOCK.defaultBlockState();
            case 2 -> Blocks.PURPUR_PILLAR.defaultBlockState();
            default -> Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        };
        int r = 7;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d <= r + 0.2) {
                    overworld.setBlock(sitePos.offset(dx, -1, dz), ((Math.abs(dx) + Math.abs(dz)) % 4 == 0 ? accent : floor), Block.UPDATE_ALL);
                    for (int y = 0; y <= 6; y++) {
                        overworld.setBlock(sitePos.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                    // Battlement walls / sunken arena rim
                    if (d >= r - 1.0 && Math.abs(dx) > 2 && Math.abs(dz) > 2) {
                        int h = (heroIndex == 0 ? 3 : 2);
                        for (int y = 0; y < h; y++) {
                            overworld.setBlock(sitePos.offset(dx, y, dz), wall, Block.UPDATE_ALL);
                        }
                    }
                }
            }
        }
        // 4 dramatic landmark corner towers with glowing beacons/lanterns!
        int[][] corners = {{-5, -5}, {5, -5}, {-5, 5}, {5, 5}};
        for (int[] c : corners) {
            int th = heroIndex == 2 ? 7 : 5;
            for (int y = 0; y < th; y++) {
                if (heroIndex == 2 && y == 2) {
                    continue; // floating sanctum pillar!
                }
                overworld.setBlock(sitePos.offset(c[0], y, c[1]), y == th - 1 ? Blocks.SEA_LANTERN.defaultBlockState() : wall, Block.UPDATE_ALL);
            }
        }
        overworld.setBlock(sitePos.offset(0, 0, 0), accent, Block.UPDATE_ALL);
        if (heroIndex == 1) {
            // Apex MK: crashed reactor lab with glowing Arc Relay
            overworld.setBlock(sitePos.offset(0, 1, 0), ModRegistry.ARC_RELAY.defaultBlockState(), Block.UPDATE_ALL);
            overworld.setBlock(sitePos.offset(2, 0, 0), Blocks.SEA_LANTERN.defaultBlockState(), Block.UPDATE_ALL);
            overworld.setBlock(sitePos.offset(-2, 0, 0), Blocks.SEA_LANTERN.defaultBlockState(), Block.UPDATE_ALL);
        } else if (heroIndex == 2) {
            // Astral Warden: floating sanctum + 3 Stasis Lock crystal blocks to shatter
            overworld.setBlock(sitePos.offset(0, 1, 0), Blocks.BEACON.defaultBlockState(), Block.UPDATE_ALL);
            overworld.setBlock(sitePos.offset(3, 1, 0), ModRegistry.STASIS_LOCK.defaultBlockState(), Block.UPDATE_ALL);
            overworld.setBlock(sitePos.offset(-2, 1, 3), ModRegistry.STASIS_LOCK.defaultBlockState(), Block.UPDATE_ALL);
            overworld.setBlock(sitePos.offset(-2, 1, -3), ModRegistry.STASIS_LOCK.defaultBlockState(), Block.UPDATE_ALL);
        } else {
            overworld.setBlock(sitePos.offset(0, 1, 0), Blocks.BEACON.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Dynamic Adventure World: fractured crying-obsidian Rift Outpost with loot chest along hero routes! */
    public static void buildRiftOutpost(ServerLevel overworld, BlockPos pos) {
        BlockState obs = Blocks.CRYING_OBSIDIAN.defaultBlockState();
        BlockState magma = Blocks.MAGMA_BLOCK.defaultBlockState();
        BlockState ds = Blocks.DEEPSLATE_TILES.defaultBlockState();

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d <= 3.3) {
                    BlockState ground = (dx == 0 || dz == 0) ? magma : ((Math.abs(dx) + Math.abs(dz)) % 2 == 0 ? obs : ds);
                    overworld.setBlock(pos.offset(dx, -1, dz), ground, Block.UPDATE_ALL);
                    for (int y = 0; y <= 4; y++) {
                        overworld.setBlock(pos.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        // Jagged obsidian spikes framing the outpost
        int[][] spikes = {{-3, -2}, {3, 2}, {-2, 3}};
        for (int[] s : spikes) {
            for (int y = 0; y <= 3; y++) {
                overworld.setBlock(pos.offset(s[0], y, s[1]), y == 3 ? Blocks.SOUL_LANTERN.defaultBlockState() : obs, Block.UPDATE_ALL);
            }
        }
        // Reward chest inside outpost
        BlockPos chestPos = pos.offset(0, 0, 0);
        overworld.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        if (overworld.getBlockEntity(chestPos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
            chest.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE, 3));
            chest.setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.REDSTONE, 6));
            chest.setItem(2, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW, 16));
            chest.setItem(3, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COOKED_BEEF, 8));
            chest.setItem(4, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 2));
        }
    }

    /** Places a clean, dramatic ruined combat plaza for the opening Full-Netherite Herobrine cutscene. */
    public static void buildPrologueShrine(ServerLevel overworld, BlockPos center) {
        BlockState stone = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState deepslate = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState obs = Blocks.CRYING_OBSIDIAN.defaultBlockState();
        BlockState lantern = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState cracked = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();

        int r = 14;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > r + 0.3) {
                    continue;
                }
                int h = Math.abs(dx * 19 + dz * 29);
                BlockState floor;
                if (Math.abs(dist - 12.0) < 1.1 || Math.abs(dist - 5.5) < 0.7) {
                    floor = obs;
                } else if (dist < 2.2) {
                    floor = h % 2 == 0 ? lantern : deepslate;
                } else {
                    floor = h % 5 == 0 ? cracked : (h % 3 == 0 ? deepslate : stone);
                }
                overworld.setBlock(center.offset(dx, -1, dz), floor, Block.UPDATE_ALL);
                overworld.setBlock(center.offset(dx, -2, dz), deepslate, Block.UPDATE_CLIENTS);
                for (int y = 0; y <= 10; y++) {
                    BlockPos p = center.offset(dx, y, dz);
                    if (!overworld.getBlockState(p).isAir()) {
                        overworld.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        // 4 outer ruined monolith pillars framing cinematic sightlines
        int[][] pillars = {{-10, -8}, {10, -8}, {-10, 8}, {10, 8}};
        for (int i = 0; i < pillars.length; i++) {
            int px = pillars[i][0];
            int pz = pillars[i][1];
            int ph = (i % 2 == 0) ? 5 : 4;
            for (int y = 0; y <= ph; y++) {
                overworld.setBlock(center.offset(px, y, pz), y == ph ? lantern : obs, Block.UPDATE_ALL);
            }
        }
    }
}

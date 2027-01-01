package com.incursion.dimension;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import xyz.nucleoid.fantasy.util.VoidChunkGenerator;

/**
 * Custom Java ChunkGenerator for the Convergence Rift / Battleworld dimension.
 * Leaves the central fighting arena clear (R < 46) for ArenaStructurePlacer,
 * while painting drifting fractured sky-islands and monolith spires across the horizon:
 * west = fractured Overworld stone/moss/grass; east = colliding Earth-B/Doom deepslate/obsidian/magma.
 */
public class BattleworldChunkGenerator extends VoidChunkGenerator {
    public static final MapCodec<BattleworldChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(
            Biome.CODEC.fieldOf("biome").forGetter(BattleworldChunkGenerator::getBiome)
        ).apply(instance, BattleworldChunkGenerator::new)
    );

    public BattleworldChunkGenerator(Holder<Biome> biome) {
        super(biome);
    }

    public BattleworldChunkGenerator(MinecraftServer server) {
        super(server.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.THE_END));
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> buildTerrain(
        ChunkAccess chunk,
        Blender blender,
        RandomState randomState,
        StructureManager structureManager,
        WorldGenRegion region,
        Set<Holder<Biome>> biomeSet
    ) {
        ChunkPos pos = chunk.getPos();
        int cx = pos.x();
        int cz = pos.z();
        // Keep central arena clear (R < 48 blocks around 0,0)
        if (Math.abs(cx) <= 3 && Math.abs(cz) <= 3) {
            return CompletableFuture.completedFuture(chunk);
        }
        // Only generate on a bounded horizon ring to stay super fast and lightweight
        int distChunksSq = cx * cx + cz * cz;
        if (distChunksSq > 20 * 20) {
            return CompletableFuture.completedFuture(chunk);
        }

        // Deterministic island seed per chunk
        long seed = (cx * 341873128712L) ^ (cz * 132897987541L);
        int hash = Math.abs((int) (seed ^ (seed >>> 32)));
        boolean earthBSide = cx > (int) Math.round(Math.sin(cz * 0.45));

        int baseX = cx << 4;
        int baseZ = cz << 4;

        // Spawn a floating fractured island in ~24% of outer chunks
        if (hash % 100 < 24) {
            int centerY = 66 + (hash % 44);
            int radius = 4 + ((hash >>> 8) % 5);
            int icx = 5 + ((hash >>> 12) % 6);
            int icz = 5 + ((hash >>> 16) % 6);
            generateIsland(chunk, baseX, baseZ, icx, centerY, icz, radius, earthBSide, hash);
        }

        // Tall shattered monolith spires on select far chunks
        if (distChunksSq >= 6 * 6 && (hash % 97 == 0 || (Math.abs(cx) == 7 && Math.abs(cz) == 7))) {
            int spireY = 58 + (hash % 24);
            int height = 28 + (hash % 26);
            generateMonolith(chunk, baseX + 7, spireY, baseZ + 7, height, earthBSide);
        }

        return CompletableFuture.completedFuture(chunk);
    }

    private static void generateIsland(
        ChunkAccess chunk,
        int baseX,
        int baseZ,
        int icx,
        int topY,
        int icz,
        int radius,
        boolean earthBSide,
        int hash
    ) {
        BlockState top = earthBSide ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState altTop = earthBSide ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        BlockState body = earthBSide ? Blocks.POLISHED_BASALT.defaultBlockState() : Blocks.STONE.defaultBlockState();
        BlockState core = earthBSide ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
        BlockState glow = earthBSide ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.GLOWSTONE.defaultBlockState();

        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int dx = lx - icx;
                int dz = lz - icz;
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > radius) {
                    continue;
                }
                int thickness = Math.max(1, (int) Math.round((radius - d) * 1.45) + ((lx * 7 + lz * 13 + hash) & 1));
                mp.set(baseX + lx, topY, baseZ + lz);
                chunk.setBlockState(mp, ((lx + lz + hash) % 5 == 0) ? altTop : top);
                for (int dy = 1; dy <= thickness; dy++) {
                    mp.set(baseX + lx, topY - dy, baseZ + lz);
                    chunk.setBlockState(mp, (dy == thickness && ((lx * lz + hash) % 11 == 0)) ? glow : (dy % 3 == 0 ? core : body));
                }
            }
        }
        // Subtle ruin / spire accent on island crown
        mp.set(baseX + icx, topY + 1, baseZ + icz);
        chunk.setBlockState(mp, earthBSide ? Blocks.AMETHYST_CLUSTER.defaultBlockState() : Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState());
        mp.set(baseX + icx, topY + 2, baseZ + icz);
        chunk.setBlockState(mp, glow);
    }

    private static void generateMonolith(ChunkAccess chunk, int wx, int startY, int wz, int height, boolean earthBSide) {
        BlockState body = earthBSide ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
        BlockState trim = earthBSide ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        BlockState beacon = earthBSide ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.LANTERN.defaultBlockState();
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int y = 0; y < height; y++) {
            mp.set(wx, startY + y, wz);
            chunk.setBlockState(mp, (y % 6 == 0) ? trim : body);
        }
        mp.set(wx, startY + height, wz);
        chunk.setBlockState(mp, beacon);
    }
}

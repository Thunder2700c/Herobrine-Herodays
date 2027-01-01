package com.incursion.client.render;

import com.incursion.client.IncursionClientState;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Renders the Incursion sky planets inside Minecraft's real sky pass (RenderPearl pipeline, MC 26.4.1).
 *
 * Earlier builds submitted the planets through the world renderer ~108 blocks away, where distance fog,
 * render-distance culling and vanilla clouds completely hid them. Drawing them in {@code SkyRenderer.render}
 * with the vanilla CELESTIAL sky pipeline (same one used by the sun/moon) means they are depth-independent,
 * fog-free, always visible and rendered at full texture detail.
 *
 * Artwork lives at:
 *   assets/incursion/textures/environment/earth_prime_orb.png       (realistic Earth globe)
 *   assets/incursion/textures/environment/earth_collision_orb.png   (two colliding Earths)
 */
public final class CubePlanetSkyRenderer {
    private static final Identifier TEX_EARTH_PRIME =
        Identifier.fromNamespaceAndPath("incursion", "textures/environment/earth_prime_orb.png");
    private static final Identifier TEX_EARTH_COLLISION =
        Identifier.fromNamespaceAndPath("incursion", "textures/environment/earth_collision_orb.png");

    private static final float SKY_DISTANCE = 100.0f;

    private static volatile GpuBuffer quadBuffer;

    private CubePlanetSkyRenderer() {
    }

    /**
     * Called from {@code SkyRendererMixin} at the tail of {@code SkyRenderer.render}.
     */
    public static void renderSky(RenderPass pass, SkyRenderState state) {
        float blend = IncursionClientState.getSkyBlend();
        int mood = IncursionClientState.renderSkyMood;
        if (blend <= 0.01f || mood < 1 || mood > 3) {
            return;
        }
        if (state == null || (state.skybox != DimensionType.Skybox.OVERWORLD && state.skybox != DimensionType.Skybox.END) || state.hasSkyOccluder) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        GpuBuffer quad = ensureQuad();
        if (quad == null) {
            return;
        }
        TextureManager textureManager = mc.getTextureManager();
        float time = (float) ((mc.level.getGameTime() * 0.05) % 1_000_000.0);

        CompiledRenderPipeline pipeline = RenderSystem.getCompiledPipeline(
            RenderPipelines.sky(new RenderPipelines.SkyParameters(SkyRenderer.SkyElement.CELESTIAL)),
            pass.activeSubpass()
        );

        // ---- SOUTH SKY (+Z): the living Earth-Prime globe, rising over the horizon ----
        float drift = (float) Math.sin(time * 0.35f) * 1.8f;
        float bob = (float) Math.sin(time * 0.22f) * 1.2f;
        float spin = (float) Math.sin(time * 0.12f) * 4.0f;
        float earthSize = mood == 1 ? 25.0f : (mood == 2 ? 22.0f : 20.0f);
        float er = mood == 3 ? 1.0f : 1.0f;
        float eg = mood == 3 ? 0.52f : (mood == 2 ? 0.92f : 1.0f);
        float eb = mood == 3 ? 0.56f : (mood == 2 ? 1.0f : 1.0f);
        drawOrb(pass, pipeline, quad, textureManager, TEX_EARTH_PRIME,
            /*azimuth*/ 12.0f + drift, /*elevation*/ 26.0f + bob, earthSize, spin,
            er, eg, eb, blend);

        // ---- NORTH SKY (-Z): the iconic collision of two Earths tearing the sky open ----
        float collisionSize = mood == 3 ? 34.0f : (mood == 2 ? 30.0f : 28.0f);
        float cr = 1.0f;
        float cg = mood == 3 ? 0.62f : (mood == 2 ? 0.88f : 0.96f);
        float cb = mood == 3 ? 0.64f : 1.0f;
        drawOrb(pass, pipeline, quad, textureManager, TEX_EARTH_COLLISION,
            /*azimuth*/ -10.0f - drift * 0.6f, /*elevation*/ -(23.0f - bob * 0.8f), collisionSize,
            -(spin + time * 0.6f), cr, cg, cb, blend);

        // ---- EAST SKY: Earth-B counterpart (cool cyan-violet tint), prominent in Act II rift moods ----
        if (mood == 2 || mood == 3) {
            float ebSize = mood == 2 ? 17.0f : 13.0f;
            float tr = mood == 2 ? 0.68f : 1.0f;
            float tg = mood == 2 ? 0.88f : 0.40f;
            float tb = mood == 2 ? 1.0f : 0.44f;
            drawOrb(pass, pipeline, quad, textureManager, TEX_EARTH_PRIME,
                /*azimuth*/ 82.0f + drift * 1.4f, /*elevation*/ 36.0f - bob, ebSize, -spin * 1.6f,
                tr, tg, tb, blend * 0.95f);
        }
    }

    private static void drawOrb(RenderPass pass, CompiledRenderPipeline pipeline, GpuBuffer quad,
                                TextureManager textureManager, Identifier texture,
                                float azimuthDeg, float elevationDeg, float size, float spinDeg,
                                float r, float g, float b, float a) {
        if (a <= 0.01f) {
            return;
        }
        TextureHandle handle = textureManager.getTexture(texture);
        if (handle == null) {
            return;
        }
        GpuTextureView view = handle.textureView();
        GpuSampler sampler = handle.sampler();
        if (view == null || sampler == null) {
            return;
        }

        Matrix4f modelView = RenderSystem.getModelViewMatrixCopy();
        modelView.rotateY((float) Math.toRadians(azimuthDeg));
        // Positive rotateX moves the body toward +Z (south); negative toward -Z (north).
        modelView.rotateX((float) Math.toRadians(elevationDeg));
        modelView.translate(0.0f, SKY_DISTANCE, 0.0f);
        modelView.rotateY((float) Math.toRadians(spinDeg));
        modelView.scale(size, 1.0f, size);

        GpuBufferSlice transform = RenderSystem.getDynamicUniforms().writeTransform(modelView, new Vector4f(r, g, b, a));

        pass.pushDebugGroup(() -> "incursion_sky_planet");
        pass.setPipeline(pipeline);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transform);
        pass.setUniform("Sampler0", view, sampler);
        pass.setVertexBuffer(0, quad.slice());
        RenderSystem.AutoStorageIndexBuffer index = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        GpuBuffer indexBuffer = index.getBuffer(6);
        pass.setIndexBuffer(indexBuffer, index.type());
        pass.drawIndexed(6, 1, 0, 0, 0);
        pass.popDebugGroup();
    }

    private static GpuBuffer ensureQuad() {
        GpuBuffer existing = quadBuffer;
        if (existing != null && !existing.isClosed()) {
            return existing;
        }
        try {
            VertexFormat format = DefaultVertexFormat.POSITION_TEX;
            try (ByteBufferBuilder byteBuffer = ByteBufferBuilder.exactlySized(4 * format.getVertexSize())) {
                BufferBuilder builder = new BufferBuilder(byteBuffer, PrimitiveTopology.QUADS, format);
                builder.addVertex(-1.0f, 0.0f, -1.0f).setUv(0.0f, 1.0f);
                builder.addVertex(1.0f, 0.0f, -1.0f).setUv(1.0f, 1.0f);
                builder.addVertex(1.0f, 0.0f, 1.0f).setUv(1.0f, 0.0f);
                builder.addVertex(-1.0f, 0.0f, 1.0f).setUv(0.0f, 0.0f);
                try (MeshData mesh = builder.buildOrThrow()) {
                    existing = RenderSystem.getDevice().createBuffer(
                        () -> "incursion sky planet quad",
                        GpuBuffer.USAGE_VERTEX,
                        mesh.vertexBuffer()
                    );
                }
            }
            quadBuffer = existing;
            return existing;
        } catch (Throwable t) {
            com.incursion.IncursionMod.LOGGER.warn("Failed to create Incursion sky planet quad", t);
            return null;
        }
    }

    public static void close() {
        GpuBuffer existing = quadBuffer;
        quadBuffer = null;
        if (existing != null) {
            try {
                existing.close();
            } catch (Throwable ignored) {
            }
        }
    }
}

package com.incursion.client.render;

import com.incursion.IncursionMod;
import com.incursion.client.IncursionClientState;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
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

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * v1.5.0 Incursion sky renderer (Doomsday-proven RenderPearl pipeline, MC 26.4.1).
 *
 * Replaces the old single-quad CELESTIAL/OVERLAY renderer which (a) was oriented edge-on to the
 * camera, (b) never ran for the END skybox used by the Convergence Rift dimension (the flat maroon
 * vanilla End sky in the bug report), and (c) was tinted almost invisible red in Mood 3.
 *
 * This renderer builds a full spherical sky mesh of POSITION_TEX_COLOR quads (stride 24 bytes,
 * RGBA bytes, QUADS) and draws it inside SkyRenderer.render with the END_SKY pipeline
 * (core/position_tex_color, TRANSLUCENT blend, POSITION_TEX_COLOR) — the exact pipeline and vertex
 * layout used by Doomsday's sky. It draws:
 *   - an opaque mood-coloured space dome (deep indigo / cyan rift / blood storm / golden dawn),
 *   - thousands of twinkling procedural stars and painted nebula/aurora clouds,
 *   - the realistic Earth-Prime globe, the iconic colliding Earths and Earth-B as curved,
 *     camera-facing spheres using the 512x512 orb artwork,
 *   - mood FX: crimson horizon glow, cyan rift arcs, blood-storm lightning and flash pulses.
 *
 * Mesh and atlas GPU resources are built in SkyRenderer.prepare (before command submission) and
 * drawn at the end of SkyRenderer.render for BOTH Overworld and End skyboxes.
 */
public final class CubePlanetSkyRenderer {
    private static final Identifier TEX_EARTH_PRIME =
        Identifier.fromNamespaceAndPath("incursion", "textures/environment/earth_prime_orb.png");
    private static final Identifier TEX_EARTH_COLLISION =
        Identifier.fromNamespaceAndPath("incursion", "textures/environment/earth_collision_orb.png");
    /** Pre-baked 512x512 procedural sprite atlas (glow/star/ring/nebula/bolt/crescent/white), loaded through
     *  the vanilla TextureManager like every other vanilla texture. v1.5.1: previously uploaded at runtime
     *  via createTexture/writeToTexture, which broke under some Android OpenGL-ES translation layers. */
    private static final Identifier TEX_ATLAS =
        Identifier.fromNamespaceAndPath("incursion", "textures/environment/incursion_sky_atlas.png");

    private static final float RADIUS = 48.0f;
    private static final int ATLAS_W = 512;
    private static final int ATLAS_H = 512;
    private static final int VERTEX_BYTES = 24;
    private static final int QUAD_BYTES = VERTEX_BYTES * 4;
    private static final int MESH_CAPACITY = 1024 * 1024; // 1 MiB per mesh (plenty for < 4000 quads)

    // Procedural sprite atlas regions (x, y, w, h)
    private static final int[] SPR_GLOW = {0, 0, 256, 256};
    private static final int[] SPR_STAR = {256, 0, 96, 96};
    private static final int[] SPR_RING = {352, 0, 160, 160};
    private static final int[] SPR_WHITE = {256, 160, 64, 64};
    private static final int[] SPR_NEBULA = {0, 256, 256, 256};
    private static final int[] SPR_BOLT = {256, 256, 128, 128};
    private static final int[] SPR_CRESCENT = {384, 256, 128, 128};

    private static final class Mesh {
        final String label;
        ByteBuffer data = ByteBuffer.allocateDirect(MESH_CAPACITY).order(ByteOrder.nativeOrder());
        final GpuBuffer[] rings = new GpuBuffer[3];
        int turn = 0;
        int quads = 0;
        int lastTurn = 0;
        int lastQuads = 0;
        boolean everUploaded = false;

        Mesh(String label) {
            this.label = label;
        }

        void begin() {
            data.clear();
            quads = 0;
        }

        boolean hasRoom() {
            return data.remaining() >= QUAD_BYTES;
        }

        void putVertex(float x, float y, float z, float u, float v, int r, int g, int b, int a) {
            data.putFloat(x * RADIUS).putFloat(y * RADIUS).putFloat(-z * RADIUS);
            data.putFloat(u).putFloat(v);
            data.put((byte) r).put((byte) g).put((byte) b).put((byte) a);
        }

        void endQuad() {
            quads++;
        }

        void upload() {
            if (quads <= 0) {
                lastQuads = 0;
                return;
            }
            int bytes = data.position();
            data.flip();
            turn = (turn + 1) % rings.length;
            GpuBuffer buf = rings[turn];
            if (buf == null || buf.isClosed()) {
                buf = RenderSystem.getDevice().createBuffer(
                    () -> label,
                    GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                    MESH_CAPACITY
                );
                rings[turn] = buf;
            }
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buf.slice(0L, bytes), data);
            data.clear();
            lastTurn = turn;
            lastQuads = quads;
            everUploaded = true;
        }

        GpuBuffer currentBuffer() {
            return rings[lastTurn];
        }

        void close() {
            for (int i = 0; i < rings.length; i++) {
                if (rings[i] != null && !rings[i].isClosed()) {
                    try {
                        rings[i].close();
                    } catch (Throwable ignored) {
                    }
                }
                rings[i] = null;
            }
            lastQuads = 0;
            quads = 0;
        }
    }

    private static Mesh skyMesh;
    private static Mesh primeMesh;
    private static Mesh collisionMesh;

    private static GpuTextureView atlasView;
    private static GpuSampler atlasSampler;

    private static GpuTextureView primeView;
    private static GpuSampler primeSampler;
    private static GpuTextureView collisionView;
    private static GpuSampler collisionSampler;

    private static volatile boolean frameActive = false;
    /** Set when the custom sky GPU pipeline throws (e.g. unsupported translation layer); disables our sky
     *  and its vanilla-sky darkening so the player falls back to the normal vanilla sky instead of black. */
    private static volatile boolean failed = false;
    private static boolean failureLogged = false;
    private static volatile float frameTime = 0.0f;
    private static volatile float frameBlend = 0.0f;
    private static volatile int frameMood = 0;
    private static volatile float frameFlash = 0.0f;

    private CubePlanetSkyRenderer() {
    }

    // =====================================================================
    // Lifecycle
    // =====================================================================

    /** True while the custom sky renderer is healthy (not disabled by a GPU/pipeline failure). */
    public static boolean isHealthy() {
        return !failed;
    }

    private static void fail(String what, Throwable t) {
        failed = true;
        frameActive = false;
        if (!failureLogged) {
            failureLogged = true;
            IncursionMod.LOGGER.warn("Incursion sky {} failed - falling back to the vanilla sky on this renderer", what, t);
        }
    }

    /** Called from SkyRendererMixin at HEAD of SkyRenderer.prepare(SkyRenderState). */
    public static void prepare(SkyRenderState state) {
        if (failed) {
            frameActive = false;
            return;
        }
        try {
            frameActive = false;
            float blend = IncursionClientState.getSkyBlend();
            int mood = IncursionClientState.renderSkyMood;
            if (state == null || blend <= 0.01f || mood < 1 || mood > 4) {
                return;
            }
            if (state.skybox != DimensionType.Skybox.OVERWORLD && state.skybox != DimensionType.Skybox.END) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return;
            }
            ensureMeshes();
            if (skyMesh == null) {
                return;
            }

            float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            float time = (float) ((mc.level.getGameTime() % 240000L) + partial);
            float flash = IncursionClientState.flashTicks > 0
                ? Math.min(1.0f, IncursionClientState.flashTicks / 18.0f) : 0.0f;

            frameTime = time;
            frameBlend = blend;
            frameMood = mood;
            frameFlash = flash;

            // All textures (sky sprite atlas + planet orbs) are loaded through the vanilla TextureManager.
            TextureManager tm = mc.getTextureManager();
            TextureHandle atlasHandle = tm.getTexture(TEX_ATLAS);
            atlasView = atlasHandle != null ? atlasHandle.textureView() : null;
            atlasSampler = atlasHandle != null && atlasHandle.sampler() != null
                ? atlasHandle.sampler() : RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            if (atlasView == null) {
                return;
            }
            TextureHandle primeHandle = tm.getTexture(TEX_EARTH_PRIME);
            primeView = primeHandle != null ? primeHandle.textureView() : null;
            primeSampler = primeHandle != null && primeHandle.sampler() != null ? primeHandle.sampler() : atlasSampler;
            TextureHandle collHandle = tm.getTexture(TEX_EARTH_COLLISION);
            collisionView = collHandle != null ? collHandle.textureView() : null;
            collisionSampler = collHandle != null && collHandle.sampler() != null ? collHandle.sampler() : atlasSampler;

            buildSkyMesh(time, mood, blend, flash);
            buildPlanetMeshes(time, mood, blend);

            skyMesh.upload();
            primeMesh.upload();
            collisionMesh.upload();
            frameActive = skyMesh.lastQuads > 0;
        } catch (Throwable t) {
            fail("prepare", t);
        }
    }

    /** Called from SkyRendererMixin at RETURN of SkyRenderer.render (both End and Overworld paths). */
    public static void renderSky(RenderPass pass, SkyRenderState state) {
        if (!frameActive || state == null) {
            return;
        }
        try {
            if (skyMesh == null || skyMesh.lastQuads <= 0 || atlasView == null || atlasSampler == null) {
                return;
            }
            float blend = frameBlend;
            if (blend <= 0.01f) {
                return;
            }
            int maxQuads = skyMesh.lastQuads;
            if (primeMesh != null) {
                maxQuads = Math.max(maxQuads, primeMesh.lastQuads);
            }
            if (collisionMesh != null) {
                maxQuads = Math.max(maxQuads, collisionMesh.lastQuads);
            }
            Matrix4f modelView = RenderSystem.getModelViewMatrixCopy();
            GpuBufferSlice transform = RenderSystem.getDynamicUniforms()
                .writeTransform(modelView, new Vector4f(1.0f, 1.0f, 1.0f, 1.0f));
            CompiledRenderPipeline pipeline = RenderSystem.getCompiledPipeline(
                RenderPipelines.sky(new RenderPipelines.SkyParameters(SkyRenderer.SkyElement.END_SKY)),
                pass.activeSubpass()
            );
            // Fetch the shared sequential QUADS index buffer BEFORE binding our pipeline (same order as
            // Doomsday's CollisionRenderer.draw) so pipeline state is never disturbed by index upload.
            RenderSystem.AutoStorageIndexBuffer index = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
            GpuBuffer indexBuffer = index.getBuffer(maxQuads * 6);
            pass.pushDebugGroup(() -> "incursion_sky");
            pass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transform);

            drawMesh(pass, skyMesh, atlasView, atlasSampler, indexBuffer, index);
            if (primeMesh != null && primeMesh.lastQuads > 0 && primeView != null && primeSampler != null) {
                drawMesh(pass, primeMesh, primeView, primeSampler, indexBuffer, index);
            }
            if (collisionMesh != null && collisionMesh.lastQuads > 0 && collisionView != null && collisionSampler != null) {
                drawMesh(pass, collisionMesh, collisionView, collisionSampler, indexBuffer, index);
            }
            pass.popDebugGroup();
        } catch (Throwable t) {
            fail("draw", t);
        }
    }

    private static void drawMesh(RenderPass pass, Mesh mesh, GpuTextureView view, GpuSampler sampler,
                                 GpuBuffer indexBuffer, RenderSystem.AutoStorageIndexBuffer index) {
        if (mesh.lastQuads <= 0) {
            return;
        }
        GpuBuffer buffer = mesh.currentBuffer();
        if (buffer == null || buffer.isClosed() || view == null || sampler == null) {
            return;
        }
        int indices = mesh.lastQuads * 6;
        pass.setUniform("Sampler0", view, sampler);
        pass.setVertexBuffer(0, buffer.slice());
        pass.setIndexBuffer(indexBuffer, index.type());
        pass.drawIndexed(indices, 1, 0, 0, 0);
    }

    private static void ensureMeshes() {
        if (skyMesh == null || primeMesh == null || collisionMesh == null) {
            skyMesh = new Mesh("incursion sky dome mesh");
            primeMesh = new Mesh("incursion sky prime planet mesh");
            collisionMesh = new Mesh("incursion sky collision planet mesh");
        }
    }

    public static void close() {
        frameActive = false;
        failed = false;
        failureLogged = false;
        for (Mesh m : new Mesh[]{skyMesh, primeMesh, collisionMesh}) {
            if (m != null) {
                m.close();
            }
        }
        skyMesh = null;
        primeMesh = null;
        collisionMesh = null;
        // atlasView is owned by the vanilla TextureManager - never close it here.
        atlasView = null;
        atlasSampler = null;
        primeView = null;
        primeSampler = null;
        collisionView = null;
        collisionSampler = null;
    }

    // =====================================================================
    // Sky mesh construction
    // =====================================================================

    private static final double[] DOME_ROWS = {
        -90, -62, -38, -20, -8, -2, 1.5, 5, 9, 14, 20, 28, 38, 50, 64, 80, 90
    };
    private static final int DOME_SECTORS = 48;

    private static void buildSkyMesh(float time, int mood, float blend, float flash) {
        Mesh m = skyMesh;
        m.begin();
        buildDome(m, time, mood, blend, flash);
        if (mood != 4) {
            buildStars(m, time, mood, blend);
            buildNebula(m, time, mood, blend);
            buildMoodEffects(m, time, mood, blend, flash);
            buildPlanetHalos(m, time, mood, blend);
            buildAmbientMotes(m, time, mood, blend);
        } else {
            buildDawnClouds(m, time, blend);
        }
        // Global flash overlay: a huge soft warm glow near the zenith so explosions read across the sky.
        if (flash > 0.02f) {
            float fa = Math.min(0.55f, flash * 0.55f) * blend;
            drawSprite(m, deg(180), deg(70), deg(120), deg(120), 0.0f, SPR_GLOW, 255, 222, 210, fa);
        }
    }

    private static void buildDome(Mesh m, float time, int mood, float blend, float flash) {
        float[] zen, mid, hor, low;
        if (mood == 1) {
            zen = new float[]{0.018f, 0.024f, 0.062f};
            mid = new float[]{0.060f, 0.035f, 0.110f};
            hor = new float[]{0.300f, 0.060f, 0.155f};
            low = new float[]{0.110f, 0.022f, 0.060f};
        } else if (mood == 2) {
            zen = new float[]{0.014f, 0.030f, 0.080f};
            mid = new float[]{0.035f, 0.090f, 0.230f};
            hor = new float[]{0.200f, 0.250f, 0.520f};
            low = new float[]{0.110f, 0.090f, 0.300f};
        } else if (mood == 3) {
            zen = new float[]{0.045f, 0.010f, 0.022f};
            mid = new float[]{0.150f, 0.022f, 0.045f};
            hor = new float[]{0.560f, 0.090f, 0.140f};
            low = new float[]{0.230f, 0.035f, 0.100f};
        } else {
            zen = new float[]{0.200f, 0.380f, 0.760f};
            mid = new float[]{0.600f, 0.560f, 0.700f};
            hor = new float[]{1.000f, 0.640f, 0.360f};
            low = new float[]{0.520f, 0.330f, 0.280f};
        }
        for (int i = 0; i + 1 < DOME_ROWS.length; i++) {
            for (int j = 0; j < DOME_SECTORS; j++) {
                if (!m.hasRoom()) {
                    return;
                }
                for (int k = 0; k < 4; k++) {
                    double az = (Math.PI * 2.0) * (j + ((k == 1 || k == 2) ? 1 : 0)) / DOME_SECTORS;
                    double el = DOME_ROWS[k >= 2 ? i + 1 : i];
                    float[] c = domeColor(el, az, time, mood, zen, mid, hor, low, flash);
                    float a = blend;
                    putDir(m, az, el, whiteU(), whiteV(),
                        Math.round(c[0] * 255f), Math.round(c[1] * 255f), Math.round(c[2] * 255f), a);
                }
                m.endQuad();
            }
        }
    }

    private static float[] domeColor(double el, double az, float time, int mood,
                                     float[] zen, float[] mid, float[] hor, float[] low, float flash) {
        float r, g, b;
        if (el >= 0) {
            if (el < 28) {
                float t = (float) (el / 28.0);
                t = t * t * (3 - 2 * t);
                r = lerp(hor[0], mid[0], t);
                g = lerp(hor[1], mid[1], t);
                b = lerp(hor[2], mid[2], t);
            } else {
                float t = (float) ((el - 28) / 62.0);
                t = Math.min(1f, t);
                t = t * t * (3 - 2 * t);
                r = lerp(mid[0], zen[0], t);
                g = lerp(mid[1], zen[1], t);
                b = lerp(mid[2], zen[2], t);
            }
        } else {
            float t = (float) Math.min(1.0, -el / 26.0);
            r = lerp(hor[0] * 0.72f, low[0], t);
            g = lerp(hor[1] * 0.72f, low[1], t);
            b = lerp(hor[2] * 0.72f, low[2], t);
        }
        // Broad directional shading: subtle warm/red glow band near one side of horizon
        if (mood != 4) {
            double side = 0.5 + 0.5 * Math.cos(az - 2.6 + time * 0.0006);
            float band = (float) Math.exp(-Math.max(0.0, el) / 12.0) * (float) (side * side);
            if (mood == 1) {
                r += 0.10f * band; g += 0.012f * band; b += 0.03f * band;
            } else if (mood == 2) {
                r += 0.02f * band; g += 0.10f * band; b += 0.18f * band;
            } else {
                r += 0.22f * band; g += 0.02f * band; b += 0.03f * band;
            }
        }
        if (flash > 0.0f) {
            float f = flash * (float) Math.exp(-Math.max(0.0, el) / 55.0) * 0.42f;
            r = lerp(r, 1.0f, f);
            g = lerp(g, 0.82f, f);
            b = lerp(b, 0.78f, f);
        }
        return new float[]{clamp01(r), clamp01(g), clamp01(b)};
    }

    // ---------------------------------------------------------------------
    // Stars
    // ---------------------------------------------------------------------

    private static void buildStars(Mesh m, float time, int mood, float blend) {
        float vis = mood == 1 ? 1.0f : (mood == 2 ? 0.88f : 0.72f);
        int count = 340;
        for (int i = 0; i < count; i++) {
            if (!m.hasRoom()) {
                return;
            }
            double az = hash(i * 3 + 11) * Math.PI * 2.0;
            double el = Math.asin(hash(i * 7 + 23) * 2.0 - 1.0); // uniform on sphere
            double elDeg = Math.toDegrees(el);
            if (elDeg < -6.0) {
                continue;
            }
            double sizeBase = 0.16 + 1.15 * Math.pow(hash(i * 13 + 5), 4.0);
            float twinkle = 0.62f + 0.38f * (float) Math.sin(time * (0.025 + 0.07 * hash(i * 17 + 3)) + hash(i * 19 + 7) * 6.28);
            float alpha = (0.45f + 0.55f * (float) hash(i * 23 + 9)) * twinkle * vis * blend;
            // Fade stars close to / below the horizon so they blend into the horizon glow.
            if (elDeg < 4.0) {
                alpha *= (float) Math.max(0.0, (elDeg + 6.0) / 10.0);
            }
            if (alpha <= 0.02f) {
                continue;
            }
            int tint = i * 29 + 41;
            int r, g, b;
            float tc = (float) hash(tint);
            if (tc < 0.55f) {
                r = 255; g = 252; b = 248;
            } else if (tc < 0.78f) {
                r = 190; g = 220; b = 255;
            } else if (tc < 0.93f) {
                r = 255; g = 228; b = 185;
            } else {
                r = 255; g = 190; b = 200;
            }
            int spr = (sizeBase > 0.85 && (i & 3) == 0) ? 0 : 1; // some big stars use cross-flare sprite
            drawSprite(m, az, el, deg(sizeBase), deg(sizeBase), (float) (hash(i * 31 + 3) * 6.28),
                spr == 0 ? SPR_STAR : SPR_STAR, r, g, b, alpha);
        }
        // Dense Milky-Way-like band along a tilted great circle
        double tilt = Math.toRadians(52.0);
        double roll = Math.toRadians(31.0);
        for (int i = 0; i < 90; i++) {
            if (!m.hasRoom()) {
                return;
            }
            double t = hash(i * 37 + 101) * Math.PI * 2.0;
            double off = (hash(i * 41 + 53) - 0.5) * 0.34;
            double x = Math.cos(t);
            double y = Math.sin(off);
            double z = Math.sin(t);
            double y2 = y * Math.cos(tilt) - z * Math.sin(tilt);
            double z2 = y * Math.sin(tilt) + z * Math.cos(tilt);
            double x3 = x * Math.cos(roll) - y2 * Math.sin(roll);
            double y3 = x * Math.sin(roll) + y2 * Math.cos(roll);
            double el = Math.asin(Math.max(-1.0, Math.min(1.0, y3)));
            double az = Math.atan2(x3, z2);
            double elDeg = Math.toDegrees(el);
            if (elDeg < 2.0) {
                continue;
            }
            float alpha = (0.18f + 0.34f * (float) hash(i * 43 + 7)) * vis * blend;
            alpha *= 0.75f + 0.25f * (float) Math.sin(time * 0.03 + i);
            drawSprite(m, az, el, deg(0.24 + 0.32 * hash(i * 47)), deg(0.24 + 0.32 * hash(i * 47)), 0f,
                SPR_STAR, 225, 235, 255, alpha);
        }
    }

    // ---------------------------------------------------------------------
    // Nebula / aurora clouds
    // ---------------------------------------------------------------------

    private static void buildNebula(Mesh m, float time, int mood, float blend) {
        int blobs = 16;
        for (int i = 0; i < blobs; i++) {
            if (!m.hasRoom()) {
                return;
            }
            double az = hash(i * 59 + 13) * Math.PI * 2.0 + time * 0.00012 * (i % 2 == 0 ? 1 : -1);
            double el = deg(4.0 + 34.0 * hash(i * 61 + 17));
            double angW = deg(22.0 + 38.0 * hash(i * 67 + 19));
            double angH = deg(10.0 + 19.0 * hash(i * 71 + 23));
            float al = (0.13f + 0.17f * (float) hash(i * 73 + 29)) * blend;
            al *= 0.78f + 0.22f * (float) Math.sin(time * 0.012 + i * 1.7);
            int r, g, b;
            float pick = (float) hash(i * 79 + 31);
            if (mood == 1) {
                if (pick < 0.5f) {
                    r = 210; g = 40; b = 105;
                } else if (pick < 0.8f) {
                    r = 95; g = 55; b = 215;
                } else {
                    r = 230; g = 95; b = 45;
                }
            } else if (mood == 2) {
                if (pick < 0.5f) {
                    r = 40; g = 175; b = 245;
                } else if (pick < 0.82f) {
                    r = 150; g = 85; b = 255;
                } else {
                    r = 70; g = 235; b = 220;
                }
            } else if (mood == 3) {
                if (pick < 0.6f) {
                    r = 255; g = 36; b = 48;
                } else if (pick < 0.86f) {
                    r = 255; g = 110; b = 30;
                } else {
                    r = 170; g = 20; b = 80;
                }
            } else {
                r = 255; g = 165; b = 120;
            }
            drawSprite(m, az, el, angW, angH, (float) (hash(i * 83 + 37) * Math.PI * 2.0),
                SPR_NEBULA, r, g, b, al);
        }
    }

    private static void buildDawnClouds(Mesh m, float time, float blend) {
        for (int i = 0; i < 12; i++) {
            if (!m.hasRoom()) {
                return;
            }
            double az = hash(i * 59 + 13) * Math.PI * 2.0 + time * 0.00008;
            double el = deg(8.0 + 26.0 * hash(i * 61 + 17));
            double angW = deg(26.0 + 40.0 * hash(i * 67 + 19));
            double angH = deg(8.0 + 12.0 * hash(i * 71 + 23));
            float al = (0.16f + 0.16f * (float) hash(i * 73 + 29)) * blend;
            drawSprite(m, az, el, angW, angH, 0f, SPR_NEBULA, 255, 190, 150, al);
        }
    }

    // ---------------------------------------------------------------------
    // Mood FX: horizon glow, rift arcs, blood-storm lightning
    // ---------------------------------------------------------------------

    private static void buildMoodEffects(Mesh m, float time, int mood, float blend, float flash) {
        if (mood == 1) {
            // Crimson apocalypse band just above the horizon on two sides
            for (int i = 0; i < 6; i++) {
                if (!m.hasRoom()) {
                    return;
                }
                double az = deg(i * 60.0 + 15.0 + Math.sin(time * 0.004 + i) * 4.0);
                double el = deg(2.0);
                float al = (0.16f + 0.05f * (float) Math.sin(time * 0.02 + i * 1.3)) * blend + flash * 0.12f;
                drawSprite(m, az, el, deg(72.0), deg(16.0), 0f, SPR_GLOW, 255, 55, 80, al);
            }
        } else if (mood == 2) {
            // Cyan/violet rift arc + rings hanging in the eastern sky
            double baseAz = deg(300.0);
            double baseEl = deg(22.0);
            float pulse = 0.72f + 0.28f * (float) Math.sin(time * 0.035);
            drawSprite(m, baseAz, baseEl, deg(46.0), deg(46.0), time * 0.006f,
                SPR_CRESCENT, 80, 232, 255, 0.62f * pulse * blend);
            drawSprite(m, baseAz, baseEl, deg(64.0), deg(64.0), -time * 0.004f,
                SPR_RING, 120, 120, 255, 0.30f * pulse * blend);
            for (int i = 0; i < 4; i++) {
                if (!m.hasRoom()) {
                    return;
                }
                double az = baseAz + deg(Math.sin(time * 0.013 + i * 1.9) * 14.0);
                double el = baseEl + deg(Math.cos(time * 0.011 + i * 1.4) * 8.0);
                drawSprite(m, az, el, deg(10.0), deg(30.0), (float) (time * 0.02 + i),
                    SPR_BOLT, 160, 240, 255, 0.42f * pulse * blend);
            }
            drawSprite(m, baseAz, baseEl, deg(110.0), deg(70.0), 0f, SPR_GLOW, 60, 150, 255, 0.18f * blend);
        } else if (mood == 3) {
            // Blood-storm: rolling red clouds, crimson horizon and crackling sky lightning
            for (int i = 0; i < 5; i++) {
                if (!m.hasRoom()) {
                    return;
                }
                double az = deg(i * 72.0 + Math.sin(time * 0.005 + i) * 10.0);
                double el = deg(3.0);
                float al = (0.22f + 0.08f * (float) Math.sin(time * 0.03 + i * 2.1)) * blend + flash * 0.15f;
                drawSprite(m, az, el, deg(80.0), deg(22.0), 0f, SPR_GLOW, 255, 30, 45, al);
            }
            int seed = (int) Math.floor(time / 14.0);
            float flick = (float) Math.pow(0.5 + 0.5 * Math.sin(time * 0.9 + seed), 6.0);
            for (int i = 0; i < 4; i++) {
                if (!m.hasRoom()) {
                    return;
                }
                int s = seed * 97 + i * 53;
                if (hash(s) < 0.35 && flash < 0.1f) {
                    continue;
                }
                double az = deg(hash(s + 1) * 360.0);
                double el = deg(24.0 + 22.0 * hash(s + 2));
                float al = Math.min(0.95f, (0.35f + 0.55f * flick) * blend + flash * 0.5f);
                drawSprite(m, az, el, deg(7.0 + 5.0 * hash(s + 3)), deg(34.0 + 16.0 * hash(s + 4)),
                    (float) ((hash(s + 5) - 0.5) * 0.7), SPR_BOLT, 255, 200, 210, al);
                drawSprite(m, az, el, deg(26.0), deg(26.0), 0f, SPR_GLOW, 255, 70, 110, al * 0.35f);
            }
        }
    }

    private static void buildAmbientMotes(Mesh m, float time, int mood, float blend) {
        int count = 34;
        for (int i = 0; i < count; i++) {
            if (!m.hasRoom()) {
                return;
            }
            double az = hash(i * 89 + 5) * Math.PI * 2.0 + Math.sin(time * 0.01 + i) * 0.02;
            double rise = (time * (0.6 + 1.2 * hash(i * 91 + 3)) + i * 41.0);
            double elDeg = 1.0 + 26.0 * ((rise % 2400.0) / 2400.0) * (0.4 + 0.6 * hash(i * 93 + 7));
            float a = (0.35f + 0.45f * (float) hash(i * 97 + 11)) * blend;
            a *= (float) (0.55 + 0.45 * Math.sin(time * 0.06 + i * 2.3));
            if (mood == 1) {
                drawSprite(m, az, deg(elDeg), deg(0.9 + 0.8 * hash(i * 99)), deg(0.9 + 0.8 * hash(i * 99)), 0f,
                    SPR_GLOW, 255, 130, 80, a * 0.55f);
            } else if (mood == 3) {
                drawSprite(m, az, deg(elDeg), deg(1.1 + 1.0 * hash(i * 99)), deg(1.1 + 1.0 * hash(i * 99)), 0f,
                    SPR_GLOW, 255, 170, 90, a * 0.65f);
            } else {
                drawSprite(m, az, deg(elDeg), deg(0.8 + 0.7 * hash(i * 99)), deg(0.8 + 0.7 * hash(i * 99)), 0f,
                    SPR_GLOW, 120, 225, 255, a * 0.45f);
            }
        }
    }

    // ---------------------------------------------------------------------
    // Planet placement + halos
    // ---------------------------------------------------------------------

    private static final class PlanetPlacement {
        double az, el, diameterDeg, spin;
        int r, g, b;
    }

    private static PlanetPlacement earthPrime(float time, int mood) {
        PlanetPlacement p = new PlanetPlacement();
        p.az = deg(166.0 + Math.sin(time * 0.0035) * 2.5);
        p.el = deg(35.0 + Math.sin(time * 0.0027) * 1.6);
        p.diameterDeg = mood == 1 ? 34.0 : (mood == 2 ? 32.0 : 30.0);
        p.spin = time * 0.0009;
        if (mood == 1) {
            p.r = 255; p.g = 250; p.b = 245;
        } else if (mood == 2) {
            p.r = 215; p.g = 240; p.b = 255;
        } else {
            p.r = 255; p.g = 178; p.b = 158;
        }
        return p;
    }

    private static PlanetPlacement collision(float time, int mood) {
        PlanetPlacement p = new PlanetPlacement();
        p.az = deg(8.0 + Math.sin(time * 0.003 + 1.7) * 2.5);
        p.el = deg(31.0 + Math.sin(time * 0.0024 + 0.6) * 1.8);
        p.diameterDeg = mood == 1 ? 36.0 : (mood == 2 ? 39.0 : 45.0);
        p.spin = -time * 0.0011;
        if (mood == 1) {
            p.r = 255; p.g = 244; p.b = 238;
        } else if (mood == 2) {
            p.r = 226; p.g = 240; p.b = 255;
        } else {
            p.r = 255; p.g = 160; p.b = 145;
        }
        return p;
    }

    private static PlanetPlacement earthB(float time, int mood) {
        PlanetPlacement p = new PlanetPlacement();
        p.az = deg(252.0 + Math.sin(time * 0.0028 + 2.4) * 2.0);
        p.el = deg(27.0 + Math.cos(time * 0.0022) * 1.5);
        p.diameterDeg = mood == 2 ? 24.0 : 21.0;
        p.spin = time * 0.0016;
        if (mood == 2) {
            p.r = 130; p.g = 225; p.b = 255;
        } else {
            p.r = 255; p.g = 128; p.b = 138;
        }
        return p;
    }

    private static PlanetPlacement farMoon(float time, int mood) {
        PlanetPlacement p = new PlanetPlacement();
        p.az = deg(94.0 + Math.sin(time * 0.002) * 1.5);
        p.el = deg(54.0);
        p.diameterDeg = 8.5;
        p.spin = -time * 0.002;
        if (mood == 1) {
            p.r = 235; p.g = 228; p.b = 218;
        } else if (mood == 2) {
            p.r = 200; p.g = 226; p.b = 245;
        } else {
            p.r = 255; p.g = 170; p.b = 160;
        }
        return p;
    }

    private static void buildPlanetHalos(Mesh m, float time, int mood, float blend) {
        PlanetPlacement ep = earthPrime(time, mood);
        int[] halo1 = mood == 1 ? new int[]{90, 150, 255}
            : mood == 2 ? new int[]{90, 220, 255} : new int[]{255, 90, 70};
        drawHalo(m, ep, halo1, 1.55f, 0.30f * blend);
        PlanetPlacement col = collision(time, mood);
        int[] halo2 = mood == 1 ? new int[]{255, 90, 70}
            : mood == 2 ? new int[]{160, 130, 255} : new int[]{255, 50, 45};
        drawHalo(m, col, halo2, 1.50f, 0.34f * blend);
        if (mood >= 2) {
            PlanetPlacement eb = earthB(time, mood);
            int[] halo3 = mood == 2 ? new int[]{70, 240, 255} : new int[]{255, 70, 110};
            drawHalo(m, eb, halo3, 1.55f, 0.28f * blend);
        }
    }

    private static void drawHalo(Mesh m, PlanetPlacement p, int[] rgb, float scale, float alpha) {
        drawSprite(m, p.az, p.el, deg(p.diameterDeg * scale), deg(p.diameterDeg * scale), 0f,
            SPR_GLOW, rgb[0], rgb[1], rgb[2], alpha);
        drawSprite(m, p.az, p.el, deg(p.diameterDeg * scale * 1.6f), deg(p.diameterDeg * scale * 1.6f), 0f,
            SPR_GLOW, rgb[0], rgb[1], rgb[2], alpha * 0.45f);
    }

    private static void buildPlanetMeshes(float time, int mood, float blend) {
        primeMesh.begin();
        collisionMesh.begin();
        if (mood == 4) {
            primeMesh.upload();
            collisionMesh.upload();
            return;
        }
        float fade = (float) Math.min(1.0, blend);
        PlanetPlacement ep = earthPrime(time, mood);
        drawPlanet(primeMesh, ep, 8, fade);
        if (mood >= 2) {
            PlanetPlacement eb = earthB(time, mood);
            drawPlanet(primeMesh, eb, 6, fade);
        }
        PlanetPlacement col = collision(time, mood);
        drawPlanet(collisionMesh, col, 8, fade);
        PlanetPlacement moon = farMoon(time, mood);
        drawPlanet(collisionMesh, moon, 4, fade * 0.92f);
    }

    // =====================================================================
    // Geometry primitives
    // =====================================================================

    /** Writes one vertex on the unit sphere for azimuth/elevation (radians). */
    private static void putDir(Mesh m, double az, double el, float u, float v,
                               int r, int g, int b, float alpha) {
        double ce = Math.cos(el);
        float x = (float) (Math.sin(az) * ce);
        float y = (float) Math.sin(el);
        float z = (float) (Math.cos(az) * ce);
        m.putVertex(x, y, z, u, v, r, g, b, alphaByte(alpha));
    }

    /** Draws a camera-facing textured sprite centered at (az, el) with angular width/height in radians. */
    private static void drawSprite(Mesh m, double az, double el, double angW, double angH, float rot,
                                   int[] spr, int r, int g, int b, float alpha) {
        if (alpha <= 0.008f || !m.hasRoom()) {
            return;
        }
        double ce = Math.cos(el);
        double cx = Math.sin(az) * ce;
        double cy = Math.sin(el);
        double cz = Math.cos(az) * ce;
        // tangent basis: right (d/daz) and up (d/del)
        double rx = Math.cos(az);
        double ry = 0.0;
        double rz = -Math.sin(az);
        double ux = -Math.sin(az) * Math.sin(el);
        double uy = Math.cos(el);
        double uz = -Math.cos(az) * Math.sin(el);

        double tanW = Math.tan(Math.min(angW * 0.5, Math.toRadians(70.0)));
        double tanH = Math.tan(Math.min(angH * 0.5, Math.toRadians(70.0)));
        float cosR = (float) Math.cos(rot);
        float sinR = (float) Math.sin(rot);
        float[] u0v0 = spriteUv(spr, 0, 1); // bottom-left
        float[] u1v0 = spriteUv(spr, 1, 1); // bottom-right
        float[] u1v1 = spriteUv(spr, 1, 0); // top-right
        float[] u0v1 = spriteUv(spr, 0, 0); // top-left
        float[][] uvs = {u0v0, u1v0, u1v1, u0v1};
        double[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        int a = alphaByte(alpha);
        for (int k = 0; k < 4; k++) {
            double u = corners[k][0];
            double v = corners[k][1];
            // Rotate the billboard offset by rot so textures (crescents, bolts) can spin.
            double ru = u * cosR - v * sinR;
            double rv = u * sinR + v * cosR;
            double px = cx + rx * ru * tanW + ux * rv * tanH;
            double py = cy + ry * ru * tanW + uy * rv * tanH;
            double pz = cz + rz * ru * tanW + uz * rv * tanH;
            double len = Math.sqrt(px * px + py * py + pz * pz);
            if (len < 1e-6) {
                len = 1.0;
            }
            m.putVertex((float) (px / len), (float) (py / len), (float) (pz / len),
                uvs[k][0], uvs[k][1], r, g, b, a);
        }
        m.endQuad();
    }

    /** Draws a curved spherical billboard of a planet texture (u,v grid -> normalized sphere patch). */
    private static void drawPlanet(Mesh m, PlanetPlacement p, int grid, float alpha) {
        if (alpha <= 0.01f || !m.hasRoom()) {
            return;
        }
        double az = p.az;
        double el = p.el;
        double half = Math.toRadians(p.diameterDeg * 0.5);
        double tanW = Math.tan(Math.min(half, Math.toRadians(64.0)));
        double tanH = tanW;
        double ce = Math.cos(el);
        double cx = Math.sin(az) * ce;
        double cy = Math.sin(el);
        double cz = Math.cos(az) * ce;
        double rx = Math.cos(az);
        double rz = -Math.sin(az);
        double ux = -Math.sin(az) * Math.sin(el);
        double uy = Math.cos(el);
        double uz = -Math.cos(az) * Math.sin(el);
        float cosS = (float) Math.cos(p.spin);
        float sinS = (float) Math.sin(p.spin);
        int a = alphaByte(alpha);

        for (int iy = 0; iy < grid; iy++) {
            for (int ix = 0; ix < grid; ix++) {
                if (!m.hasRoom()) {
                    return;
                }
                double u0 = -1.0 + 2.0 * ix / grid;
                double u1 = -1.0 + 2.0 * (ix + 1) / grid;
                double v0 = -1.0 + 2.0 * iy / grid;
                double v1 = -1.0 + 2.0 * (iy + 1) / grid;
                double[][] uv = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
                for (int k = 0; k < 4; k++) {
                    double u = uv[k][0];
                    double v = uv[k][1];
                    // Spin texture around the planet's visible centre by rotating the tangent offset.
                    double ru = u * cosS - v * sinS;
                    double rv = u * sinS + v * cosS;
                    double px = cx + rx * ru * tanW + ux * rv * tanH;
                    double py = cy + uy * rv * tanH;
                    double pz = cz + rz * ru * tanW + uz * rv * tanH;
                    double len = Math.sqrt(px * px + py * py + pz * pz);
                    if (len < 1e-6) {
                        len = 1.0;
                    }
                    float tu = (float) ((u + 1.0) * 0.5);
                    float tv = (float) ((1.0 - v) * 0.5);
                    m.putVertex((float) (px / len), (float) (py / len), (float) (pz / len),
                        tu, tv, p.r, p.g, p.b, a);
                }
                m.endQuad();
            }
        }
    }

    // =====================================================================
    // Atlas pixel baking (procedural sprites)
    // =====================================================================

    private static float whiteU() {
        return (SPR_WHITE[0] + SPR_WHITE[2] * 0.5f) / ATLAS_W;
    }

    private static float whiteV() {
        return (SPR_WHITE[1] + SPR_WHITE[3] * 0.5f) / ATLAS_H;
    }

    private static float[] spriteUv(int[] spr, float u, float v) {
        return new float[]{
            (spr[0] + u * spr[2]) / (float) ATLAS_W,
            (spr[1] + v * spr[3]) / (float) ATLAS_H
        };
    }

    private static ByteBuffer buildAtlasPixels() {
        byte[] px = new byte[ATLAS_W * ATLAS_H * 4];
        // White block
        fillRect(px, SPR_WHITE, 255, 255, 255, 255, true);
        // Soft radial glow
        fillSprite(px, SPR_GLOW, (u, v) -> {
            double dx = u * 2 - 1;
            double dy = v * 2 - 1;
            double r = Math.sqrt(dx * dx + dy * dy);
            double a = Math.max(0.0, 1.0 - r);
            a = a * a * (3 - 2 * a);
            a = a * a;
            return new int[]{255, 255, 255, (int) Math.round(255 * clamp01((float) a))};
        });
        // Star with cross flare
        fillSprite(px, SPR_STAR, (u, v) -> {
            double dx = u * 2 - 1;
            double dy = v * 2 - 1;
            double r2 = dx * dx + dy * dy;
            double core = Math.exp(-r2 * 26.0);
            double halo = Math.exp(-r2 * 5.5) * 0.45;
            double cross = Math.exp(-Math.abs(dx) * 26.0) * Math.exp(-Math.abs(dy) * 3.6) * 0.55
                + Math.exp(-Math.abs(dy) * 26.0) * Math.exp(-Math.abs(dx) * 3.6) * 0.55;
            double a = clamp01(core + halo + cross);
            int c = (int) Math.round(255 * clamp01(core * 1.25 + cross));
            return new int[]{Math.min(255, c + 30), Math.min(255, c + 20), 255, (int) Math.round(255 * a)};
        });
        // Ring / shockwave ring
        fillSprite(px, SPR_RING, (u, v) -> {
            double dx = u * 2 - 1;
            double dy = v * 2 - 1;
            double r = Math.sqrt(dx * dx + dy * dy);
            double band = Math.exp(-Math.pow((r - 0.74) / 0.075, 2.0));
            double inner = Math.exp(-Math.pow((r - 0.50) / 0.04, 2.0)) * 0.35;
            double a = clamp01(band + inner);
            return new int[]{255, 255, 255, (int) Math.round(255 * a)};
        });
        // Crescent (rift arc): thick glowing horseshoe open on the left/top
        fillSprite(px, SPR_CRESCENT, (u, v) -> {
            double dx = u * 2 - 1;
            double dy = v * 2 - 1;
            double r = Math.sqrt(dx * dx + dy * dy);
            double ang = Math.atan2(dy, dx);
            double arcMask = 0.5 + 0.5 * Math.cos(ang - 0.35);
            double band = Math.exp(-Math.pow((r - 0.70) / 0.10, 2.0));
            double a = clamp01(band * Math.pow(arcMask, 1.4) * (1.0 - smooth01((r - 0.9) / 0.1)));
            int c = (int) Math.round(255 * clamp01(0.75 + 0.25 * arcMask));
            return new int[]{c, c, 255, (int) Math.round(255 * a)};
        });
        // Nebula / cloud fbm noise with soft radius mask
        fillSprite(px, SPR_NEBULA, (u, v) -> {
            double dx = u * 2 - 1;
            double dy = v * 2 - 1;
            double r = Math.sqrt(dx * dx + dy * dy);
            // Tileable-ish value noise sampled in a spherically warped domain
            double n = fbm(u * 3.2 + 1.3, v * 3.2 + 2.7, 5);
            double n2 = fbm(u * 6.5 + 8.1, v * 6.5 + 4.2, 4);
            double mask = Math.max(0.0, 1.0 - r);
            mask = mask * mask * (3 - 2 * mask);
            double density = clamp01((n * 0.72 + n2 * 0.42 - 0.28) * 1.7);
            double a = density * mask;
            int c = (int) Math.round(255 * clamp01(0.55 + density * 0.65));
            return new int[]{Math.min(255, c), Math.min(255, c), 255, (int) Math.round(255 * clamp01((float) a))};
        });
        // Lightning bolt streak: jagged diagonal bright line with soft glow
        fillSprite(px, SPR_BOLT, (u, v) -> {
            double dx = u * 2 - 1;
            double dy = v * 2 - 1; // -1 top .. 1 bottom
            double center = Math.sin(dy * 9.0) * 0.16 + Math.sin(dy * 23.0 + 1.3) * 0.07;
            double dist = Math.abs(dx - center);
            double core = Math.exp(-Math.pow(dist / 0.075, 2.0));
            double glow = Math.exp(-Math.pow(dist / 0.28, 2.0)) * 0.45;
            double taper = Math.exp(-Math.pow(dy / 0.78, 6.0));
            double a = clamp01((core + glow) * taper);
            int c = (int) Math.round(255 * clamp01(core * 1.4 + glow));
            return new int[]{255, Math.min(255, c), Math.min(255, c), (int) Math.round(255 * a)};
        });

        // Undo straight alpha at the sprite level: keep RGB bloom even where alpha is low so linear
        // filtering produces clean soft edges. We simply store the white-ish RGB from generators.
        ByteBuffer out = ByteBuffer.allocateDirect(px.length).order(ByteOrder.nativeOrder());
        out.put(px);
        out.flip();
        return out;
    }

    private interface PixelFn {
        int[] color(double u, double v);
    }

    private static void fillRect(byte[] px, int[] r, int red, int green, int blue, int alpha, boolean solid) {
        for (int y = r[1]; y < r[1] + r[3]; y++) {
            for (int x = r[0]; x < r[0] + r[2]; x++) {
                putPx(px, x, y, red, green, blue, alpha);
            }
        }
    }

    private static void fillSprite(byte[] px, int[] r, PixelFn fn) {
        for (int y = 0; y < r[3]; y++) {
            double v = (y + 0.5) / r[3];
            for (int x = 0; x < r[2]; x++) {
                double u = (x + 0.5) / r[2];
                int[] c = fn.color(u, v);
                putPx(px, r[0] + x, r[1] + y, c[0], c[1], c[2], c[3]);
            }
        }
    }

    private static void putPx(byte[] px, int x, int y, int red, int green, int blue, int alpha) {
        if (x < 0 || y < 0 || x >= ATLAS_W || y >= ATLAS_H) {
            return;
        }
        int i = (y * ATLAS_W + x) * 4;
        px[i] = (byte) clampInt(red);
        px[i + 1] = (byte) clampInt(green);
        px[i + 2] = (byte) clampInt(blue);
        px[i + 3] = (byte) clampInt(alpha);
    }

    private static double fbm(double x, double y, int octaves) {
        double sum = 0.0;
        double amp = 0.55;
        double freq = 1.0;
        double norm = 0.0;
        for (int i = 0; i < octaves; i++) {
            sum += amp * valueNoise(x * freq + i * 17.3, y * freq + i * 9.1);
            norm += amp;
            amp *= 0.55;
            freq *= 2.03;
        }
        return sum / Math.max(1e-6, norm);
    }

    private static double valueNoise(double x, double y) {
        int xi = (int) Math.floor(x);
        int yi = (int) Math.floor(y);
        double tx = x - xi;
        double ty = y - yi;
        tx = tx * tx * (3 - 2 * tx);
        ty = ty * ty * (3 - 2 * ty);
        double a = hash(xi * 374761 + yi * 668265);
        double b = hash((xi + 1) * 374761 + yi * 668265);
        double c = hash(xi * 374761 + (yi + 1) * 668265);
        double d = hash((xi + 1) * 374761 + (yi + 1) * 668265);
        return (a * (1 - tx) + b * tx) * (1 - ty) + (c * (1 - tx) + d * tx) * ty;
    }

    // =====================================================================
    // Math helpers
    // =====================================================================

    private static double hash(int v) {
        v = (v ^ 0x5bd1e995) * 0x27d4eb2d;
        v ^= v >>> 15;
        v *= 0x85ebca6b;
        v ^= v >>> 13;
        return (v >>> 8) * (1.0 / 16777216.0);
    }

    private static double deg(double d) {
        return Math.toRadians(d);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private static double clamp01(double v) {
        return v < 0.0 ? 0.0 : (v > 1.0 ? 1.0 : v);
    }

    private static double smooth01(double t) {
        t = clamp01(t);
        return t * t * (3 - 2 * t);
    }

    private static int clampInt(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    private static int alphaByte(float alpha) {
        return clampInt(Math.round(255.0f * clamp01(alpha)));
    }
}

package com.incursion.network;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class IncursionPackets {
    private static final String MOD_ID = "incursion";

    private IncursionPackets() {
    }

    public static void registerPayloadTypes() {
        PayloadTypeRegistry.clientboundPlay().register(AtmospherePayload.TYPE, AtmospherePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(HudStatePayload.TYPE, HudStatePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(OpenSquadScreenPayload.TYPE, OpenSquadScreenPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(VisualPulsePayload.TYPE, VisualPulsePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ComicCaptionPayload.TYPE, ComicCaptionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(BossBannerPayload.TYPE, BossBannerPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(OpenSanctuaryPayload.TYPE, OpenSanctuaryPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CutsceneFramePayload.TYPE, CutsceneFramePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CutsceneEndPayload.TYPE, CutsceneEndPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(VfxBurstPayload.TYPE, VfxBurstPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ScreenShakePayload.TYPE, ScreenShakePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CombatSubtitlePayload.TYPE, CombatSubtitlePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CinematicPosePayload.TYPE, CinematicPosePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SquadCommandPayload.TYPE, SquadCommandPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(DodgeRollPayload.TYPE, DodgeRollPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SanctuaryActionPayload.TYPE, SanctuaryActionPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(CutsceneActionPayload.TYPE, CutsceneActionPayload.CODEC);
    }

    public record AtmospherePayload(int skyMood, float intensity, int flashTicks) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<AtmospherePayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "atmosphere"));

        public static final StreamCodec<RegistryFriendlyByteBuf, AtmospherePayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.skyMood);
                buf.writeFloat(payload.intensity);
                buf.writeVarInt(payload.flashTicks);
            },
            buf -> new AtmospherePayload(buf.readVarInt(), buf.readFloat(), buf.readVarInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record HeroPip(int heroIndex, String name, float hpRatio, int combatState, int stance, boolean isEarthB) {
    }

    public record HudStatePayload(
        int phaseIndex,
        String objectiveText,
        int recruitedMask,
        int armyRemaining,
        int teamUpCharge,
        int stabilizerProgress,
        int essence,
        float stamina,
        float maxStamina,
        List<HeroPip> heroes
    ) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<HudStatePayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "hud_state"));

        public static final StreamCodec<RegistryFriendlyByteBuf, HudStatePayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.phaseIndex);
                buf.writeUtf(payload.objectiveText, 128);
                buf.writeVarInt(payload.recruitedMask);
                buf.writeVarInt(payload.armyRemaining);
                buf.writeVarInt(payload.teamUpCharge);
                buf.writeVarInt(payload.stabilizerProgress);
                buf.writeVarInt(payload.essence);
                buf.writeFloat(payload.stamina);
                buf.writeFloat(payload.maxStamina);
                buf.writeVarInt(payload.heroes.size());
                for (HeroPip pip : payload.heroes) {
                    buf.writeVarInt(pip.heroIndex);
                    buf.writeUtf(pip.name, 48);
                    buf.writeFloat(pip.hpRatio);
                    buf.writeVarInt(pip.combatState);
                    buf.writeVarInt(pip.stance);
                    buf.writeBoolean(pip.isEarthB);
                }
            },
            buf -> {
                int phaseIndex = buf.readVarInt();
                String objective = buf.readUtf(128);
                int recruitedMask = buf.readVarInt();
                int armyRemaining = buf.readVarInt();
                int teamUpCharge = buf.readVarInt();
                int stabilizerProgress = buf.readVarInt();
                int essence = buf.readVarInt();
                float stamina = buf.readFloat();
                float maxStamina = buf.readFloat();
                int count = Math.min(16, buf.readVarInt());
                List<HeroPip> heroes = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    heroes.add(new HeroPip(
                        buf.readVarInt(),
                        buf.readUtf(48),
                        buf.readFloat(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readBoolean()
                    ));
                }
                return new HudStatePayload(phaseIndex, objective, recruitedMask, armyRemaining, teamUpCharge, stabilizerProgress, essence, stamina, maxStamina, heroes);
            }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record OpenSquadScreenPayload(List<HeroPip> heroes) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<OpenSquadScreenPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "open_squad_screen"));

        public static final StreamCodec<RegistryFriendlyByteBuf, OpenSquadScreenPayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.heroes.size());
                for (HeroPip pip : payload.heroes) {
                    buf.writeVarInt(pip.heroIndex);
                    buf.writeUtf(pip.name, 48);
                    buf.writeFloat(pip.hpRatio);
                    buf.writeVarInt(pip.combatState);
                    buf.writeVarInt(pip.stance);
                    buf.writeBoolean(pip.isEarthB);
                }
            },
            buf -> {
                int count = Math.min(16, buf.readVarInt());
                List<HeroPip> heroes = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    heroes.add(new HeroPip(
                        buf.readVarInt(),
                        buf.readUtf(48),
                        buf.readFloat(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readBoolean()
                    ));
                }
                return new OpenSquadScreenPayload(heroes);
            }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record VisualPulsePayload(int colorRgb, int durationTicks) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<VisualPulsePayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "visual_pulse"));

        public static final StreamCodec<RegistryFriendlyByteBuf, VisualPulsePayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeInt(payload.colorRgb);
                buf.writeVarInt(payload.durationTicks);
            },
            buf -> new VisualPulsePayload(buf.readInt(), buf.readVarInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ComicCaptionPayload(
        String issueTag,
        String speaker,
        String body,
        int accentRgb,
        int durationTicks
    ) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<ComicCaptionPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "comic_caption"));

        public static final StreamCodec<RegistryFriendlyByteBuf, ComicCaptionPayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeUtf(payload.issueTag, 48);
                buf.writeUtf(payload.speaker, 48);
                buf.writeUtf(payload.body, 200);
                buf.writeInt(payload.accentRgb);
                buf.writeVarInt(payload.durationTicks);
            },
            buf -> new ComicCaptionPayload(
                buf.readUtf(48),
                buf.readUtf(48),
                buf.readUtf(200),
                buf.readInt(),
                buf.readVarInt()
            )
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record BossBannerPayload(String title, String subtitle, int colorRgb, int durationTicks) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<BossBannerPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "boss_banner"));

        public static final StreamCodec<RegistryFriendlyByteBuf, BossBannerPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUtf(p.title, 64);
                buf.writeUtf(p.subtitle, 96);
                buf.writeInt(p.colorRgb);
                buf.writeVarInt(p.durationTicks);
            },
            buf -> new BossBannerPayload(buf.readUtf(64), buf.readUtf(96), buf.readInt(), buf.readVarInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record OpenSanctuaryPayload(
        int essence,
        int vitalityLevel,
        int mightLevel,
        int enduranceLevel,
        int commandLevel,
        boolean readyForClash,
        int recruitedCount
    ) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<OpenSanctuaryPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "open_sanctuary"));

        public static final StreamCodec<RegistryFriendlyByteBuf, OpenSanctuaryPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.essence);
                buf.writeVarInt(p.vitalityLevel);
                buf.writeVarInt(p.mightLevel);
                buf.writeVarInt(p.enduranceLevel);
                buf.writeVarInt(p.commandLevel);
                buf.writeBoolean(p.readyForClash);
                buf.writeVarInt(p.recruitedCount);
            },
            buf -> new OpenSanctuaryPayload(
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readVarInt()
            )
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record DodgeRollPayload(float dirX, float dirZ) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<DodgeRollPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "dodge_roll"));

        public static final StreamCodec<RegistryFriendlyByteBuf, DodgeRollPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeFloat(p.dirX);
                buf.writeFloat(p.dirZ);
            },
            buf -> new DodgeRollPayload(buf.readFloat(), buf.readFloat())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** action: 0..3 = upgrade stat (Vitality/Might/Endurance/Command), 4 = Rest & Refill, 5 = Enter Convergence Rift */
    public record SanctuaryActionPayload(int action) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<SanctuaryActionPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "sanctuary_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SanctuaryActionPayload> CODEC = StreamCodec.of(
            (buf, p) -> buf.writeVarInt(p.action),
            buf -> new SanctuaryActionPayload(buf.readVarInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * action: 0 = cycle stance for heroIndex, 1 = rally all, 2 = revive heroIndex, 3 = set all stance (heroIndex = stanceId)
     */
    public record SquadCommandPayload(int action, int heroIndex) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<SquadCommandPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "squad_command"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SquadCommandPayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.action);
                buf.writeVarInt(payload.heroIndex);
            },
            buf -> new SquadCommandPayload(buf.readVarInt(), buf.readVarInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Genshin-style cutscene camera shot + speaker dialogue + optional 2-way branching choices. */
    public record CutsceneFramePayload(
        String cutsceneId,
        int lineIndex,
        String speaker,
        String roleTag,
        String body,
        int accentRgb,
        String choiceA,
        String choiceB,
        float camStartX, float camStartY, float camStartZ,
        float camEndX, float camEndY, float camEndZ,
        float lookStartX, float lookStartY, float lookStartZ,
        float lookEndX, float lookEndY, float lookEndZ,
        int durationTicks,
        boolean awaitInput,
        boolean canSkip,
        int fadeInTicks
    ) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<CutsceneFramePayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "cutscene_frame"));

        public static final StreamCodec<RegistryFriendlyByteBuf, CutsceneFramePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUtf(p.cutsceneId, 48);
                buf.writeVarInt(p.lineIndex);
                buf.writeUtf(p.speaker, 48);
                buf.writeUtf(p.roleTag, 48);
                buf.writeUtf(p.body, 220);
                buf.writeInt(p.accentRgb);
                buf.writeUtf(p.choiceA, 96);
                buf.writeUtf(p.choiceB, 96);
                buf.writeFloat(p.camStartX); buf.writeFloat(p.camStartY); buf.writeFloat(p.camStartZ);
                buf.writeFloat(p.camEndX); buf.writeFloat(p.camEndY); buf.writeFloat(p.camEndZ);
                buf.writeFloat(p.lookStartX); buf.writeFloat(p.lookStartY); buf.writeFloat(p.lookStartZ);
                buf.writeFloat(p.lookEndX); buf.writeFloat(p.lookEndY); buf.writeFloat(p.lookEndZ);
                buf.writeVarInt(p.durationTicks);
                buf.writeBoolean(p.awaitInput);
                buf.writeBoolean(p.canSkip);
                buf.writeVarInt(p.fadeInTicks);
            },
            buf -> new CutsceneFramePayload(
                buf.readUtf(48),
                buf.readVarInt(),
                buf.readUtf(48),
                buf.readUtf(48),
                buf.readUtf(220),
                buf.readInt(),
                buf.readUtf(96),
                buf.readUtf(96),
                buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readVarInt()
            )
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record CutsceneEndPayload(String cutsceneId, int easeOutTicks) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<CutsceneEndPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "cutscene_end"));

        public static final StreamCodec<RegistryFriendlyByteBuf, CutsceneEndPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUtf(p.cutsceneId, 48);
                buf.writeVarInt(p.easeOutTicks);
            },
            buf -> new CutsceneEndPayload(buf.readUtf(48), buf.readVarInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** action: 0 = next line, 1 = pick choice (choiceIndex = 0/1), 2 = skip cutscene */
    public record CutsceneActionPayload(int action, int choiceIndex) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<CutsceneActionPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "cutscene_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, CutsceneActionPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.action);
                buf.writeVarInt(p.choiceIndex);
            },
            buf -> new CutsceneActionPayload(buf.readVarInt(), buf.readVarInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * 3D world-space volumetric VFX burst rendered via RenderTypes.lightning() (clean-room MIT-style VFX patterns):
     * kind: 0 = expanding shockwave ring, 1 = 3D crescent slash arc, 2 = volumetric sky pillar, 3 = sky-crack halo
     */
    public record VfxBurstPayload(
        int kind,
        float x, float y, float z,
        float yaw,
        float scale,
        int colorRgb,
        int durationTicks
    ) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<VfxBurstPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "vfx_burst"));

        public static final StreamCodec<RegistryFriendlyByteBuf, VfxBurstPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.kind);
                buf.writeFloat(p.x); buf.writeFloat(p.y); buf.writeFloat(p.z);
                buf.writeFloat(p.yaw);
                buf.writeFloat(p.scale);
                buf.writeInt(p.colorRgb);
                buf.writeVarInt(p.durationTicks);
            },
            buf -> new VfxBurstPayload(
                buf.readVarInt(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readInt(),
                buf.readVarInt()
            )
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Trauma-based damped camera shake + dynamic FOV punch (adapted from open-source VFX-Weaver patterns). */
    public record ScreenShakePayload(float intensity, int durationTicks, float fovPunch) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<ScreenShakePayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "screen_shake"));

        public static final StreamCodec<RegistryFriendlyByteBuf, ScreenShakePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeFloat(p.intensity);
                buf.writeVarInt(p.durationTicks);
                buf.writeFloat(p.fovPunch);
            },
            buf -> new ScreenShakePayload(buf.readFloat(), buf.readVarInt(), buf.readFloat())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Compact live mid-fight action subtitle callout (bottom-center above hotbar). */
    public record CombatSubtitlePayload(String speaker, String text, int colorRgb, int durationTicks) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<CombatSubtitlePayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "combat_subtitle"));

        public static final StreamCodec<RegistryFriendlyByteBuf, CombatSubtitlePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUtf(p.speaker, 40);
                buf.writeUtf(p.text, 128);
                buf.writeInt(p.colorRgb);
                buf.writeVarInt(p.durationTicks);
            },
            buf -> new CombatSubtitlePayload(buf.readUtf(40), buf.readUtf(128), buf.readInt(), buf.readVarInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Built-in keyframe bone animation sync (PlayerAnimator/BetterCombat-style math, zero extra mods!).
     * poseId: 0=NONE, 1=CHARGE_RUN, 2=BLOCK_ONE_HAND, 3=KNOCKBACK_SLIDE,
     *         4=FLANK_DASH, 5=SPIN_TURN_SLASH, 6=AIR_BOW_JUMP, 7=LAND_CROUCH
     */
    public record CinematicPosePayload(int entityId, int poseId, int durationTicks) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<CinematicPosePayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "cinematic_pose"));

        public static final StreamCodec<RegistryFriendlyByteBuf, CinematicPosePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.entityId);
                buf.writeVarInt(p.poseId);
                buf.writeVarInt(p.durationTicks);
            },
            buf -> new CinematicPosePayload(buf.readVarInt(), buf.readVarInt(), buf.readVarInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}

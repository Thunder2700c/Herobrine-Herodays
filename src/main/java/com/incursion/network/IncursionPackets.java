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
        PayloadTypeRegistry.serverboundPlay().register(SquadCommandPayload.TYPE, SquadCommandPayload.CODEC);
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
                return new HudStatePayload(phaseIndex, objective, recruitedMask, armyRemaining, teamUpCharge, stabilizerProgress, heroes);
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
}

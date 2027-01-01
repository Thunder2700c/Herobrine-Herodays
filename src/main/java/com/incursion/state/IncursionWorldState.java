package com.incursion.state;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public class IncursionWorldState extends SavedData {
    public static final int ALL_PRIME_MASK = 0b1111;
    public static final int ALL_VARIANTS_MASK = 0b111;
    public static final int ALL_EARTH_B_MASK = 0b1111;

    private static final Codec<BattleSnapshot> BATTLE_CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.BOOL.optionalFieldOf("convergence_open", false).forGetter(BattleSnapshot::convergenceOpen),
        Codec.BOOL.optionalFieldOf("paused_standby", false).forGetter(BattleSnapshot::pausedStandby),
        Codec.INT.optionalFieldOf("stabilizer_progress", 0).forGetter(BattleSnapshot::stabilizerProgress),
        Codec.INT.optionalFieldOf("earth_b_staggered_mask", 0).forGetter(BattleSnapshot::earthBStaggeredMask),
        Codec.INT.optionalFieldOf("megawar_stage", 1).forGetter(BattleSnapshot::megawarStage),
        Codec.INT.optionalFieldOf("army_remaining", 120).forGetter(BattleSnapshot::armyRemaining),
        Codec.INT.optionalFieldOf("army_total", 120).forGetter(BattleSnapshot::armyTotal),
        Codec.INT.optionalFieldOf("variants_defeated_mask", 0).forGetter(BattleSnapshot::variantsDefeatedMask),
        Codec.INT.optionalFieldOf("team_up_charge", 0).forGetter(BattleSnapshot::teamUpCharge),
        Codec.INT.optionalFieldOf("sky_mood", 0).forGetter(BattleSnapshot::skyMood),
        Codec.INT.optionalFieldOf("essence", 0).forGetter(BattleSnapshot::essence),
        Codec.INT.optionalFieldOf("vitality_lv", 0).forGetter(BattleSnapshot::vitalityLevel),
        Codec.INT.optionalFieldOf("might_lv", 0).forGetter(BattleSnapshot::mightLevel),
        Codec.INT.optionalFieldOf("endurance_lv", 0).forGetter(BattleSnapshot::enduranceLevel),
        Codec.INT.optionalFieldOf("command_lv", 0).forGetter(BattleSnapshot::commandLevel)
    ).apply(instance, BattleSnapshot::new));

    private static final Codec<IncursionWorldState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.INT.optionalFieldOf("phase", 0).forGetter(s -> s.phase.index()),
        Codec.INT.optionalFieldOf("recruited_mask", 0).forGetter(s -> s.recruitedMask),
        Codec.INT.optionalFieldOf("site_spawned_mask", 0).forGetter(s -> s.siteSpawnedMask),
        BlockPos.CODEC.listOf().optionalFieldOf("signal_sites", List.of()).forGetter(s -> s.signalSites),
        BlockPos.CODEC.optionalFieldOf("anchor_pos", BlockPos.ZERO).forGetter(s -> s.anchorPos),
        Codec.BOOL.optionalFieldOf("anchor_placed", false).forGetter(s -> s.anchorPlaced),
        Codec.INT.optionalFieldOf("run_counter", 0).forGetter(s -> s.runCounter),
        Codec.BOOL.optionalFieldOf("story_locked", true).forGetter(s -> s.storyLocked),
        Codec.BOOL.optionalFieldOf("prologue_done", false).forGetter(s -> s.prologueDone),
        BlockPos.CODEC.optionalFieldOf("prologue_center", BlockPos.ZERO).forGetter(s -> s.prologueCenter),
        Codec.INT.optionalFieldOf("last_choice", -1).forGetter(s -> s.lastDialogueChoice),
        BlockPos.CODEC.listOf().optionalFieldOf("rift_outposts", List.of()).forGetter(s -> s.riftOutposts),
        BATTLE_CODEC.optionalFieldOf("battle", BattleSnapshot.DEFAULT).forGetter(IncursionWorldState::snapshotBattle)
    ).apply(instance, IncursionWorldState::new));

    private record BattleSnapshot(
        boolean convergenceOpen,
        boolean pausedStandby,
        int stabilizerProgress,
        int earthBStaggeredMask,
        int megawarStage,
        int armyRemaining,
        int armyTotal,
        int variantsDefeatedMask,
        int teamUpCharge,
        int skyMood,
        int essence,
        int vitalityLevel,
        int mightLevel,
        int enduranceLevel,
        int commandLevel
    ) {
        static final BattleSnapshot DEFAULT = new BattleSnapshot(false, false, 0, 0, 1, 120, 120, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    public static final SavedDataType<IncursionWorldState> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath("incursion", "world_state"),
        IncursionWorldState::new,
        CODEC,
        DataFixTypes.LEVEL
    );

    private IncursionPhase phase = IncursionPhase.DORMANT;
    private int recruitedMask = 0;
    private int siteSpawnedMask = 0;
    private List<BlockPos> signalSites = new ArrayList<>();
    private List<BlockPos> riftOutposts = new ArrayList<>();
    private BlockPos anchorPos = BlockPos.ZERO;
    private boolean anchorPlaced = false;
    private boolean convergenceOpen = false;
    private boolean pausedStandby = false;
    private int stabilizerProgress = 0;
    private int earthBStaggeredMask = 0;
    private int megawarStage = 1;
    private int armyRemaining = 120;
    private int armyTotal = 120;
    private int variantsDefeatedMask = 0;
    private int teamUpCharge = 0;
    private int skyMood = 0;
    private int runCounter = 0;
    private boolean storyLocked = true;
    private boolean prologueDone = false;
    private BlockPos prologueCenter = BlockPos.ZERO;
    private int lastDialogueChoice = -1;
    private int essence = 0;
    private int vitalityLevel = 0;
    private int mightLevel = 0;
    private int enduranceLevel = 0;
    private int commandLevel = 0;

    public IncursionWorldState() {
    }

    private IncursionWorldState(
        int phaseIndex,
        int recruitedMask,
        int siteSpawnedMask,
        List<BlockPos> signalSites,
        BlockPos anchorPos,
        boolean anchorPlaced,
        int runCounter,
        boolean storyLocked,
        boolean prologueDone,
        BlockPos prologueCenter,
        int lastDialogueChoice,
        List<BlockPos> riftOutposts,
        BattleSnapshot battle
    ) {
        this.phase = IncursionPhase.byIndex(phaseIndex);
        this.recruitedMask = recruitedMask;
        this.siteSpawnedMask = siteSpawnedMask;
        this.signalSites = new ArrayList<>(signalSites);
        this.riftOutposts = new ArrayList<>(riftOutposts);
        this.anchorPos = anchorPos;
        this.anchorPlaced = anchorPlaced;
        this.runCounter = runCounter;
        this.storyLocked = storyLocked;
        this.prologueDone = prologueDone;
        this.prologueCenter = prologueCenter;
        this.lastDialogueChoice = lastDialogueChoice;
        this.convergenceOpen = battle.convergenceOpen();
        this.pausedStandby = battle.pausedStandby();
        this.stabilizerProgress = battle.stabilizerProgress();
        this.earthBStaggeredMask = battle.earthBStaggeredMask();
        this.megawarStage = battle.megawarStage();
        this.armyRemaining = battle.armyRemaining();
        this.armyTotal = battle.armyTotal();
        this.variantsDefeatedMask = battle.variantsDefeatedMask();
        this.teamUpCharge = battle.teamUpCharge();
        this.skyMood = battle.skyMood();
        this.essence = battle.essence();
        this.vitalityLevel = battle.vitalityLevel();
        this.mightLevel = battle.mightLevel();
        this.enduranceLevel = battle.enduranceLevel();
        this.commandLevel = battle.commandLevel();
    }

    private BattleSnapshot snapshotBattle() {
        return new BattleSnapshot(
            convergenceOpen,
            pausedStandby,
            stabilizerProgress,
            earthBStaggeredMask,
            megawarStage,
            armyRemaining,
            armyTotal,
            variantsDefeatedMask,
            teamUpCharge,
            skyMood,
            essence,
            vitalityLevel,
            mightLevel,
            enduranceLevel,
            commandLevel
        );
    }

    public static IncursionWorldState get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(TYPE);
    }

    public IncursionPhase getPhase() {
        return phase;
    }

    public void setPhase(IncursionPhase phase) {
        this.phase = phase;
        setDirty();
    }

    public int getRecruitedMask() {
        return recruitedMask;
    }

    public void setRecruitedMask(int mask) {
        this.recruitedMask = mask & ALL_PRIME_MASK;
        setDirty();
    }

    public void markHeroRecruited(int heroIndex) {
        this.recruitedMask |= (1 << heroIndex);
        setDirty();
    }

    public boolean isHeroRecruited(int heroIndex) {
        return (recruitedMask & (1 << heroIndex)) != 0;
    }

    public int getRecruitedCount() {
        return Integer.bitCount(recruitedMask & ALL_PRIME_MASK);
    }

    public boolean allPrimeRecruited() {
        return (recruitedMask & ALL_PRIME_MASK) == ALL_PRIME_MASK;
    }

    public boolean isSiteSpawned(int heroIndex) {
        return (siteSpawnedMask & (1 << heroIndex)) != 0;
    }

    public void markSiteSpawned(int heroIndex) {
        this.siteSpawnedMask |= (1 << heroIndex);
        setDirty();
    }

    public List<BlockPos> getSignalSites() {
        return signalSites;
    }

    public List<BlockPos> getRiftOutposts() {
        return riftOutposts;
    }

    public void addRiftOutpost(BlockPos pos) {
        if (riftOutposts.size() < 16) {
            riftOutposts.add(pos.immutable());
            setDirty();
        }
    }

    public void setSignalSites(List<BlockPos> sites) {
        this.signalSites = new ArrayList<>(sites);
        this.siteSpawnedMask = 0;
        setDirty();
    }

    public BlockPos getAnchorPos() {
        return anchorPos;
    }

    public void setAnchorPos(BlockPos anchorPos) {
        this.anchorPos = anchorPos.immutable();
        this.anchorPlaced = true;
        setDirty();
    }

    public boolean isAnchorPlaced() {
        return anchorPlaced;
    }

    public boolean isConvergenceOpen() {
        return convergenceOpen;
    }

    public void setConvergenceOpen(boolean convergenceOpen) {
        this.convergenceOpen = convergenceOpen;
        setDirty();
    }

    public boolean isPausedStandby() {
        return pausedStandby;
    }

    public void setPausedStandby(boolean pausedStandby) {
        if (this.pausedStandby != pausedStandby) {
            this.pausedStandby = pausedStandby;
            setDirty();
        }
    }

    public int getStabilizerProgress() {
        return stabilizerProgress;
    }

    public void setStabilizerProgress(int progress) {
        this.stabilizerProgress = Math.max(0, Math.min(100, progress));
        setDirty();
    }

    public int getEarthBStaggeredMask() {
        return earthBStaggeredMask;
    }

    public void markEarthBStaggered(int earthBIndex) {
        this.earthBStaggeredMask |= (1 << earthBIndex);
        setDirty();
    }

    public void setEarthBStaggeredMask(int mask) {
        this.earthBStaggeredMask = mask & ALL_EARTH_B_MASK;
        setDirty();
    }

    public boolean allEarthBStaggered() {
        return (earthBStaggeredMask & ALL_EARTH_B_MASK) == ALL_EARTH_B_MASK;
    }

    public int getMegawarStage() {
        return megawarStage;
    }

    public void setMegawarStage(int megawarStage) {
        this.megawarStage = megawarStage;
        setDirty();
    }

    public int getArmyRemaining() {
        return armyRemaining;
    }

    public void setArmyRemaining(int armyRemaining) {
        this.armyRemaining = Math.max(0, armyRemaining);
        setDirty();
    }

    public int getArmyTotal() {
        return armyTotal;
    }

    public void setArmyTotal(int armyTotal) {
        this.armyTotal = Math.max(1, armyTotal);
        setDirty();
    }

    public int getVariantsDefeatedMask() {
        return variantsDefeatedMask;
    }

    public void markVariantDefeated(int idx) {
        this.variantsDefeatedMask |= (1 << idx);
        setDirty();
    }

    public void setVariantsDefeatedMask(int mask) {
        this.variantsDefeatedMask = mask & ALL_VARIANTS_MASK;
        setDirty();
    }

    public boolean isVariantDefeated(int idx) {
        return (variantsDefeatedMask & (1 << idx)) != 0;
    }

    public boolean allVariantsDefeated() {
        return (variantsDefeatedMask & ALL_VARIANTS_MASK) == ALL_VARIANTS_MASK;
    }

    public int getTeamUpCharge() {
        return teamUpCharge;
    }

    public void setTeamUpCharge(int charge) {
        this.teamUpCharge = Math.max(0, Math.min(100, charge));
        setDirty();
    }

    public void addTeamUpCharge(int delta) {
        setTeamUpCharge(this.teamUpCharge + delta);
    }

    public int getSkyMood() {
        return skyMood;
    }

    public void setSkyMood(int skyMood) {
        this.skyMood = skyMood;
        setDirty();
    }

    public int getRunCounter() {
        return runCounter;
    }

    public boolean isStoryLocked() {
        return storyLocked;
    }

    public void setStoryLocked(boolean storyLocked) {
        this.storyLocked = storyLocked;
        setDirty();
    }

    public boolean isPrologueDone() {
        return prologueDone;
    }

    public void setPrologueDone(boolean prologueDone) {
        this.prologueDone = prologueDone;
        setDirty();
    }

    public BlockPos getPrologueCenter() {
        return prologueCenter;
    }

    public void setPrologueCenter(BlockPos prologueCenter) {
        this.prologueCenter = prologueCenter.immutable();
        setDirty();
    }

    public int getLastDialogueChoice() {
        return lastDialogueChoice;
    }

    public void setLastDialogueChoice(int lastDialogueChoice) {
        this.lastDialogueChoice = lastDialogueChoice;
        setDirty();
    }

    public int getEssence() {
        return essence;
    }

    public void addEssence(int delta) {
        this.essence = Math.max(0, this.essence + delta);
        setDirty();
    }

    public int getVitalityLevel() {
        return vitalityLevel;
    }

    public void setVitalityLevel(int lv) {
        this.vitalityLevel = Math.max(0, Math.min(10, lv));
        setDirty();
    }

    public int getMightLevel() {
        return mightLevel;
    }

    public void setMightLevel(int lv) {
        this.mightLevel = Math.max(0, Math.min(10, lv));
        setDirty();
    }

    public int getEnduranceLevel() {
        return enduranceLevel;
    }

    public void setEnduranceLevel(int lv) {
        this.enduranceLevel = Math.max(0, Math.min(10, lv));
        setDirty();
    }

    public int getCommandLevel() {
        return commandLevel;
    }

    public void setCommandLevel(int lv) {
        this.commandLevel = Math.max(0, Math.min(10, lv));
        setDirty();
    }

    public void incrementRunCounter() {
        this.runCounter++;
        setDirty();
    }

    public void resetAll() {
        this.phase = IncursionPhase.DORMANT;
        this.recruitedMask = 0;
        this.siteSpawnedMask = 0;
        this.signalSites.clear();
        this.riftOutposts.clear();
        this.anchorPos = BlockPos.ZERO;
        this.anchorPlaced = false;
        this.convergenceOpen = false;
        this.pausedStandby = false;
        this.stabilizerProgress = 0;
        this.earthBStaggeredMask = 0;
        this.megawarStage = 1;
        this.armyRemaining = 120;
        this.armyTotal = 120;
        this.variantsDefeatedMask = 0;
        this.teamUpCharge = 0;
        this.skyMood = 0;
        this.storyLocked = true;
        this.prologueDone = false;
        this.prologueCenter = BlockPos.ZERO;
        this.lastDialogueChoice = -1;
        setDirty();
    }
}

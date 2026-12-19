package net.mrqx.slashblade.maidpower.entity.ai.combat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import mods.flammpfeil.slashblade.capability.concentrationrank.ConcentrationRankCapabilityProvider;
import mods.flammpfeil.slashblade.capability.concentrationrank.IConcentrationRank;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.mrqx.slashblade.maidpower.config.TruePowerOfMaidCommonConfig;
import net.mrqx.slashblade.maidpower.event.MaidGuardHandler;
import net.mrqx.slashblade.maidpower.item.SlashBladeMaidBauble;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Per-maid transient runtime state for showcase SlashBlade combat.
 * Held directly on {@link EntityMaid} via {@link net.mrqx.slashblade.maidpower.entity.ISlashBladeMaid}.
 */
public class MaidBladeCombatContext {
    public static final int DEFAULT_APPROACH_TRICK_COOLDOWN = 60;
    public static final int DEFAULT_FLANK_TRICK_COOLDOWN = 50;
    public static final int DEFAULT_DODGE_TRICK_COOLDOWN = 40;
    private static final int RECENT_ROUTE_HISTORY_SIZE = 3;

    private CombatIntent intent = CombatIntent.APPROACH;
    private CombatIntent previousIntent = CombatIntent.APPROACH;

    @Nullable
    private String activeRouteId;
    private int stepIndex = 0;
    private long stepEnteredTick = 0L;
    private long nextInputTick = 0L;

    private long lastHitTick = -1000L;
    private int lastHitTargetId = -1;
    private boolean lastActionWhiffed = false;
    private long lastSlashTick = -1000L;

    private final Deque<String> recentRoutes = new ArrayDeque<>(RECENT_ROUTE_HISTORY_SIZE);

    private int strafeDirection = 1;
    private long orbitUntilTick = 0L;
    private long nextStrafeFlipTick = 0L;
    private long zanshinUntilTick = 0L;
    private long backstepUntilTick = 0L;
    private long dodgeUntilTick = 0L;
    private boolean pendingDashAfterBackstep = false;

    private int approachTrickCooldown = 0;
    private int flankTrickCooldown = 0;
    private int dodgeTrickCooldown = 0;

    private int jcChainRemaining = 0;
    private boolean jcRepositionPending = false;
    private int jcRepositionSide = 1;

    private boolean superJcWindupActive = false;
    private long superJcWindupUntilTick = 0L;

    private final Map<String, Long> mirageReadySinceTick = new HashMap<>();

    private long lastEnvScanTick = -100L;
    private int cachedNearbyEnemies = 0;
    @Nullable
    private Vec3 cachedThreatPos = null;
    private boolean cachedThreatActive = false;

    private long abilitiesCacheTick = Long.MIN_VALUE;
    @Nullable
    private MaidBladeAbilities cachedAbilities = null;

    @Nullable
    private BlockPos debugMoveTarget = null;
    @Nullable
    private String debugMoveLabel = null;
    private long debugMoveExpireTick = 0L;

    @Nullable
    private Random fixedSeedRandom = null;
    private long configuredSeed = 0L;

    public CombatIntent getIntent() {
        return intent;
    }

    public CombatIntent getPreviousIntent() {
        return previousIntent;
    }

    public void setIntent(CombatIntent newIntent) {
        if (this.intent != newIntent) {
            if (this.intent != CombatIntent.DODGE) {
                this.previousIntent = this.intent;
            }
            this.intent = newIntent;
        }
    }

    @Nullable
    public String getActiveRouteId() {
        return activeRouteId;
    }

    public void setActiveRouteId(@Nullable String activeRouteId) {
        this.activeRouteId = activeRouteId;
    }

    public int getStepIndex() {
        return stepIndex;
    }

    public void setStepIndex(int stepIndex) {
        this.stepIndex = stepIndex;
    }

    public long getStepEnteredTick() {
        return stepEnteredTick;
    }

    public void setStepEnteredTick(long stepEnteredTick) {
        this.stepEnteredTick = stepEnteredTick;
    }

    public long getNextInputTick() {
        return nextInputTick;
    }

    public void setNextInputTick(long nextInputTick) {
        this.nextInputTick = nextInputTick;
    }

    public long getLastHitTick() {
        return lastHitTick;
    }

    public int getLastHitTargetId() {
        return lastHitTargetId;
    }

    public void recordHit(long gameTime, int targetEntityId) {
        this.lastHitTick = gameTime;
        this.lastHitTargetId = targetEntityId;
        this.lastActionWhiffed = false;
    }

    public boolean wasLastActionWhiffed() {
        return lastActionWhiffed;
    }

    public void setLastActionWhiffed(boolean lastActionWhiffed) {
        this.lastActionWhiffed = lastActionWhiffed;
    }

    public long getLastSlashTick() {
        return lastSlashTick;
    }

    public void recordSlash(long gameTime) {
        this.lastSlashTick = gameTime;
    }

    public List<String> getRecentRoutes() {
        return new ArrayList<>(recentRoutes);
    }

    public void recordRecentRoute(String routeId) {
        if (routeId == null || routeId.isEmpty()) {
            return;
        }
        recentRoutes.addFirst(routeId);
        while (recentRoutes.size() > RECENT_ROUTE_HISTORY_SIZE) {
            recentRoutes.removeLast();
        }
    }

    public void clearActiveRoute() {
        this.activeRouteId = null;
        this.stepIndex = 0;
        this.stepEnteredTick = 0L;
    }

    public int getStrafeDirection() {
        return strafeDirection;
    }

    public void setStrafeDirection(int strafeDirection) {
        this.strafeDirection = strafeDirection >= 0 ? 1 : -1;
    }

    public void flipStrafeDirection() {
        this.strafeDirection = -this.strafeDirection;
    }

    public long getOrbitUntilTick() {
        return orbitUntilTick;
    }

    public void setOrbitUntilTick(long orbitUntilTick) {
        this.orbitUntilTick = orbitUntilTick;
    }

    public long getNextStrafeFlipTick() {
        return nextStrafeFlipTick;
    }

    public void setNextStrafeFlipTick(long nextStrafeFlipTick) {
        this.nextStrafeFlipTick = nextStrafeFlipTick;
    }

    public long getZanshinUntilTick() {
        return zanshinUntilTick;
    }

    public void setZanshinUntilTick(long zanshinUntilTick) {
        this.zanshinUntilTick = zanshinUntilTick;
    }

    public boolean isInZanshin(long gameTime) {
        return gameTime < zanshinUntilTick;
    }

    public long getBackstepUntilTick() {
        return backstepUntilTick;
    }

    public void setBackstepUntilTick(long backstepUntilTick) {
        this.backstepUntilTick = backstepUntilTick;
    }

    public long getDodgeUntilTick() {
        return dodgeUntilTick;
    }

    public void setDodgeUntilTick(long dodgeUntilTick) {
        this.dodgeUntilTick = dodgeUntilTick;
    }

    public boolean isPendingDashAfterBackstep() {
        return pendingDashAfterBackstep;
    }

    public void setPendingDashAfterBackstep(boolean pendingDashAfterBackstep) {
        this.pendingDashAfterBackstep = pendingDashAfterBackstep;
    }

    public int getApproachTrickCooldown() {
        return approachTrickCooldown;
    }

    public void setApproachTrickCooldown(int approachTrickCooldown) {
        this.approachTrickCooldown = Math.max(0, approachTrickCooldown);
    }

    public int getFlankTrickCooldown() {
        return flankTrickCooldown;
    }

    public void setFlankTrickCooldown(int flankTrickCooldown) {
        this.flankTrickCooldown = Math.max(0, flankTrickCooldown);
    }

    public int getDodgeTrickCooldown() {
        return dodgeTrickCooldown;
    }

    public void setDodgeTrickCooldown(int dodgeTrickCooldown) {
        this.dodgeTrickCooldown = Math.max(0, dodgeTrickCooldown);
    }

    public void tickTrickCooldowns(int decrement) {
        if (approachTrickCooldown > 0) {
            approachTrickCooldown = Math.max(0, approachTrickCooldown - decrement);
        }
        if (flankTrickCooldown > 0) {
            flankTrickCooldown = Math.max(0, flankTrickCooldown - decrement);
        }
        if (dodgeTrickCooldown > 0) {
            dodgeTrickCooldown = Math.max(0, dodgeTrickCooldown - decrement);
        }
    }

    public void resetTrickCooldowns() {
        this.approachTrickCooldown = 0;
        this.flankTrickCooldown = 0;
        this.dodgeTrickCooldown = 0;
    }

    public int getJcChainRemaining() {
        return jcChainRemaining;
    }

    public void setJcChainRemaining(int jcChainRemaining) {
        this.jcChainRemaining = Math.max(0, jcChainRemaining);
    }

    public boolean isJcRepositionPending() {
        return jcRepositionPending;
    }

    public void setJcRepositionPending(boolean jcRepositionPending) {
        this.jcRepositionPending = jcRepositionPending;
    }

    public int nextJcRepositionSide() {
        jcRepositionSide = -jcRepositionSide;
        return jcRepositionSide;
    }

    public boolean isSuperJcWindupActive() {
        return superJcWindupActive;
    }

    public long getSuperJcWindupUntilTick() {
        return superJcWindupUntilTick;
    }

    public void startSuperJcWindup(long untilTick) {
        this.superJcWindupActive = true;
        this.superJcWindupUntilTick = untilTick;
    }

    public void clearSuperJcWindup() {
        this.superJcWindupActive = false;
        this.superJcWindupUntilTick = 0L;
    }

    public long getOrMarkMirageReadySince(String counterKey, long gameTime) {
        return mirageReadySinceTick.computeIfAbsent(counterKey, k -> gameTime);
    }

    public void clearMirageReady(String counterKey) {
        mirageReadySinceTick.remove(counterKey);
    }

    public long getLastEnvScanTick() {
        return lastEnvScanTick;
    }

    public int getCachedNearbyEnemies() {
        return cachedNearbyEnemies;
    }

    @Nullable
    public Vec3 getCachedThreatPos() {
        return cachedThreatPos;
    }

    public boolean isCachedThreatActive() {
        return cachedThreatActive;
    }

    public void updateEnvScan(long gameTime, int nearbyEnemies, boolean threatActive, @Nullable Vec3 threatPos) {
        this.lastEnvScanTick = gameTime;
        this.cachedNearbyEnemies = nearbyEnemies;
        this.cachedThreatActive = threatActive;
        this.cachedThreatPos = threatPos;
    }

    public void setDebugMoveTarget(@Nullable BlockPos target, @Nullable String label, long expireTick) {
        this.debugMoveTarget = target;
        this.debugMoveLabel = label;
        this.debugMoveExpireTick = expireTick;
    }

    @Nullable
    public BlockPos getDebugMoveTarget(long gameTime) {
        if (debugMoveTarget == null || gameTime > debugMoveExpireTick) {
            return null;
        }
        return debugMoveTarget;
    }

    @Nullable
    public String getDebugMoveLabel() {
        return debugMoveLabel;
    }

    public Random getCombatRandom(EntityMaid maid) {
        long seed = TruePowerOfMaidCommonConfig.DEBUG_FIXED_SEED.get();
        if (seed != 0L) {
            if (fixedSeedRandom == null || configuredSeed != seed) {
                configuredSeed = seed;
                fixedSeedRandom = new Random(seed ^ maid.getUUID().getMostSignificantBits());
            }
            return fixedSeedRandom;
        }
        fixedSeedRandom = null;
        configuredSeed = 0L;
        return new Random(maid.getRandom().nextLong());
    }

    public MaidBladeAbilities getAbilities(EntityMaid maid) {
        long now = maid.level().getGameTime();
        if (cachedAbilities != null && abilitiesCacheTick == now) {
            return cachedAbilities;
        }
        cachedAbilities = computeAbilities(maid, now);
        abilitiesCacheTick = now;
        return cachedAbilities;
    }

    private static MaidBladeAbilities computeAbilities(EntityMaid maid, long now) {
        int favorability = maid.getFavorabilityManager().getLevel();
        int rankLevel = maid.getCapability(ConcentrationRankCapabilityProvider.RANK_POINT)
            .map(cr -> cr.getRank(now).level)
            .orElse(IConcentrationRank.ConcentrationRanks.NONE.level);
        boolean truePower = SlashBladeMaidBauble.TruePower.checkBauble(maid);
        boolean ubw = SlashBladeMaidBauble.UnlimitedBladeWorks.checkBauble(maid);
        boolean powerSoul = SlashBladeMaidBauble.Power.checkBauble(maid);
        boolean basePowered = truePower
            || ubw
            || (powerSoul && favorability >= 3)
            || rankLevel >= IConcentrationRank.ConcentrationRanks.SSS.level
            || maid.hasEffect(MobEffects.DAMAGE_BOOST)
            || maid.hasEffect(MobEffects.HUNGER);

        boolean powered = basePowered;
        ISlashBladeState state = maid.getMainHandItem().getCapability(ItemSlashBlade.BLADESTATE).orElse(null);
        if (state != null) {
            SlashBladeEvent.PowerBladeEvent powerEvent = new SlashBladeEvent.PowerBladeEvent(
                maid.getMainHandItem(), state, maid, basePowered
            );
            MinecraftForge.EVENT_BUS.post(powerEvent);
            powered = powerEvent.isPowered();
        }

        return MaidBladeAbilities.builder()
            .comboB(SlashBladeMaidBauble.ComboB.checkBauble(maid))
            .comboC(SlashBladeMaidBauble.ComboC.checkBauble(maid))
            .rapidSlash(SlashBladeMaidBauble.RapidSlash.checkBauble(maid))
            .airCombo(SlashBladeMaidBauble.AirCombo.checkBauble(maid))
            .mirageBlade(SlashBladeMaidBauble.MirageBlade.checkBauble(maid))
            .trick(SlashBladeMaidBauble.Trick.checkBauble(maid))
            .power(powerSoul)
            .judgementCut(SlashBladeMaidBauble.JudgementCut.checkBauble(maid))
            .justJudgementCut(SlashBladeMaidBauble.JustJudgementCut.checkBauble(maid))
            .voidSlash(SlashBladeMaidBauble.VoidSlash.checkBauble(maid))
            .guard(SlashBladeMaidBauble.Guard.checkBauble(maid))
            .truePower(truePower)
            .unlimitedBladeWorks(ubw)
            .favorabilityLevel(favorability)
            .powered(powered)
            .rankLevel(rankLevel)
            .riding(maid.isPassenger())
            .sitting(maid.isMaidInSittingPose())
            .guarding(MaidGuardHandler.isGuarding(maid))
            .build();
    }

    public void resetOnCombatEnd() {
        clearActiveRoute();
        this.intent = CombatIntent.APPROACH;
        this.previousIntent = CombatIntent.APPROACH;
        this.pendingDashAfterBackstep = false;
        this.jcChainRemaining = 0;
        this.jcRepositionPending = false;
        clearSuperJcWindup();
    }
}

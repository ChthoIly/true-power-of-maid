package net.mrqx.slashblade.maidpower.entity.ai.combat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.google.common.collect.ImmutableMap;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.util.AdvancementHelper;
import mods.flammpfeil.slashblade.util.AttackManager;
import mods.flammpfeil.slashblade.util.KnockBacks;
import mods.flammpfeil.slashblade.util.TargetSelector;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.NearestVisibleLivingEntities;
import net.mrqx.sbr_core.utils.MrqxSlayerStyleArts;
import net.mrqx.sbr_core.utils.SlashBladeAttackUtils;
import net.mrqx.slashblade.maidpower.config.TruePowerOfMaidCommonConfig;
import net.mrqx.slashblade.maidpower.entity.ISlashBladeMaid;
import net.mrqx.slashblade.maidpower.entity.ai.MaidMirageBladeBehavior;
import net.mrqx.truepower.util.JustSlashArtManager;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * Persistent combo-route execution behavior for SHOWCASE combat style.
 * Replaces the fixed-cadence OneShot attack loop with per-tick combo window tracking,
 * route choreography, hit confirmation, zanshin pauses, and post-finisher variety.
 */
public class MaidBladeCombatBehavior extends Behavior<EntityMaid> {
    private static final RoutePlanner PLANNER = new RoutePlanner();
    private static final int ENV_SCAN_INTERVAL_TICKS = 5;

    public MaidBladeCombatBehavior() {
        super(ImmutableMap.of(
            MemoryModuleType.LOOK_TARGET, MemoryStatus.REGISTERED,
            MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_PRESENT,
            MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES, MemoryStatus.REGISTERED
        ), 1200);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        if (!TruePowerOfMaidCommonConfig.isShowcaseStyle()) {
            return false;
        }
        if (!SlashBladeAttackUtils.isHoldingSlashBlade(maid)) {
            return false;
        }
        Optional<LivingEntity> targetOpt = maid.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET);
        return targetOpt.isPresent() && targetOpt.get().isAlive();
    }

    @Override
    protected boolean canStillUse(ServerLevel level, EntityMaid maid, long gameTime) {
        return checkExtraStartConditions(level, maid);
    }

    @Override
    protected void stop(ServerLevel level, EntityMaid maid, long gameTime) {
        if (maid instanceof ISlashBladeMaid slashBladeMaid) {
            slashBladeMaid.getCombatContext().resetOnCombatEnd();
        }
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid maid, long gameTime) {
        if (!(maid instanceof ISlashBladeMaid slashBladeMaid)) {
            return;
        }
        LivingEntity target = maid.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        if (target == null || !target.isAlive()) {
            return;
        }

        MaidBladeCombatContext context = slashBladeMaid.getCombatContext();
        MaidBladeAbilities abilities = context.getAbilities(maid);
        if (abilities.guarding() && !abilities.truePower()) {
            return;
        }

        ISlashBladeState state = maid.getMainHandItem().getCapability(ItemSlashBlade.BLADESTATE).orElse(null);
        if (state == null) {
            return;
        }
        state.setTargetEntityId(target);

        double reach = TargetSelector.getResolvedReach(maid);
        double distance = maid.distanceTo(target);
        boolean targetVisible = isTargetVisible(maid, target);
        if (!targetVisible && distance > reach) {
            return;
        }

        // Pause combo attacks during Super Judgement Cut wind-up
        if (context.isSuperJcWindupActive()) {
            faceTarget(maid, target);
            return;
        }

        Map.Entry<Integer, ResourceLocation> resolved = state.resolvCurrentComboStateTicks(maid);
        int elapsedTicks = resolved.getKey();
        ResourceLocation currentId = resolved.getValue();
        Random rng = context.getCombatRandom(maid);

        // Refresh throttled nearby enemy count every 5 ticks
        refreshNearbyEnemyCount(level, maid, reach, context, gameTime);

        // Zanshin sheath hold
        if (context.isInZanshin(gameTime)) {
            faceTarget(maid, target);
            return;
        }

        // Ongoing Judgement Cut multi-cast chain
        if (context.getJcChainRemaining() > 0) {
            tickJudgementCutChain(maid, state, target, abilities, context, currentId, gameTime);
            return;
        }

        // Active route takes precedence over footwork transitions once started
        ComboRoute activeRoute = RouteLibrary.byId(context.getActiveRouteId()).orElse(null);
        if (activeRoute != null) {
            tickActiveRoute(level, maid, slashBladeMaid, state, target, abilities, context, activeRoute, currentId, elapsedTicks, distance, reach, gameTime, rng);
            return;
        }

        // Yield to active non-attack footwork intents while no route is running
        CombatIntent intent = context.getIntent();
        if (intent == CombatIntent.DODGE
            || intent == CombatIntent.BACKSTEP
            || intent == CombatIntent.FLANK
            || intent == CombatIntent.ORBIT
            || intent == CombatIntent.CHASE_AIR) {
            return;
        }

        // Wait for legal cancel point and input cadence before starting a new route
        if (gameTime < context.getNextInputTick() || !BladeMoves.isLegalCancelPoint(maid, currentId)) {
            return;
        }

        CombatSituation situation = buildSituation(maid, target, abilities, context, distance, reach);

        // Forced dash follow-up after a backstep
        if (context.isPendingDashAfterBackstep()) {
            context.setPendingDashAfterBackstep(false);
            if (abilities.rapidSlash() && maid.onGround() && !abilities.riding() && !abilities.sitting()) {
                String dashId = abilities.powered() ? "D-RR" : "D-R";
                Optional<ComboRoute> dashRoute = RouteLibrary.byId(dashId);
                if (dashRoute.isPresent()) {
                    startRoute(level, maid, slashBladeMaid, state, target, abilities, context, dashRoute.get(), currentId, elapsedTicks, distance, reach, gameTime, rng);
                    return;
                }
            }
        }

        Optional<ComboRoute> chosen = PLANNER.selectRoute(abilities, situation, context.getRecentRoutes(), rng);
        if (chosen.isPresent()) {
            startRoute(level, maid, slashBladeMaid, state, target, abilities, context, chosen.get(), currentId, elapsedTicks, distance, reach, gameTime, rng);
            return;
        }

        // Long-range fallback when out of melee reach and no dash route was selected
        if (distance > reach * 1.25) {
            if (!maid.onGround() && maid.getY() - target.getY() > 4.0) {
                SlashBladeAttackUtils.tryAerialCleave(maid, state);
                context.setNextInputTick(gameTime + 4);
                return;
            }
            if (abilities.judgementCut()
                && JustSlashArtManager.getJustCooldown(maid) <= 0
                && distance <= Math.max(reach * 4.5, 14.0)) {
                faceTarget(maid, target);
                JustSlashArtManager.resetJustCount(maid);
                if (SlashBladeAttackUtils.doSlashArts(maid, state, target, abilities.justJudgementCut())) {
                    int remaining = abilities.maxJustJudgementCutCount() - 1;
                    if (remaining > 0) {
                        context.setJcChainRemaining(remaining);
                        context.setJcRepositionPending(abilities.canUseTrick() && TruePowerOfMaidCommonConfig.FOOTWORK_FLANK.get());
                    }
                    context.setNextInputTick(gameTime + 4);
                    return;
                }
            }
            context.setIntent(CombatIntent.APPROACH);
        }
    }

    private void startRoute(
        ServerLevel level,
        EntityMaid maid,
        ISlashBladeMaid slashBladeMaid,
        ISlashBladeState state,
        LivingEntity target,
        MaidBladeAbilities abilities,
        MaidBladeCombatContext context,
        ComboRoute route,
        ResourceLocation currentId,
        int elapsedTicks,
        double distance,
        double reach,
        long gameTime,
        Random rng
    ) {
        context.setActiveRouteId(route.id());
        context.setStepIndex(0);
        context.setStepEnteredTick(gameTime);
        context.recordRecentRoute(route.id());
        context.setLastActionWhiffed(false);
        context.setIntent(CombatIntent.PRESSURE);
        tickActiveRoute(level, maid, slashBladeMaid, state, target, abilities, context, route, currentId, elapsedTicks, distance, reach, gameTime, rng);
    }

    private void tickActiveRoute(
        ServerLevel level,
        EntityMaid maid,
        ISlashBladeMaid slashBladeMaid,
        ISlashBladeState state,
        LivingEntity target,
        MaidBladeAbilities abilities,
        MaidBladeCombatContext context,
        ComboRoute route,
        ResourceLocation currentId,
        int elapsedTicks,
        double distance,
        double reach,
        long gameTime,
        Random rng
    ) {
        int stepIdx = context.getStepIndex();
        List<RouteStep> steps = route.steps();
        if (stepIdx >= steps.size()) {
            long sinceFinal = gameTime - context.getStepEnteredTick();
            if (BladeMoves.isLegalCancelPoint(maid, currentId) || sinceFinal > 55) {
                onRouteCompleted(maid, state, target, abilities, context, route, currentId, distance, reach, gameTime, rng);
            }
            return;
        }

        RouteStep step = steps.get(stepIdx);
        long sinceStep = gameTime - context.getStepEnteredTick();

        // Timeout protection against cancelled or redirected combo states
        if (sinceStep > step.timeoutTicks()) {
            context.clearActiveRoute();
            context.setIntent(distance > reach ? CombatIntent.APPROACH : CombatIntent.PRESSURE);
            return;
        }

        // Move-aware whiff detection (only after the active move's minimum wind-up window)
        if (step.checkWhiff() && stepIdx > 0) {
            int minWhiffTicks = BladeMoves.getMinWhiffTicks(currentId);
            if (sinceStep >= minWhiffTicks
                && context.getLastHitTick() < context.getStepEnteredTick()
                && distance > reach * 1.35) {
                context.setLastActionWhiffed(true);
                context.clearActiveRoute();
                context.setIntent(CombatIntent.APPROACH);
                return;
            }
        }

        switch (step.inputType()) {
            case FORCE_START -> handleForceStart(maid, slashBladeMaid, state, target, context, step, stepIdx, currentId, gameTime, rng);
            case WAIT_FOR_STATE -> handleWaitForState(context, step, currentId, elapsedTicks, sinceStep, gameTime, rng);
            case PROGRESS -> handleProgress(maid, slashBladeMaid, state, target, abilities, context, step, currentId, gameTime, rng);
            case HIT_CONFIRM_START -> handleHitConfirmStart(maid, state, target, context, step, currentId, elapsedTicks, distance, reach, gameTime, rng);
            case SLASH_ART -> handleSlashArtStep(maid, state, target, abilities, context, step, currentId, gameTime, rng);
            case VOID_SLASH -> handleVoidSlashStep(maid, state, target, abilities, context, currentId, sinceStep, gameTime, rng);
            case ZANSHIN -> handleZanshinStep(maid, target, context, step, currentId, sinceStep, gameTime);
            case TRICK_FLANK -> handleTrickFlankStep(maid, target, context, currentId, gameTime, rng);
            case TRICK_APPROACH -> handleTrickApproachStep(maid, target, context, currentId, gameTime);
            case TRICK_DOWN -> handleTrickDownStep(maid, context, gameTime);
            case BACKSTEP -> handleBackstepStep(maid, target, context, currentId, sinceStep, gameTime);
            case MIRAGE_ART -> handleMirageArtStep(maid, target, context, step, gameTime);
        }
    }

    private void handleForceStart(
        EntityMaid maid,
        ISlashBladeMaid slashBladeMaid,
        ISlashBladeState state,
        LivingEntity target,
        MaidBladeCombatContext context,
        RouteStep step,
        int stepIdx,
        ResourceLocation currentId,
        long gameTime,
        Random rng
    ) {
        if (gameTime < context.getNextInputTick()) {
            return;
        }
        if (!BladeMoves.isLegalCancelPoint(maid, currentId)) {
            return;
        }
        ResourceLocation targetMove = BladeMoves.byKey(step.targetMoveKey());
        if (targetMove == null) {
            context.clearActiveRoute();
            return;
        }
        if (BladeMoves.AERIAL_CLEAVE.equals(targetMove) && maid.onGround()) {
            context.clearActiveRoute();
            return;
        }
        if (!slashBladeMaid.canUseCombo(targetMove)) {
            context.clearActiveRoute();
            return;
        }
        if (stepIdx == 0) {
            JustSlashArtManager.resetJustCount(maid);
        }
        faceTarget(maid, target);
        state.updateComboSeq(maid, targetMove);
        advanceStep(context, gameTime, 1 + rng.nextInt(3));
    }

    private void handleWaitForState(
        MaidBladeCombatContext context,
        RouteStep step,
        ResourceLocation currentId,
        int elapsedTicks,
        long sinceStep,
        long gameTime,
        Random rng
    ) {
        ResourceLocation expected = BladeMoves.byKey(step.targetMoveKey());
        if (expected == null) {
            advanceStep(context, gameTime, 0);
            return;
        }
        if (expected.equals(currentId)) {
            // For D-RR waiting for rapid_slash_quick -> rapid_slash, ensure at least 2 ticks elapsed or state restarted
            if (!BladeMoves.RAPID_SLASH.equals(expected) || sinceStep >= 2 || elapsedTicks <= 4) {
                advanceStep(context, gameTime, rng.nextInt(2));
            }
            return;
        }
        if (BladeMoves.isNoneOrStandby(currentId) && sinceStep >= 4) {
            context.clearActiveRoute();
        }
    }

    private void handleProgress(
        EntityMaid maid,
        ISlashBladeMaid slashBladeMaid,
        ISlashBladeState state,
        LivingEntity target,
        MaidBladeAbilities abilities,
        MaidBladeCombatContext context,
        RouteStep step,
        ResourceLocation currentId,
        long gameTime,
        Random rng
    ) {
        ResourceLocation expected = BladeMoves.byKey(step.targetMoveKey());
        if (BladeMoves.RAPID_SLASH_QUICK.equals(expected) && !abilities.powered()) {
            advanceStep(context, gameTime, 4);
            return;
        }
        if (expected != null && isExpectedMoveSatisfied(expected, currentId)) {
            advanceStep(context, gameTime, rng.nextInt(2));
            return;
        }
        if (BladeMoves.isNoneOrStandby(currentId)) {
            context.clearActiveRoute();
            return;
        }
        if (gameTime < context.getNextInputTick()) {
            return;
        }
        ComboState current = BladeMoves.resolve(currentId);
        if (current == null) {
            context.clearActiveRoute();
            return;
        }
        ResourceLocation nextLoc = current.getNext(maid);
        if (currentId.equals(nextLoc)) {
            // Window not open yet
            return;
        }
        if (BladeMoves.NONE.equals(nextLoc)) {
            context.clearActiveRoute();
            return;
        }
        // Optional powered follow-up step (e.g. SP-IAI rapid_slash_quick): skip cleanly when unpowered
        if (BladeMoves.RAPID_SLASH_QUICK.equals(expected) && !BladeMoves.RAPID_SLASH_QUICK.equals(nextLoc)) {
            advanceStep(context, gameTime, 1);
            return;
        }
        if (!slashBladeMaid.canProgressCombo(target, currentId, nextLoc)) {
            context.clearActiveRoute();
            return;
        }
        faceTarget(maid, target);
        state.progressCombo(maid);
        advanceStep(context, gameTime, 1 + rng.nextInt(3));
    }

    private static boolean isExpectedMoveSatisfied(ResourceLocation expected, ResourceLocation actual) {
        if (expected.equals(actual)) {
            return true;
        }
        // When powered, combo_a3 naturally branches to combo_a4_ex instead of combo_a4
        return BladeMoves.COMBO_A4.equals(expected) && BladeMoves.COMBO_A4_EX.equals(actual);
    }

    private void handleHitConfirmStart(
        EntityMaid maid,
        ISlashBladeState state,
        LivingEntity target,
        MaidBladeCombatContext context,
        RouteStep step,
        ResourceLocation currentId,
        int elapsedTicks,
        double distance,
        double reach,
        long gameTime,
        Random rng
    ) {
        ResourceLocation targetMove = BladeMoves.byKey(step.targetMoveKey());
        if (targetMove == null) {
            context.clearActiveRoute();
            return;
        }
        if (BladeMoves.RAPID_SLASH.equals(currentId)) {
            boolean hitConfirmed = context.getLastHitTick() >= context.getStepEnteredTick();
            if (hitConfirmed || (distance <= reach * 1.25 && elapsedTicks >= 3)) {
                List<Entity> hits = AttackManager.areaAttack(maid, KnockBacks.toss.action, 0.44f, true, true, true);
                if (!hits.isEmpty() || hitConfirmed) {
                    faceTarget(maid, target);
                    state.updateComboSeq(maid, targetMove);
                    if (BladeMoves.RISING_STAR.equals(targetMove)) {
                        AdvancementHelper.grantCriterion(maid, AdvancementHelper.ADVANCEMENT_RISING_STAR);
                    }
                    advanceStep(context, gameTime, 2 + rng.nextInt(2));
                }
            }
            return;
        }
        if (BladeMoves.isEndOrSheathState(currentId)) {
            context.clearActiveRoute();
        }
    }

    private void handleSlashArtStep(
        EntityMaid maid,
        ISlashBladeState state,
        LivingEntity target,
        MaidBladeAbilities abilities,
        MaidBladeCombatContext context,
        RouteStep step,
        ResourceLocation currentId,
        long gameTime,
        Random rng
    ) {
        if (!BladeMoves.isLegalCancelPoint(maid, currentId) && !BladeMoves.isFinisherState(currentId)) {
            return;
        }
        if (!abilities.judgementCut() || JustSlashArtManager.getJustCooldown(maid) > 0) {
            advanceStep(context, gameTime, 1);
            return;
        }
        faceTarget(maid, target);
        JustSlashArtManager.resetJustCount(maid);
        if (SlashBladeAttackUtils.doSlashArts(maid, state, target, abilities.justJudgementCut())) {
            int chain = Math.min(step.repeatCount(), abilities.maxJustJudgementCutCount()) - 1;
            if (chain > 0) {
                context.setJcChainRemaining(chain);
                context.setJcRepositionPending(abilities.canUseTrick() && TruePowerOfMaidCommonConfig.FOOTWORK_FLANK.get());
            }
        }
        advanceStep(context, gameTime, 2 + rng.nextInt(2));
    }

    private void handleVoidSlashStep(
        EntityMaid maid,
        ISlashBladeState state,
        LivingEntity target,
        MaidBladeAbilities abilities,
        MaidBladeCombatContext context,
        ResourceLocation currentId,
        long sinceStep,
        long gameTime,
        Random rng
    ) {
        if (sinceStep == 0) {
            if (!BladeMoves.isLegalCancelPoint(maid, currentId)) {
                return;
            }
            CompoundTag data = maid.getPersistentData();
            if (!abilities.voidSlash() || !maid.onGround() || data.getInt(SlashBladeAttackUtils.VOID_SLASH_COUNTER_KEY) > 0) {
                advanceStep(context, gameTime, 1);
                return;
            }
            faceTarget(maid, target);
            if (abilities.isPowerful() && maid.distanceTo(target) > TargetSelector.getResolvedReach(maid)) {
                MaidTrickArts.trySafeTrickNearTarget(maid, target, context, true);
            }
            SlashBladeAttackUtils.voidSlash(maid, state, target, false);
            data.putInt(SlashBladeAttackUtils.VOID_SLASH_COUNTER_KEY, 1000);
            return;
        }
        faceTarget(maid, target);
        // Wait for Void Slash pull/stun to finish before firing AoE follow-up (e.g. Heavy Rain)
        if ((sinceStep >= 18 && BladeMoves.isEndOrSheathState(currentId)) || sinceStep >= 45) {
            advanceStep(context, gameTime, 2 + rng.nextInt(2));
        }
    }

    private void handleTrickFlankStep(
        EntityMaid maid,
        LivingEntity target,
        MaidBladeCombatContext context,
        ResourceLocation currentId,
        long gameTime,
        Random rng
    ) {
        if (!BladeMoves.isLegalCancelPoint(maid, currentId)) {
            return;
        }
        int side = rng.nextBoolean() ? 1 : -1;
        MaidTrickArts.tryFlankBehind(maid, target, context, side);
        advanceStep(context, gameTime, 3);
    }

    private void handleTrickApproachStep(
        EntityMaid maid,
        LivingEntity target,
        MaidBladeCombatContext context,
        ResourceLocation currentId,
        long gameTime
    ) {
        if (!BladeMoves.isLegalCancelPoint(maid, currentId)) {
            return;
        }
        MaidTrickArts.tryApproachTrick(maid, target, context);
        advanceStep(context, gameTime, 4);
    }

    private void handleTrickDownStep(
        EntityMaid maid,
        MaidBladeCombatContext context,
        long gameTime
    ) {
        if (!maid.onGround()) {
            MaidTrickArts.tryTrickDown(maid, context);
        }
        advanceStep(context, gameTime, 3);
    }

    private void handleBackstepStep(
        EntityMaid maid,
        LivingEntity target,
        MaidBladeCombatContext context,
        ResourceLocation currentId,
        long sinceStep,
        long gameTime
    ) {
        if (sinceStep == 0) {
            if (!BladeMoves.JUDGEMENT_CUT.equals(currentId)) {
                MaidTrickArts.tryBackstep(maid, target, context);
            }
            return;
        }
        faceTarget(maid, target);
        if ((maid.onGround() && sinceStep >= 4) || sinceStep >= 10) {
            advanceStep(context, gameTime, 1);
        }
    }

    private void handleZanshinStep(
        EntityMaid maid,
        LivingEntity target,
        MaidBladeCombatContext context,
        RouteStep step,
        ResourceLocation currentId,
        long sinceStep,
        long gameTime
    ) {
        faceTarget(maid, target);
        if (sinceStep >= step.durationTicks() || (sinceStep >= 8 && BladeMoves.isNoneOrStandby(currentId))) {
            advanceStep(context, gameTime, 1);
        }
    }

    private void handleMirageArtStep(
        EntityMaid maid,
        LivingEntity target,
        MaidBladeCombatContext context,
        RouteStep step,
        long gameTime
    ) {
        MaidMirageBladeBehavior.tryCast(maid, target, step.mirageArt());
        advanceStep(context, gameTime, 1);
    }

    private void tickJudgementCutChain(
        EntityMaid maid,
        ISlashBladeState state,
        LivingEntity target,
        MaidBladeAbilities abilities,
        MaidBladeCombatContext context,
        ResourceLocation currentId,
        long gameTime
    ) {
        if (JustSlashArtManager.getJustCooldown(maid) > 0) {
            context.setJcChainRemaining(0);
            context.setJcRepositionPending(false);
            return;
        }
        // Wait while TrickDodge's 2-tick position settle counter is active
        if (MaidTrickArts.isAvoidSettleActive(maid)) {
            faceTarget(maid, target);
            return;
        }
        if (!BladeMoves.isLegalCancelPoint(maid, currentId) && !BladeMoves.isJudgementCutState(currentId)) {
            return;
        }
        if (gameTime < context.getNextInputTick()) {
            return;
        }
        // Reposition to another side of the target between chained Just Judgement Cuts (Plan 7.2)
        if (context.isJcRepositionPending()) {
            context.setJcRepositionPending(false);
            if (MaidTrickArts.tryFlankSideForJc(maid, target, context, context.nextJcRepositionSide())) {
                context.setNextInputTick(gameTime + 3);
                return;
            }
        }
        faceTarget(maid, target);
        if (SlashBladeAttackUtils.doSlashArts(maid, state, target, true)) {
            int remaining = context.getJcChainRemaining() - 1;
            context.setJcChainRemaining(remaining);
            context.setJcRepositionPending(remaining > 0 && abilities.canUseTrick() && TruePowerOfMaidCommonConfig.FOOTWORK_FLANK.get());
            context.setNextInputTick(gameTime + (abilities.truePower() ? 3 : 5));
        } else {
            context.setJcChainRemaining(0);
            context.setJcRepositionPending(false);
        }
    }

    private void onRouteCompleted(
        EntityMaid maid,
        ISlashBladeState state,
        LivingEntity target,
        MaidBladeAbilities abilities,
        MaidBladeCombatContext context,
        ComboRoute route,
        ResourceLocation currentId,
        double distance,
        double reach,
        long gameTime,
        Random rng
    ) {
        context.clearActiveRoute();

        // Launcher routes immediately hand off to aerial combo selection without pausing
        if (route.category() == ComboRoute.Category.LAUNCHER) {
            context.setIntent(CombatIntent.PRESSURE);
            context.setNextInputTick(gameTime + 1);
            return;
        }

        // Weighted post-finisher decision (Plan 5.6)
        boolean bigFinisher = route.endsWithBigFinisher() || BladeMoves.isBigFinisher(currentId);
        double jcWeight = (abilities.judgementCut() && JustSlashArtManager.getJustCooldown(maid) <= 0) ? 1.0 : 0.0;
        double backstepWeight = (abilities.canMoveFreely()
            && maid.onGround()
            && TruePowerOfMaidCommonConfig.FOOTWORK_BACKSTEP.get()
            && !BladeMoves.JUDGEMENT_CUT.equals(currentId)
            && (abilities.rapidSlash() || abilities.judgementCut())) ? 0.85 : 0.0;
        double flankWeight = (abilities.canUseTrick()
            && TruePowerOfMaidCommonConfig.FOOTWORK_FLANK.get()
            && context.getFlankTrickCooldown() <= 0) ? 0.90 : 0.0;
        double launchWeight = (abilities.airCombo()
            && maid.onGround()
            && !abilities.riding()
            && !abilities.sitting()
            && distance <= reach * 1.25) ? 0.65 : 0.0;
        double orbitWeight = (abilities.canMoveFreely() && TruePowerOfMaidCommonConfig.FOOTWORK_ORBIT.get()) ? 0.95 : 0.0;
        double reengageWeight = 0.60;

        double nonZanshinTotal = jcWeight + backstepWeight + flankWeight + launchWeight + orbitWeight + reengageWeight;
        double configuredZanshin = TruePowerOfMaidCommonConfig.ZANSHIN_CHANCE.get();
        double zanshinWeight;
        if (bigFinisher && configuredZanshin > 0.0) {
            // Ensure zanshin share is at least configuredZanshin (default 0.30) after big finishers
            double clamped = Math.min(0.85, configuredZanshin);
            zanshinWeight = (clamped / (1.0 - clamped)) * Math.max(nonZanshinTotal, 1.0);
        } else {
            zanshinWeight = 0.20 * nonZanshinTotal;
        }

        double total = nonZanshinTotal + zanshinWeight;
        double roll = rng.nextDouble() * total;

        if (roll < jcWeight) {
            faceTarget(maid, target);
            JustSlashArtManager.resetJustCount(maid);
            if (SlashBladeAttackUtils.doSlashArts(maid, state, target, abilities.justJudgementCut())) {
                int remaining = abilities.maxJustJudgementCutCount() - 1;
                if (remaining > 0) {
                    context.setJcChainRemaining(remaining);
                    context.setJcRepositionPending(abilities.canUseTrick() && TruePowerOfMaidCommonConfig.FOOTWORK_FLANK.get());
                }
                context.setNextInputTick(gameTime + 4);
                return;
            }
        }
        roll -= jcWeight;

        if (roll < zanshinWeight) {
            int zanshinDuration = (bigFinisher ? 14 : 10) + rng.nextInt(8);
            context.setZanshinUntilTick(gameTime + zanshinDuration);
            context.setIntent(CombatIntent.FINISH);
            context.setNextInputTick(gameTime + zanshinDuration);
            return;
        }
        roll -= zanshinWeight;

        if (roll < backstepWeight) {
            context.setPendingDashAfterBackstep(abilities.rapidSlash());
            context.setBackstepUntilTick(gameTime);
            context.setIntent(CombatIntent.BACKSTEP);
            return;
        }
        roll -= backstepWeight;

        if (roll < flankWeight) {
            context.setIntent(CombatIntent.FLANK);
            return;
        }
        roll -= flankWeight;

        if (roll < launchWeight) {
            RouteLibrary.byId("L-U").ifPresent(launcher -> {
                context.setActiveRouteId(launcher.id());
                context.setStepIndex(0);
                context.setStepEnteredTick(gameTime);
                context.recordRecentRoute(launcher.id());
                context.setIntent(CombatIntent.PRESSURE);
            });
            context.setNextInputTick(gameTime + 1 + rng.nextInt(2));
            return;
        }
        roll -= launchWeight;

        if (roll < orbitWeight) {
            int orbitDuration = 12 + rng.nextInt(18);
            context.setOrbitUntilTick(gameTime + orbitDuration);
            context.setNextStrafeFlipTick(gameTime + 8 + rng.nextInt(10));
            context.setIntent(CombatIntent.ORBIT);
            return;
        }

        // Immediate re-engage
        context.setIntent(distance > reach ? CombatIntent.APPROACH : CombatIntent.PRESSURE);
        context.setNextInputTick(gameTime + 1 + rng.nextInt(3));
    }

    private static void advanceStep(MaidBladeCombatContext context, long gameTime, int delayTicks) {
        context.setStepIndex(context.getStepIndex() + 1);
        context.setStepEnteredTick(gameTime);
        context.setNextInputTick(gameTime + Math.max(0, delayTicks));
    }

    private static void faceTarget(EntityMaid maid, LivingEntity target) {
        maid.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));
        maid.lookAt(EntityAnchorArgument.Anchor.FEET, target.position());
    }

    private static boolean isTargetVisible(EntityMaid maid, LivingEntity target) {
        Optional<NearestVisibleLivingEntities> visible = maid.getBrain().getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES);
        if (visible.isPresent()) {
            return visible.get().contains(target);
        }
        return maid.hasLineOfSight(target);
    }

    private static void refreshNearbyEnemyCount(ServerLevel level, EntityMaid maid, double reach, MaidBladeCombatContext context, long gameTime) {
        if (gameTime - context.getLastEnvScanTick() < ENV_SCAN_INTERVAL_TICKS) {
            return;
        }
        double scanRange = Math.max(reach * 1.5, 4.5);
        List<Entity> targets = TargetSelector.getTargettableEntitiesWithinAABB(
            level, maid, maid.getBoundingBox().inflate(scanRange), scanRange
        );
        int enemyCount = 0;
        for (Entity entity : targets) {
            if (entity instanceof LivingEntity living && living.isAlive()) {
                enemyCount++;
            }
        }
        context.updateEnvScan(gameTime, enemyCount, context.isCachedThreatActive(), context.getCachedThreatPos());
    }

    private static CombatSituation buildSituation(
        EntityMaid maid,
        LivingEntity target,
        MaidBladeAbilities abilities,
        MaidBladeCombatContext context,
        double distance,
        double reach
    ) {
        CompoundTag data = maid.getPersistentData();
        double maxHp = Math.max(1.0, target.getMaxHealth());
        double hpRatio = target.getHealth() / maxHp;
        boolean targetHighHp = target.getMaxHealth() >= 50.0F || target.getHealth() >= 40.0F;
        double targetHeightDiff = target.getY() - maid.getY();
        double maidHeightAboveTarget = maid.getY() - target.getY();
        boolean targetAirborne = !target.onGround() && targetHeightDiff > 0.75;

        return CombatSituation.builder()
            .distance(distance)
            .reach(reach)
            .maidOnGround(maid.onGround())
            .targetAirborne(targetAirborne)
            .targetHeightDiff(targetHeightDiff)
            .maidHeightAboveTarget(maidHeightAboveTarget)
            .nearbyEnemyCount(context.getCachedNearbyEnemies())
            .targetHealthRatio(hpRatio)
            .targetHighHp(targetHighHp)
            .lastActionWhiffed(context.wasLastActionWhiffed())
            .voidSlashReady(abilities.voidSlash() && data.getInt(SlashBladeAttackUtils.VOID_SLASH_COUNTER_KEY) <= 0)
            .judgementCutReady(abilities.judgementCut() && JustSlashArtManager.getJustCooldown(maid) <= 0)
            .superJudgementCutReady(abilities.truePower() && data.getInt(SlashBladeAttackUtils.SUPER_JUDGEMENT_CUT_COUNTER_KEY) <= 0)
            .stormSwordReady(abilities.mirageBlade() && abilities.favorabilityLevel() >= 1 && data.getInt(MaidMirageBladeBehavior.STORM_SWORD_COUNTER_KEY) <= 0)
            .spiralSwordReady(abilities.mirageBlade() && abilities.favorabilityLevel() >= 1 && data.getInt(MaidMirageBladeBehavior.SPIRAL_SWORD_COUNTER_KEY) <= 0)
            .blisteringSwordReady(abilities.mirageBlade() && abilities.favorabilityLevel() >= 2 && data.getInt(MaidMirageBladeBehavior.BLISTERING_SWORD_COUNTER_KEY) <= 0)
            .heavyRainReady(abilities.mirageBlade() && abilities.favorabilityLevel() >= 3 && data.getInt(MaidMirageBladeBehavior.HEAVY_RAIN_SWORD_COUNTER_KEY) <= 0)
            .flankTrickReady(abilities.canUseTrick() && context.getFlankTrickCooldown() <= 0)
            .approachTrickReady(abilities.canUseTrick() && context.getApproachTrickCooldown() <= 0)
            .backstepEnabled(TruePowerOfMaidCommonConfig.FOOTWORK_BACKSTEP.get())
            .flankEnabled(TruePowerOfMaidCommonConfig.FOOTWORK_FLANK.get())
            .setPiecesEnabled(TruePowerOfMaidCommonConfig.SET_PIECES.get())
            .antiRepeatEnabled(TruePowerOfMaidCommonConfig.ANTI_REPEAT.get())
            .routeWeightOverrides(TruePowerOfMaidCommonConfig.getRouteWeightOverrides())
            .build();
    }
}

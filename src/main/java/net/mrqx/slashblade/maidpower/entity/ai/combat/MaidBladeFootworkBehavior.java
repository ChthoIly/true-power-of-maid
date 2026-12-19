package net.mrqx.slashblade.maidpower.entity.ai.combat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.google.common.collect.ImmutableMap;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.util.TargetSelector;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.NearestVisibleLivingEntities;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.phys.Vec3;
import net.mrqx.sbr_core.utils.SlashBladeAttackUtils;
import net.mrqx.slashblade.maidpower.config.TruePowerOfMaidCommonConfig;
import net.mrqx.slashblade.maidpower.entity.ISlashBladeMaid;

import java.util.Optional;
import java.util.Random;

/**
 * Persistent tactical footwork & mobility behavior for SHOWCASE combat style.
 * Handles approach, orbit strafing, backstep hops, flanking teleports, aerial chase, and active dodge.
 * Not registered on riding brain tasks so mounted maids remain stationary.
 */
public class MaidBladeFootworkBehavior extends Behavior<EntityMaid> {
    private static final float BASE_MOVE_SPEED = 0.6F;
    private static final float ORBIT_STRAFE_SPEED = 0.55F;

    public MaidBladeFootworkBehavior() {
        super(ImmutableMap.of(
            MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED,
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
        if (!SlashBladeAttackUtils.isHoldingSlashBlade(maid) || maid.isMaidInSittingPose() || maid.isPassenger()) {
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
        maid.getMoveControl().strafe(0.0F, 0.0F);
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
            maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            maid.getNavigation().stop();
            maid.getMoveControl().strafe(0.0F, 0.0F);
            return;
        }

        double reach = TargetSelector.getResolvedReach(maid);
        double distance = maid.distanceTo(target);
        boolean targetVisible = isTargetVisible(maid, target);

        // Update tactical intent (including dodge threat scan)
        MaidBladeDirector.updateIntent(level, maid, target, abilities, context, distance, reach, gameTime);

        CombatIntent intent = context.getIntent();
        switch (intent) {
            case DODGE -> handleDodge(maid, target, context, gameTime);
            case BACKSTEP -> handleBackstep(maid, target, context, gameTime);
            case FLANK -> handleFlank(maid, target, context, gameTime);
            case CHASE_AIR -> handleChaseAir(maid, target, context, gameTime);
            case ORBIT -> handleOrbit(maid, target, context, distance, reach, gameTime);
            case FINISH -> handleFinish(maid, target);
            case PRESSURE -> handlePressure(maid, target, abilities, distance, reach);
            case APPROACH -> handleApproach(maid, target, abilities, context, distance, reach, targetVisible);
        }
    }

    private void handleDodge(EntityMaid maid, LivingEntity target, MaidBladeCombatContext context, long gameTime) {
        maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        maid.getNavigation().stop();
        maid.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));
        if (gameTime >= context.getDodgeUntilTick()) {
            Vec3 threatPos = context.getCachedThreatPos() != null ? context.getCachedThreatPos() : target.position();
            MaidTrickArts.tryDodge(maid, threatPos, context);
            context.setDodgeUntilTick(gameTime + 8);
        }
    }

    private void handleBackstep(EntityMaid maid, LivingEntity target, MaidBladeCombatContext context, long gameTime) {
        maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        maid.getNavigation().stop();
        maid.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));
        if (gameTime >= context.getBackstepUntilTick()) {
            ResourceLocation currentId = maid.getMainHandItem().getCapability(ItemSlashBlade.BLADESTATE)
                .map(s -> s.resolvCurrentComboState(maid)).orElse(BladeMoves.NONE);
            boolean skippedDueToNormalJc = BladeMoves.JUDGEMENT_CUT.equals(currentId);
            if (!skippedDueToNormalJc && MaidTrickArts.tryBackstep(maid, target, context)) {
                context.setBackstepUntilTick(gameTime + 12);
            } else {
                // Unsafe ground behind -> fall back to stationary Zanshin (Plan 6.5)
                context.setPendingDashAfterBackstep(false);
                context.setZanshinUntilTick(gameTime + 14);
                context.setIntent(CombatIntent.FINISH);
            }
        }
    }

    private void handleFlank(EntityMaid maid, LivingEntity target, MaidBladeCombatContext context, long gameTime) {
        maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        maid.getNavigation().stop();
        maid.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));
        int side = context.getCombatRandom(maid).nextBoolean() ? 1 : -1;
        boolean flanked = MaidTrickArts.tryFlankBehind(maid, target, context, side);
        if (flanked) {
            context.setIntent(CombatIntent.PRESSURE);
            context.setNextInputTick(gameTime + 3);
        } else if (TruePowerOfMaidCommonConfig.FOOTWORK_ORBIT.get()) {
            context.setOrbitUntilTick(gameTime + 14);
            context.setIntent(CombatIntent.ORBIT);
        } else {
            context.setIntent(CombatIntent.PRESSURE);
        }
    }

    private void handleChaseAir(EntityMaid maid, LivingEntity target, MaidBladeCombatContext context, long gameTime) {
        maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        maid.getNavigation().stop();
        maid.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));
        MaidTrickArts.tryChaseAir(maid, target, context);
        context.setIntent(CombatIntent.PRESSURE);
        context.setNextInputTick(gameTime + 2);
    }

    private void handleOrbit(EntityMaid maid, LivingEntity target, MaidBladeCombatContext context, double distance, double reach, long gameTime) {
        maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        maid.getNavigation().stop();
        maid.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));
        maid.getLookControl().setLookAt(target, 30.0F, 30.0F);

        Random rng = context.getCombatRandom(maid);
        if (gameTime >= context.getNextStrafeFlipTick()) {
            if (rng.nextDouble() < 0.4) {
                context.flipStrafeDirection();
            }
            context.setNextStrafeFlipTick(gameTime + 10 + rng.nextInt(12));
        }

        // Maintain distance in 0.6x–1.2x reach band (Plan 6.2)
        float forward = 0.0F;
        if (distance < reach * 0.6) {
            forward = -0.35F;
        } else if (distance > reach * 1.2) {
            forward = 0.45F;
        }

        // Verify lateral strafe step will not walk off a cliff or into lava
        Vec3 toTarget = target.position().subtract(maid.position());
        Vec3 horizToTarget = new Vec3(toTarget.x, 0.0, toTarget.z);
        if (horizToTarget.lengthSqr() > 1.0E-4) {
            horizToTarget = horizToTarget.normalize();
            int dir = context.getStrafeDirection();
            Vec3 strafeVec = new Vec3(-horizToTarget.z * dir, 0.0, horizToTarget.x * dir);
            if (!MaidTrickArts.isSafeHopPath(maid, strafeVec, 1.3)) {
                context.flipStrafeDirection();
                strafeVec = strafeVec.scale(-1.0);
                if (!MaidTrickArts.isSafeHopPath(maid, strafeVec, 1.3)) {
                    maid.getMoveControl().strafe(0.0F, 0.0F);
                    context.setIntent(CombatIntent.PRESSURE);
                    return;
                }
            }
            if (forward < 0.0F && !MaidTrickArts.isSafeHopPath(maid, horizToTarget.scale(-1.0), 1.3)) {
                forward = 0.0F;
            }
            BlockPos orbitTarget = BlockPos.containing(maid.getX() + strafeVec.x * 1.5, maid.getY(), maid.getZ() + strafeVec.z * 1.5);
            context.setDebugMoveTarget(orbitTarget, "ORBIT", gameTime + 10);
        }

        maid.getMoveControl().strafe(forward, ORBIT_STRAFE_SPEED * context.getStrafeDirection());
    }

    private void handleFinish(EntityMaid maid, LivingEntity target) {
        maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        maid.getNavigation().stop();
        maid.getMoveControl().strafe(0.0F, 0.0F);
        maid.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));
    }

    private void handlePressure(EntityMaid maid, LivingEntity target, MaidBladeAbilities abilities, double distance, double reach) {
        maid.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));
        ResourceLocation currentId = maid.getMainHandItem().getCapability(ItemSlashBlade.BLADESTATE)
            .map(s -> s.resolvCurrentComboState(maid)).orElse(BladeMoves.NONE);

        if (BladeMoves.isActiveAttackState(currentId)) {
            // Hold steady during active strike frames (Plan 6.1)
            maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            maid.getNavigation().stop();
            maid.getMoveControl().strafe(0.0F, 0.0F);
            return;
        }

        if (distance > reach * 1.05) {
            float speed = BASE_MOVE_SPEED * (abilities.truePower() ? 2.0F : 1.0F);
            maid.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new EntityTracker(target, false), speed, (int) Math.max(1, Math.floor(reach * 0.85))));
        } else {
            maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            maid.getNavigation().stop();
            maid.getMoveControl().strafe(0.0F, 0.0F);
        }
    }

    private void handleApproach(
        EntityMaid maid,
        LivingEntity target,
        MaidBladeAbilities abilities,
        MaidBladeCombatContext context,
        double distance,
        double reach,
        boolean targetVisible
    ) {
        maid.getMoveControl().strafe(0.0F, 0.0F);
        maid.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));

        float speed = BASE_MOVE_SPEED * (abilities.truePower() ? 2.0F : 1.0F);
        boolean canApproachTrick = abilities.canUseTrick() && context.getApproachTrickCooldown() <= 0;

        if (targetVisible && canApproachTrick && distance > Math.max(reach * 1.8, 5.5)) {
            if (MaidTrickArts.tryApproachTrick(maid, target, context)) {
                maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
                context.setIntent(CombatIntent.PRESSURE);
                return;
            }
        }

        if (abilities.canUseTrick() && !maid.onGround() && maid.getY() - target.getY() > 5.0 && !abilities.airCombo()) {
            if (MaidTrickArts.tryTrickDown(maid, context)) {
                return;
            }
        }

        maid.getBrain().setMemory(
            MemoryModuleType.WALK_TARGET,
            new WalkTarget(new EntityTracker(target, false), speed, (int) Math.max(1, Math.floor(reach * 0.85)))
        );
    }

    private static boolean isTargetVisible(EntityMaid maid, LivingEntity target) {
        Optional<NearestVisibleLivingEntities> visible = maid.getBrain().getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES);
        if (visible.isPresent()) {
            return visible.get().contains(target);
        }
        return maid.hasLineOfSight(target);
    }
}

package net.mrqx.slashblade.maidpower.entity.ai.combat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import mods.flammpfeil.slashblade.util.TargetSelector;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.MagmaBlock;
import net.minecraft.world.level.block.PowderSnowBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.WitherRoseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mrqx.sbr_core.utils.MrqxSlayerStyleArts;
import net.mrqx.sbr_core.utils.SlashBladeAttackUtils;
import net.mrqx.slashblade.maidpower.config.TruePowerOfMaidCommonConfig;
import net.mrqx.slashblade.maidpower.entity.ai.MaidSlashBladeMove;
import net.mrqx.slashblade.maidpower.task.TaskSlashBlade;

import javax.annotation.Nullable;
import java.util.Random;

/**
 * Safe trick-teleport and evasive hop primitives for SHOWCASE SlashBlade combat.
 * Enforces solid ground, hazard avoidance, home-mode restriction, owner leash bounds,
 * and sitting/riding locks on every displacement.
 */
public final class MaidTrickArts {
    private MaidTrickArts() {
    }

    public static boolean isAvoidSettleActive(EntityMaid maid) {
        return maid.getPersistentData().getInt(MrqxSlayerStyleArts.AVOID_COUNTER_KEY) > 0;
    }

    public static boolean isWithinAllowedArea(EntityMaid maid, BlockPos pos) {
        if (maid.isHomeModeEnable() && maid.hasRestriction() && !maid.isWithinRestriction(pos)) {
            return false;
        }
        if (!maid.isHomeModeEnable() && maid.getOwner() != null) {
            double maxRadius = TaskSlashBlade.getRadius(maid);
            double distSq = maid.getOwner().position().distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            if (distSq > maxRadius * maxRadius) {
                return false;
            }
        }
        return true;
    }

    public static boolean isHazardBlock(BlockState state) {
        if (!state.getFluidState().isEmpty()) {
            return true;
        }
        if (state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES)) {
            return true;
        }
        return state.getBlock() instanceof FireBlock
            || state.getBlock() instanceof CampfireBlock
            || state.getBlock() instanceof MagmaBlock
            || state.getBlock() instanceof CactusBlock
            || state.getBlock() instanceof SweetBerryBushBlock
            || state.getBlock() instanceof WitherRoseBlock
            || state.getBlock() instanceof PowderSnowBlock
            || state.is(Blocks.LAVA)
            || state.is(Blocks.WATER);
    }

    public static boolean isSafeLandingSpot(EntityMaid maid, Vec3 candidate) {
        Level level = maid.level();
        BlockPos feetPos = BlockPos.containing(candidate);
        if (!level.isInWorldBounds(feetPos) || !level.isLoaded(feetPos)) {
            return false;
        }
        if (!isWithinAllowedArea(maid, feetPos)) {
            return false;
        }
        BlockPos belowPos = feetPos.below();
        BlockState belowState = level.getBlockState(belowPos);
        if (isHazardBlock(belowState) || belowState.getCollisionShape(level, belowPos).isEmpty()) {
            return false;
        }
        BlockState feetState = level.getBlockState(feetPos);
        BlockState headState = level.getBlockState(feetPos.above());
        if (isHazardBlock(feetState) || isHazardBlock(headState)) {
            return false;
        }
        double dx = candidate.x - maid.getX();
        double dy = candidate.y - maid.getY();
        double dz = candidate.z - maid.getZ();
        AABB shifted = maid.getBoundingBox().move(dx, dy, dz);
        return level.noCollision(maid, shifted) && !level.containsAnyLiquid(shifted);
    }

    @Nullable
    public static Vec3 findSafeGroundPoint(EntityMaid maid, double x, double baseY, double z) {
        Level level = maid.level();
        int startY = (int) Math.floor(baseY);
        for (int dy = 2; dy >= -3; dy--) {
            BlockPos probe = BlockPos.containing(x, startY + dy, z);
            if (!level.isInWorldBounds(probe) || !level.isLoaded(probe)) {
                continue;
            }
            Vec3 candidate = new Vec3(x, probe.getY(), z);
            if (isSafeLandingSpot(maid, candidate)) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * Checks that hopping along {@code dirHorizontal} up to {@code distance} blocks will not land in a pit or hazard.
     */
    public static boolean isSafeHopPath(EntityMaid maid, Vec3 dirHorizontal, double distance) {
        Vec3 norm = new Vec3(dirHorizontal.x, 0.0, dirHorizontal.z);
        if (norm.lengthSqr() < 1.0E-4) {
            return false;
        }
        norm = norm.normalize();
        double steps = Math.max(1.0, Math.ceil(distance));
        for (int i = 1; i <= steps; i++) {
            double d = distance * (i / steps);
            double px = maid.getX() + norm.x * d;
            double pz = maid.getZ() + norm.z * d;
            Vec3 ground = findSafeGroundPoint(maid, px, maid.getY(), pz);
            if (ground == null || Math.abs(ground.y - maid.getY()) > 2.2) {
                return false;
            }
        }
        return true;
    }

    public static void spawnOriginRingParticles(EntityMaid maid) {
        if (!(maid.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        double cx = maid.getX();
        double cy = maid.getY() + 0.35;
        double cz = maid.getZ();
        int count = 12;
        double radius = 0.65;
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / count;
            double px = cx + Math.cos(angle) * radius;
            double pz = cz + Math.sin(angle) * radius;
            serverLevel.sendParticles(ParticleTypes.REVERSE_PORTAL, px, cy, pz, 1, 0.02, 0.08, 0.02, 0.01);
        }
    }

    private static boolean executeTrickDodge(EntityMaid maid, Vec3 dest, @Nullable LivingEntity faceTarget, MaidBladeCombatContext context, String debugLabel) {
        spawnOriginRingParticles(maid);
        boolean ok = Boolean.TRUE.equals(MrqxSlayerStyleArts.TRICK_DODGE.apply(maid, true, true, dest));
        if (ok) {
            maid.level().broadcastEntityEvent(maid, (byte) 46);
            if (faceTarget != null) {
                maid.lookAt(EntityAnchorArgument.Anchor.FEET, faceTarget.position());
            }
            context.setDebugMoveTarget(BlockPos.containing(dest), debugLabel, maid.level().getGameTime() + 30);
        }
        return ok;
    }

    /**
     * Teleports behind the target (with angular fallbacks) using TRICK_DODGE(ignoreAvoid = true).
     */
    public static boolean tryFlankBehind(EntityMaid maid, LivingEntity target, MaidBladeCombatContext context, int sidePreference) {
        MaidBladeAbilities abilities = context.getAbilities(maid);
        if (!abilities.canUseTrick()
            || !TruePowerOfMaidCommonConfig.FOOTWORK_FLANK.get()
            || context.getFlankTrickCooldown() > 0
            || isAvoidSettleActive(maid)
            || !SlashBladeAttackUtils.canInterruptCombo(maid, abilities.isPowerful())) {
            return false;
        }

        double reach = TargetSelector.getResolvedReach(maid);
        double offsetDist = Math.max(1.4, reach * 0.65);

        Vec3 targetLook = target.getLookAngle();
        Vec3 horizLook = new Vec3(targetLook.x, 0.0, targetLook.z);
        if (horizLook.lengthSqr() < 1.0E-4) {
            horizLook = maid.position().subtract(target.position());
            horizLook = new Vec3(horizLook.x, 0.0, horizLook.z);
        }
        if (horizLook.lengthSqr() < 1.0E-4) {
            horizLook = new Vec3(0.0, 0.0, 1.0);
        }
        Vec3 behindDir = horizLook.normalize().scale(-1.0);

        double s = sidePreference >= 0 ? 1.0 : -1.0;
        double[] candidateAngles = new double[]{0.0, s * 45.0, -s * 45.0, s * 90.0, -s * 90.0};
        for (double deg : candidateAngles) {
            Vec3 rotated = rotateHorizontal(behindDir, Math.toRadians(deg));
            double x = target.getX() + rotated.x * offsetDist;
            double z = target.getZ() + rotated.z * offsetDist;
            Vec3 safe = findSafeGroundPoint(maid, x, target.getY(), z);
            if (safe != null && executeTrickDodge(maid, safe, target, context, "FLANK")) {
                context.setFlankTrickCooldown(MaidBladeCombatContext.DEFAULT_FLANK_TRICK_COOLDOWN);
                return true;
            }
        }

        return trySafeTrickNearTarget(maid, target, context, false);
    }

    /**
     * Repositions to another side of the target between chained Just Judgement Cuts.
     */
    public static boolean tryFlankSideForJc(EntityMaid maid, LivingEntity target, MaidBladeCombatContext context, int side) {
        MaidBladeAbilities abilities = context.getAbilities(maid);
        if (!abilities.canUseTrick()
            || !TruePowerOfMaidCommonConfig.FOOTWORK_FLANK.get()
            || isAvoidSettleActive(maid)) {
            return false;
        }
        Vec3 toTarget = target.position().subtract(maid.position());
        Vec3 horiz = new Vec3(toTarget.x, 0.0, toTarget.z);
        if (horiz.lengthSqr() < 1.0E-4) {
            horiz = new Vec3(1.0, 0.0, 0.0);
        }
        horiz = horiz.normalize();
        double reach = TargetSelector.getResolvedReach(maid);
        double radius = Math.max(2.0, Math.min(reach * 0.9, 4.0));
        double[] angles = new double[]{side * 105.0, side * 145.0, -side * 105.0};
        for (double deg : angles) {
            Vec3 dir = rotateHorizontal(horiz, Math.toRadians(deg));
            double x = target.getX() + dir.x * radius;
            double z = target.getZ() + dir.z * radius;
            Vec3 safe = findSafeGroundPoint(maid, x, target.getY(), z);
            if (safe != null && executeTrickDodge(maid, safe, target, context, "JC_FLANK")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Closes distance to a far target safely using AirTrick or safe TrickDodge near the target.
     */
    public static boolean tryApproachTrick(EntityMaid maid, LivingEntity target, MaidBladeCombatContext context) {
        MaidBladeAbilities abilities = context.getAbilities(maid);
        if (!abilities.canUseTrick()
            || context.getApproachTrickCooldown() > 0
            || isAvoidSettleActive(maid)
            || !SlashBladeAttackUtils.canInterruptCombo(maid, abilities.isPowerful())) {
            return false;
        }

        BlockPos targetBlock = target.blockPosition();
        if (abilities.mirageBlade() && isWithinAllowedArea(maid, targetBlock)) {
            spawnOriginRingParticles(maid);
            if (Boolean.TRUE.equals(MrqxSlayerStyleArts.AIR_TRICK.apply(maid, true))) {
                context.setApproachTrickCooldown(MaidBladeCombatContext.DEFAULT_APPROACH_TRICK_COOLDOWN);
                maid.getPersistentData().putInt(MaidSlashBladeMove.TRICK_COOL_DOWN, MaidBladeCombatContext.DEFAULT_APPROACH_TRICK_COOLDOWN);
                maid.level().broadcastEntityEvent(maid, (byte) 46);
                context.setDebugMoveTarget(targetBlock, "AIR_TRICK", maid.level().getGameTime() + 30);
                return true;
            }
        }

        return trySafeTrickNearTarget(maid, target, context, true);
    }

    /**
     * Safe replacement for {@code SlashBladeMovementUtils.tryTrickToTarget} that validates landing safety and home bounds.
     */
    public static boolean trySafeTrickNearTarget(EntityMaid maid, LivingEntity target, MaidBladeCombatContext context, boolean useApproachChannel) {
        double reach = TargetSelector.getResolvedReach(maid);
        double radius = Math.max(1.6, Math.min(reach * 0.85, 3.5));
        Random rng = context.getCombatRandom(maid);
        for (int i = 0; i < 12; i++) {
            double angle = rng.nextDouble() * Math.PI * 2.0;
            double dist = 1.2 + rng.nextDouble() * Math.max(0.5, radius - 1.2);
            double x = target.getX() + Math.cos(angle) * dist;
            double z = target.getZ() + Math.sin(angle) * dist;
            Vec3 safe = findSafeGroundPoint(maid, x, target.getY(), z);
            if (safe != null && executeTrickDodge(maid, safe, target, context, useApproachChannel ? "APPROACH" : "FLANK")) {
                if (useApproachChannel) {
                    context.setApproachTrickCooldown(MaidBladeCombatContext.DEFAULT_APPROACH_TRICK_COOLDOWN);
                    maid.getPersistentData().putInt(MaidSlashBladeMove.TRICK_COOL_DOWN, MaidBladeCombatContext.DEFAULT_APPROACH_TRICK_COOLDOWN);
                } else {
                    context.setFlankTrickCooldown(MaidBladeCombatContext.DEFAULT_FLANK_TRICK_COOLDOWN);
                }
                return true;
            }
        }
        return false;
    }

    /**
     * Pursues an airborne target: prefers AirTrick, then controlled vertical jump (for AirCombo), then TrickUp for short vertical hops.
     */
    public static boolean tryChaseAir(EntityMaid maid, LivingEntity target, MaidBladeCombatContext context) {
        MaidBladeAbilities abilities = context.getAbilities(maid);
        if (!abilities.canMoveFreely() || isAvoidSettleActive(maid)) {
            return false;
        }
        double dy = target.getY() - maid.getY();
        if (abilities.canUseAirTrick() && context.getApproachTrickCooldown() <= 0 && isWithinAllowedArea(maid, target.blockPosition())) {
            spawnOriginRingParticles(maid);
            if (Boolean.TRUE.equals(MrqxSlayerStyleArts.AIR_TRICK.apply(maid, true))) {
                context.setApproachTrickCooldown(MaidBladeCombatContext.DEFAULT_APPROACH_TRICK_COOLDOWN);
                maid.getPersistentData().putInt(MaidSlashBladeMove.TRICK_COOL_DOWN, MaidBladeCombatContext.DEFAULT_APPROACH_TRICK_COOLDOWN);
                maid.level().broadcastEntityEvent(maid, (byte) 46);
                context.setDebugMoveTarget(target.blockPosition(), "CHASE_AIR", maid.level().getGameTime() + 30);
                return true;
            }
        }
        if (abilities.airCombo() && maid.onGround()) {
            Vec3 toTarget = target.position().subtract(maid.position());
            Vec3 horiz = new Vec3(toTarget.x, 0.0, toTarget.z);
            Vec3 impulse = horiz.lengthSqr() > 1.0E-4 ? horiz.normalize().scale(0.32) : Vec3.ZERO;
            double vy = Math.min(0.72, Math.max(0.46, 0.38 + dy * 0.09));
            maid.setDeltaMovement(impulse.x, vy, impulse.z);
            maid.setOnGround(false);
            maid.hasImpulse = true;
            maid.lookAt(EntityAnchorArgument.Anchor.FEET, target.position());
            context.setDebugMoveTarget(target.blockPosition(), "AIR_JUMP", maid.level().getGameTime() + 20);
            return true;
        }
        if (abilities.canUseTrick() && context.getApproachTrickCooldown() <= 0 && dy > 0.6 && dy <= 2.2) {
            spawnOriginRingParticles(maid);
            if (Boolean.TRUE.equals(MrqxSlayerStyleArts.TRICK_UP.apply(maid, true, true))) {
                context.setApproachTrickCooldown(MaidBladeCombatContext.DEFAULT_APPROACH_TRICK_COOLDOWN);
                maid.level().broadcastEntityEvent(maid, (byte) 46);
                return true;
            }
        }
        return false;
    }

    /**
     * Safely descends to ground using TrickDown after verifying ground below is non-hazardous.
     */
    public static boolean tryTrickDown(EntityMaid maid, MaidBladeCombatContext context) {
        MaidBladeAbilities abilities = context.getAbilities(maid);
        if (!abilities.canUseTrick() || maid.onGround() || isAvoidSettleActive(maid)) {
            return false;
        }
        Level level = maid.level();
        BlockPos start = maid.blockPosition();
        BlockPos landing = null;
        for (int y = start.getY() - 1; y >= Math.max(level.getMinBuildHeight() + 1, start.getY() - 24); y--) {
            BlockPos probe = new BlockPos(start.getX(), y, start.getZ());
            BlockState state = level.getBlockState(probe);
            if (!state.getCollisionShape(level, probe).isEmpty() || !state.getFluidState().isEmpty()) {
                landing = probe.above();
                break;
            }
        }
        if (landing == null || !isSafeLandingSpot(maid, Vec3.atBottomCenterOf(landing))) {
            return false;
        }
        spawnOriginRingParticles(maid);
        boolean ok = Boolean.TRUE.equals(MrqxSlayerStyleArts.TRICK_DOWN.apply(maid, true));
        if (ok) {
            maid.level().broadcastEntityEvent(maid, (byte) 46);
            context.setDebugMoveTarget(landing, "TRICK_DOWN", maid.level().getGameTime() + 20);
        }
        return ok;
    }

    /**
     * Evades an incoming threat via lateral TrickDodge (if Trick soul is equipped) or a safe lateral sidestep hop.
     */
    public static boolean tryDodge(EntityMaid maid, Vec3 threatPos, MaidBladeCombatContext context) {
        MaidBladeAbilities abilities = context.getAbilities(maid);
        if (!abilities.canMoveFreely() || context.getDodgeTrickCooldown() > 0 || isAvoidSettleActive(maid)) {
            return false;
        }
        Vec3 away = maid.position().subtract(threatPos);
        Vec3 horizAway = new Vec3(away.x, 0.0, away.z);
        if (horizAway.lengthSqr() < 1.0E-4) {
            horizAway = maid.getLookAngle().scale(-1.0);
            horizAway = new Vec3(horizAway.x, 0.0, horizAway.z);
        }
        if (horizAway.lengthSqr() < 1.0E-4) {
            horizAway = new Vec3(1.0, 0.0, 0.0);
        }
        horizAway = horizAway.normalize();

        Random rng = context.getCombatRandom(maid);
        double side = rng.nextBoolean() ? 1.0 : -1.0;
        Vec3 leftDir = rotateHorizontal(horizAway, Math.toRadians(side * 80.0));
        Vec3 rightDir = rotateHorizontal(horizAway, Math.toRadians(-side * 80.0));
        Vec3[] dirs = new Vec3[]{leftDir, rightDir, horizAway};

        if (abilities.canUseTrick() && SlashBladeAttackUtils.canInterruptCombo(maid, abilities.isPowerful())) {
            for (Vec3 dir : dirs) {
                double dist = 2.8 + rng.nextDouble() * 0.8;
                Vec3 safe = findSafeGroundPoint(maid, maid.getX() + dir.x * dist, maid.getY(), maid.getZ() + dir.z * dist);
                if (safe != null && executeTrickDodge(maid, safe, null, context, "DODGE")) {
                    context.setDodgeTrickCooldown(MaidBladeCombatContext.DEFAULT_DODGE_TRICK_COOLDOWN);
                    return true;
                }
            }
        }

        if (maid.onGround()) {
            for (Vec3 dir : dirs) {
                if (isSafeHopPath(maid, dir, 2.0)) {
                    maid.setDeltaMovement(dir.x * 0.44, 0.28, dir.z * 0.44);
                    maid.setOnGround(false);
                    maid.hasImpulse = true;
                    context.setDodgeTrickCooldown(30);
                    BlockPos dest = BlockPos.containing(maid.getX() + dir.x * 2.0, maid.getY(), maid.getZ() + dir.z * 2.0);
                    context.setDebugMoveTarget(dest, "SIDESTEP", maid.level().getGameTime() + 20);
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Performs a short defensive backstep hop away from the target when safe ground exists behind the maid.
     */
    public static boolean tryBackstep(EntityMaid maid, LivingEntity target, MaidBladeCombatContext context) {
        MaidBladeAbilities abilities = context.getAbilities(maid);
        if (!TruePowerOfMaidCommonConfig.FOOTWORK_BACKSTEP.get()
            || !abilities.canMoveFreely()
            || !maid.onGround()
            || isAvoidSettleActive(maid)) {
            return false;
        }
        Vec3 away = maid.position().subtract(target.position());
        Vec3 backDir = new Vec3(away.x, 0.0, away.z);
        if (backDir.lengthSqr() < 1.0E-4) {
            backDir = maid.getLookAngle().scale(-1.0);
            backDir = new Vec3(backDir.x, 0.0, backDir.z);
        }
        if (backDir.lengthSqr() < 1.0E-4) {
            return false;
        }
        backDir = backDir.normalize();
        if (!isSafeHopPath(maid, backDir, 2.0)) {
            return false;
        }

        maid.setDeltaMovement(backDir.x * 0.44, 0.28, backDir.z * 0.44);
        maid.setOnGround(false);
        maid.hasImpulse = true;
        maid.lookAt(EntityAnchorArgument.Anchor.FEET, target.position());
        BlockPos dest = BlockPos.containing(maid.getX() + backDir.x * 2.0, maid.getY(), maid.getZ() + backDir.z * 2.0);
        context.setDebugMoveTarget(dest, "BACKSTEP", maid.level().getGameTime() + 20);
        return true;
    }

    private static Vec3 rotateHorizontal(Vec3 vec, double radians) {
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        return new Vec3(vec.x * cos - vec.z * sin, 0.0, vec.x * sin + vec.z * cos);
    }
}

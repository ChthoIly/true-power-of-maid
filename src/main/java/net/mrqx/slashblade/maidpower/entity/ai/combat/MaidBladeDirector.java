package net.mrqx.slashblade.maidpower.entity.ai.combat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import mods.flammpfeil.slashblade.entity.IShootable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mrqx.slashblade.maidpower.config.TruePowerOfMaidCommonConfig;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Objects;

/**
 * Tactical intent coordinator for SHOWCASE combat.
 * Evaluates incoming threats (projectiles, swelling Creepers) and manages intent transitions.
 */
public final class MaidBladeDirector {
    private static final double PROJECTILE_SCAN_RADIUS = 10.0;
    private static final double PROJECTILE_IMPACT_HORIZON_TICKS = 5.5;
    private static final double CREEPER_DODGE_RADIUS = 4.8;

    private MaidBladeDirector() {
    }

    public static void updateIntent(
        ServerLevel level,
        EntityMaid maid,
        LivingEntity target,
        MaidBladeAbilities abilities,
        MaidBladeCombatContext context,
        double distance,
        double reach,
        long gameTime
    ) {
        // Guard stance always overrides tactical footwork unless True POWER allows moving
        if (abilities.guarding() && !abilities.truePower()) {
            return;
        }
        if (abilities.riding() || abilities.sitting()) {
            context.setIntent(CombatIntent.PRESSURE);
            return;
        }

        // Check active dodge threats (projectiles / swelling creepers)
        if (context.getIntent() != CombatIntent.DODGE && context.getDodgeTrickCooldown() <= 0) {
            Vec3 threatPos = detectImmediateThreat(level, maid, target);
            if (threatPos != null) {
                context.updateEnvScan(gameTime, context.getCachedNearbyEnemies(), true, threatPos);
                context.setIntent(CombatIntent.DODGE);
                return;
            }
        }

        CombatIntent current = context.getIntent();

        // Maintain timed footwork intents until completion or override
        if (current == CombatIntent.DODGE) {
            if (gameTime >= context.getDodgeUntilTick()) {
                context.updateEnvScan(gameTime, context.getCachedNearbyEnemies(), false, null);
                CombatIntent resume = context.getPreviousIntent();
                context.setIntent(resume == CombatIntent.DODGE ? CombatIntent.PRESSURE : resume);
            }
            return;
        }

        if (current == CombatIntent.BACKSTEP) {
            if (gameTime >= context.getBackstepUntilTick() || (maid.onGround() && gameTime > context.getBackstepUntilTick() - 6)) {
                context.setIntent(CombatIntent.APPROACH);
            }
            return;
        }

        if (current == CombatIntent.FLANK || current == CombatIntent.CHASE_AIR) {
            // Consumed immediately by MaidBladeFootworkBehavior
            return;
        }

        if (current == CombatIntent.ORBIT) {
            if (gameTime >= context.getOrbitUntilTick() || distance > reach * 2.2) {
                context.setIntent(distance > reach * 1.15 ? CombatIntent.APPROACH : CombatIntent.PRESSURE);
            }
            return;
        }

        if (current == CombatIntent.FINISH) {
            if (!context.isInZanshin(gameTime)) {
                if (TruePowerOfMaidCommonConfig.FOOTWORK_ORBIT.get() && distance <= reach * 1.6) {
                    int orbitDuration = 12 + context.getCombatRandom(maid).nextInt(16);
                    context.setOrbitUntilTick(gameTime + orbitDuration);
                    context.setNextStrafeFlipTick(gameTime + 8 + context.getCombatRandom(maid).nextInt(10));
                    context.setIntent(CombatIntent.ORBIT);
                } else {
                    context.setIntent(distance > reach * 1.15 ? CombatIntent.APPROACH : CombatIntent.PRESSURE);
                }
            }
            return;
        }

        // If a combo route is actively executing, keep PRESSURE
        if (context.getActiveRouteId() != null) {
            context.setIntent(CombatIntent.PRESSURE);
            return;
        }

        // Chase airborne targets
        double targetHeightDiff = target.getY() - maid.getY();
        if (!target.onGround()
            && targetHeightDiff > 1.5
            && maid.onGround()
            && (abilities.airCombo() || abilities.canUseAirTrick())
            && distance <= Math.max(reach * 3.0, 9.0)) {
            context.setIntent(CombatIntent.CHASE_AIR);
            return;
        }

        if (distance > reach * 1.15) {
            context.setIntent(CombatIntent.APPROACH);
        } else {
            context.setIntent(CombatIntent.PRESSURE);
        }
    }

    @Nullable
    public static Vec3 detectImmediateThreat(ServerLevel level, EntityMaid maid, LivingEntity target) {
        if (TruePowerOfMaidCommonConfig.DODGE_CREEPER.get()) {
            if (target instanceof Creeper creeper && creeper.getSwellDir() > 0 && maid.distanceTo(creeper) <= CREEPER_DODGE_RADIUS) {
                return creeper.position();
            }
            AABB creeperBox = maid.getBoundingBox().inflate(CREEPER_DODGE_RADIUS);
            List<Creeper> creepers = level.getEntitiesOfClass(Creeper.class, creeperBox,
                c -> c.isAlive() && c.getSwellDir() > 0);
            if (!creepers.isEmpty()) {
                return creepers.get(0).position();
            }
        }

        if (TruePowerOfMaidCommonConfig.DODGE_PROJECTILE.get()) {
            AABB projBox = maid.getBoundingBox().inflate(PROJECTILE_SCAN_RADIUS);
            Vec3 maidCenter = maid.position().add(0.0, maid.getBbHeight() * 0.5, 0.0);
            double hitRadiusSq = Math.pow(maid.getBbWidth() * 0.6 + 0.65, 2.0);
            List<Projectile> projectiles = level.getEntitiesOfClass(Projectile.class, projBox);
            for (Projectile proj : projectiles) {
                if (!proj.isAlive() || proj.onGround() || isFriendlyProjectile(maid, proj)) {
                    continue;
                }
                Vec3 vel = proj.getDeltaMovement();
                double speedSq = vel.lengthSqr();
                if (speedSq < 0.04) {
                    continue;
                }
                Vec3 toMaid = maidCenter.subtract(proj.position());
                double projection = toMaid.dot(vel);
                if (projection <= 0.0) {
                    continue;
                }
                double ticksToClosest = projection / speedSq;
                if (ticksToClosest > PROJECTILE_IMPACT_HORIZON_TICKS) {
                    continue;
                }
                Vec3 closestPoint = proj.position().add(vel.scale(ticksToClosest));
                if (closestPoint.distanceToSqr(maidCenter) <= hitRadiusSq) {
                    return proj.position();
                }
            }
        }

        return null;
    }

    private static boolean isFriendlyProjectile(EntityMaid maid, Projectile projectile) {
        Entity owner = (projectile instanceof IShootable shootable) ? shootable.getShooter() : projectile.getOwner();
        if (owner == null) {
            return false;
        }
        if (owner.equals(maid)) {
            return true;
        }
        if (maid.getOwner() != null && owner.equals(maid.getOwner())) {
            return true;
        }
        return owner instanceof OwnableEntity ownable
            && maid.getOwner() != null
            && Objects.equals(ownable.getOwner(), maid.getOwner());
    }
}

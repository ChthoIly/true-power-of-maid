package net.mrqx.slashblade.maidpower.entity.ai;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.google.common.collect.ImmutableMap;
import mods.flammpfeil.slashblade.capability.concentrationrank.CapabilityConcentrationRank;
import mods.flammpfeil.slashblade.capability.concentrationrank.IConcentrationRank;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.util.TargetSelector;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.enchantment.Enchantments;
import net.mrqx.sbr_core.utils.MrqxSummonedSwordArts;
import net.mrqx.sbr_core.utils.SlashBladeAttackUtils;
import net.mrqx.slashblade.maidpower.config.TruePowerOfMaidCommonConfig;
import net.mrqx.slashblade.maidpower.entity.ISlashBladeMaid;
import net.mrqx.slashblade.maidpower.entity.ai.combat.BladeMoves;
import net.mrqx.slashblade.maidpower.entity.ai.combat.CombatIntent;
import net.mrqx.slashblade.maidpower.entity.ai.combat.MaidBladeCombatContext;
import net.mrqx.slashblade.maidpower.entity.ai.combat.RouteStep;
import net.mrqx.slashblade.maidpower.event.MaidGuardHandler;
import net.mrqx.slashblade.maidpower.item.SlashBladeMaidBauble;

import java.util.Optional;

public class MaidMirageBladeBehavior extends Behavior<EntityMaid> {
    public static final String BASE_SUMMONED_SWORD_COUNTER_KEY = "truePowerOfMaid.baseSummonedSwordCounter";
    public static final String SPIRAL_SWORD_COUNTER_KEY = "truePowerOfMaid.spiralSwordCounter";
    public static final String STORM_SWORD_COUNTER_KEY = "truePowerOfMaid.stormSwordCounter";
    public static final String BLISTERING_SWORD_COUNTER_KEY = "truePowerOfMaid.blisteringSwordCounter";
    public static final String HEAVY_RAIN_SWORD_COUNTER_KEY = "truePowerOfMaid.heavyRainSwordCounter";

    public MaidMirageBladeBehavior() {
        super(ImmutableMap.of(
            MemoryModuleType.LOOK_TARGET, MemoryStatus.REGISTERED,
            MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_PRESENT
        ), 1200);
    }

    @Override
    public boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        Optional<LivingEntity> targetOpt = maid.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET);
        if (targetOpt.isEmpty()) {
            return false;
        }
        LivingEntity target = targetOpt.get();
        return SlashBladeAttackUtils.isHoldingSlashBlade(maid)
            && SlashBladeMaidBauble.MirageBlade.checkBauble(maid)
            && maid.canSee(target);
    }

    @Override
    public boolean canStillUse(ServerLevel level, EntityMaid maid, long gameTime) {
        return maid.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
            && checkExtraStartConditions(level, maid);
    }

    @Override
    public void tick(ServerLevel level, EntityMaid maid, long gameTime) {
        LivingEntity target = maid.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        boolean truePower = SlashBladeMaidBauble.TruePower.checkBauble(maid);
        if (target == null || !target.isAlive()) {
            return;
        }
        if (!maid.getMainHandItem().getCapability(ItemSlashBlade.BLADESTATE).isPresent()) {
            return;
        }
        if (MaidGuardHandler.isGuarding(maid) && !truePower) {
            return;
        }

        if (!TruePowerOfMaidCommonConfig.isShowcaseStyle() || !(maid instanceof ISlashBladeMaid slashBladeMaid)) {
            tickClassic(maid, target);
            return;
        }

        tickShowcase(maid, target, slashBladeMaid.getCombatContext(), gameTime);
    }

    private static void tickClassic(EntityMaid maid, LivingEntity target) {
        if (tryCastHeavyRainSwords(maid, target)) {
            return;
        }
        if (tryCastBlisteringSwords(maid, target)) {
            return;
        }
        if (tryCastSpiralSwords(maid)) {
            return;
        }
        if (tryCastStormSwords(maid, target)) {
            return;
        }
        tryCastBaseSword(maid, target);
    }

    private static void tickShowcase(EntityMaid maid, LivingEntity target, MaidBladeCombatContext context, long gameTime) {
        ResourceLocation currentId = maid.getMainHandItem().getCapability(ItemSlashBlade.BLADESTATE)
            .map(s -> s.resolvCurrentComboState(maid)).orElse(BladeMoves.NONE);
        double reach = TargetSelector.getResolvedReach(maid);
        double distance = maid.distanceTo(target);
        CombatIntent intent = context.getIntent();

        boolean targetAirborne = !target.onGround() && target.getY() - maid.getY() > 0.75;
        boolean targetImpaired = target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
            || BladeMoves.isVoidSlashState(currentId);

        // 1. Choreography-priority triggers (Plan 7.1)
        if ((targetImpaired || targetAirborne) && tryCastHeavyRainSwords(maid, target)) {
            return;
        }
        if (intent == CombatIntent.BACKSTEP && tryCastBlisteringSwords(maid, target)) {
            return;
        }
        if ((context.getCachedNearbyEnemies() >= 2 || BladeMoves.RAPID_SLASH.equals(currentId))
            && tryCastSpiralSwords(maid)) {
            return;
        }
        if (intent == CombatIntent.APPROACH && distance > reach && tryCastStormSwords(maid, target)) {
            return;
        }
        if (((BladeMoves.isEndOrSheathState(currentId) && !BladeMoves.isNoneOrStandby(currentId)) || targetAirborne)
            && tryCastBaseSword(maid, target)) {
            return;
        }

        // 2. Timer fallback: if any unlocked Mirage art stays off cooldown for >= MIRAGE_FALLBACK_SECONDS, cast it
        long fallbackTicks = TruePowerOfMaidCommonConfig.MIRAGE_FALLBACK_SECONDS.get() * 20L;
        int favorLevel = maid.getFavorabilityManager().getLevel();
        CompoundTag data = maid.getPersistentData();

        if (favorLevel >= 3 && tryFallbackCast(maid, target, context, data, HEAVY_RAIN_SWORD_COUNTER_KEY, RouteStep.MirageArtKind.HEAVY_RAIN, gameTime, fallbackTicks)) {
            return;
        }
        if (favorLevel >= 2 && tryFallbackCast(maid, target, context, data, BLISTERING_SWORD_COUNTER_KEY, RouteStep.MirageArtKind.BLISTERING, gameTime, fallbackTicks)) {
            return;
        }
        if (favorLevel >= 1 && tryFallbackCast(maid, target, context, data, SPIRAL_SWORD_COUNTER_KEY, RouteStep.MirageArtKind.SPIRAL, gameTime, fallbackTicks)) {
            return;
        }
        if (favorLevel >= 1 && tryFallbackCast(maid, target, context, data, STORM_SWORD_COUNTER_KEY, RouteStep.MirageArtKind.STORM, gameTime, fallbackTicks)) {
            return;
        }
        tryFallbackCast(maid, target, context, data, BASE_SUMMONED_SWORD_COUNTER_KEY, RouteStep.MirageArtKind.BASE, gameTime, Math.min(fallbackTicks, 60L));
    }

    private static boolean tryFallbackCast(
        EntityMaid maid,
        LivingEntity target,
        MaidBladeCombatContext context,
        CompoundTag data,
        String counterKey,
        RouteStep.MirageArtKind kind,
        long gameTime,
        long fallbackTicks
    ) {
        if (data.getInt(counterKey) > 0) {
            context.clearMirageReady(counterKey);
            return false;
        }
        long readySince = context.getOrMarkMirageReadySince(counterKey, gameTime);
        if (gameTime - readySince >= fallbackTicks) {
            return tryCast(maid, target, kind);
        }
        return false;
    }

    public static boolean tryCast(EntityMaid maid, LivingEntity target, RouteStep.MirageArtKind kind) {
        return switch (kind) {
            case BASE -> tryCastBaseSword(maid, target);
            case STORM -> tryCastStormSwords(maid, target);
            case SPIRAL -> tryCastSpiralSwords(maid);
            case BLISTERING -> tryCastBlisteringSwords(maid, target);
            case HEAVY_RAIN -> tryCastHeavyRainSwords(maid, target);
            case NONE -> false;
        };
    }

    public static boolean tryCastHeavyRainSwords(EntityMaid maid, LivingEntity target) {
        if (!canUseMirage(maid) || maid.getFavorabilityManager().getLevel() < 3) {
            return false;
        }
        CompoundTag data = maid.getPersistentData();
        if (data.getInt(HEAVY_RAIN_SWORD_COUNTER_KEY) > 0) {
            return false;
        }
        int rank = getRankLevel(maid);
        MrqxSummonedSwordArts.HEAVY_RAIN_SWORD.accept(
            maid, target, (double) getPowerLevel(maid), (9 + Math.min(rank - 1, 0)) * 2);
        data.putInt(HEAVY_RAIN_SWORD_COUNTER_KEY, 600);
        clearReadyMark(maid, HEAVY_RAIN_SWORD_COUNTER_KEY);
        return true;
    }

    public static boolean tryCastBlisteringSwords(EntityMaid maid, LivingEntity target) {
        if (!canUseMirage(maid) || maid.getFavorabilityManager().getLevel() < 2) {
            return false;
        }
        CompoundTag data = maid.getPersistentData();
        if (data.getInt(BLISTERING_SWORD_COUNTER_KEY) > 0) {
            return false;
        }
        int count = getRankScaledCount(maid);
        MrqxSummonedSwordArts.BLISTERING_SWORD.accept(
            maid, target, (double) getPowerLevel(maid), count);
        data.putInt(BLISTERING_SWORD_COUNTER_KEY, 400);
        clearReadyMark(maid, BLISTERING_SWORD_COUNTER_KEY);
        return true;
    }

    public static boolean tryCastSpiralSwords(EntityMaid maid) {
        if (!canUseMirage(maid) || maid.getFavorabilityManager().getLevel() < 1) {
            return false;
        }
        CompoundTag data = maid.getPersistentData();
        if (data.getInt(SPIRAL_SWORD_COUNTER_KEY) > 0) {
            return false;
        }
        int count = getRankScaledCount(maid);
        MrqxSummonedSwordArts.SPIRAL_SWORD.accept(maid, (double) getPowerLevel(maid), count);
        data.putInt(SPIRAL_SWORD_COUNTER_KEY, 200);
        clearReadyMark(maid, SPIRAL_SWORD_COUNTER_KEY);
        return true;
    }

    public static boolean tryCastStormSwords(EntityMaid maid, LivingEntity target) {
        if (!canUseMirage(maid) || maid.getFavorabilityManager().getLevel() < 1) {
            return false;
        }
        CompoundTag data = maid.getPersistentData();
        if (data.getInt(STORM_SWORD_COUNTER_KEY) > 0) {
            return false;
        }
        int count = getRankScaledCount(maid);
        MrqxSummonedSwordArts.STORM_SWORD.accept(maid, target, (double) getPowerLevel(maid), count);
        data.putInt(STORM_SWORD_COUNTER_KEY, 200);
        clearReadyMark(maid, STORM_SWORD_COUNTER_KEY);
        return true;
    }

    public static boolean tryCastBaseSword(EntityMaid maid, LivingEntity target) {
        if (!canUseMirage(maid)) {
            return false;
        }
        CompoundTag data = maid.getPersistentData();
        if (data.getInt(BASE_SUMMONED_SWORD_COUNTER_KEY) > 0) {
            return false;
        }
        MrqxSummonedSwordArts.BASE_SUMMONED_SWORD.accept(maid, target, (double) getPowerLevel(maid));
        data.putInt(BASE_SUMMONED_SWORD_COUNTER_KEY, 20);
        clearReadyMark(maid, BASE_SUMMONED_SWORD_COUNTER_KEY);
        return true;
    }

    private static boolean canUseMirage(EntityMaid maid) {
        boolean truePower = SlashBladeMaidBauble.TruePower.checkBauble(maid);
        return SlashBladeMaidBauble.MirageBlade.checkBauble(maid)
            && maid.getMainHandItem().getCapability(ItemSlashBlade.BLADESTATE).isPresent()
            && (!MaidGuardHandler.isGuarding(maid) || truePower);
    }

    private static int getPowerLevel(EntityMaid maid) {
        boolean truePower = SlashBladeMaidBauble.TruePower.checkBauble(maid);
        int favorLevel = maid.getFavorabilityManager().getLevel();
        int enchantPower = maid.getMainHandItem().getEnchantmentLevel(Enchantments.POWER_ARROWS);
        return (enchantPower + favorLevel + 1) * (truePower ? 2 : 1);
    }

    private static int getRankLevel(EntityMaid maid) {
        return maid.getCapability(CapabilityConcentrationRank.RANK_POINT)
            .map(r -> r.getRank(maid.level().getGameTime()).level).orElse(0);
    }

    private static int getRankScaledCount(EntityMaid maid) {
        return IConcentrationRank.ConcentrationRanks.S.level <= getRankLevel(maid) ? 8 : 6;
    }

    private static void clearReadyMark(EntityMaid maid, String counterKey) {
        if (maid instanceof ISlashBladeMaid slashBladeMaid) {
            slashBladeMaid.getCombatContext().clearMirageReady(counterKey);
        }
    }
}

package net.mrqx.slashblade.maidpower.client.animation;

import com.github.tartaricacid.touhoulittlemaid.api.animation.ICustomAnimation;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidTickEvent;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mods.flammpfeil.slashblade.capability.slashblade.CapabilitySlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.event.client.UserPoseOverrider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.mrqx.slashblade.maidpower.config.TruePowerOfMaidClientConfig;
import net.mrqx.slashblade.maidpower.entity.ai.combat.BladeMoves;

import java.util.HashMap;
import java.util.Map;

/**
 * Tier 1 (low-cost) body animation for SlashBlade maids:
 * <ul>
 *     <li>Triggers client-side main-hand swing when an active attack combo starts.</li>
 *     <li>Applies SlashBlade combo spin rotation to the maid body (preventing blade-only spinning).</li>
 *     <li>Adds a subtle forward pitch lean while performing active attack frames.</li>
 * </ul>
 * Completely disabled when {@link TruePowerOfMaidClientConfig#BODY_ANIMATION} is {@code OFF}.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(Dist.CLIENT)
public class MaidBladeBodyAnimation implements ICustomAnimation<Mob> {
    private static final float MAX_ATTACK_LEAN_DEGREES = 11.0F;
    private static final float LEAN_RAMP_TICKS = 3.0F;
    private static final float LEAN_RECOVER_TICKS = 6.0F;

    private static int bodyRotatedEntityId = -1;
    private static final Map<Integer, Long> LAST_SWUNG_ACTION_TIME = new HashMap<>();

    public static boolean isEnabled() {
        return TruePowerOfMaidClientConfig.BODY_ANIMATION.get() != TruePowerOfMaidClientConfig.BodyAnimationMode.OFF;
    }

    public static void markBodyRotated(int entityId) {
        bodyRotatedEntityId = entityId;
    }

    public static boolean consumeBodyRotated(int entityId) {
        if (bodyRotatedEntityId == entityId) {
            bodyRotatedEntityId = -1;
            return true;
        }
        return false;
    }

    public static void clearBodyRotated(int entityId) {
        if (bodyRotatedEntityId == entityId) {
            bodyRotatedEntityId = -1;
        }
    }

    @SubscribeEvent
    public static void onClientMaidTick(MaidTickEvent event) {
        EntityMaid maid = event.getMaid();
        if (!maid.level().isClientSide || !isEnabled()) {
            return;
        }
        ItemStack stack = maid.getMainHandItem();
        if (stack.isEmpty()) {
            LAST_SWUNG_ACTION_TIME.remove(maid.getId());
            return;
        }
        ISlashBladeState state = stack.getCapability(CapabilitySlashBlade.BLADESTATE).orElse(null);
        if (state == null) {
            return;
        }
        ResourceLocation currentId = state.peekCurrentComboStateTicks(maid).getValue();
        if (BladeMoves.isActiveAttackState(currentId)) {
            long actionTime = state.getLastActionTime();
            Long lastSwung = LAST_SWUNG_ACTION_TIME.get(maid.getId());
            if (lastSwung == null || lastSwung != actionTime) {
                LAST_SWUNG_ACTION_TIME.put(maid.getId(), actionTime);
                maid.swing(InteractionHand.MAIN_HAND);
            }
        }
        if (LAST_SWUNG_ACTION_TIME.size() > 256) {
            LAST_SWUNG_ACTION_TIME.clear();
        }
    }

    @SubscribeEvent
    public static void onRenderLivingPost(RenderLivingEvent.Post<?, ?> event) {
        clearBodyRotated(event.getEntity().getId());
    }

    @Override
    public void setupRotations(Mob entity, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTicks) {
        applyBodyTransform(entity, poseStack, partialTicks, true);
    }

    @Override
    public void setupGeckoRotations(Mob entity, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTicks) {
        applyBodyTransform(entity, poseStack, partialTicks, false);
    }

    private static void applyBodyTransform(Mob entity, PoseStack poseStack, float partialTicks, boolean bedrockCoordinateSpace) {
        if (!isEnabled() || !(entity instanceof EntityMaid)) {
            return;
        }
        ItemStack stack = entity.getItemInHand(InteractionHand.MAIN_HAND);
        if (stack.isEmpty()) {
            return;
        }
        ISlashBladeState state = stack.getCapability(CapabilitySlashBlade.BLADESTATE).orElse(null);
        if (state == null) {
            return;
        }

        float comboRot = UserPoseOverrider.getInterpolatedComboRotation(state, entity, partialTicks);
        if (comboRot != 0.0F) {
            // Bedrock renderers subsequently apply scale(-1, -1, 1) which inverts Y-axis rotation sign.
            float appliedYaw = bedrockCoordinateSpace ? -comboRot : comboRot;
            poseStack.mulPose(Axis.YP.rotationDegrees(appliedYaw));
        }

        float leanDegrees = computeAttackLeanDegrees(entity, state, partialTicks);
        if (leanDegrees > 0.01F) {
            poseStack.mulPose(Axis.XP.rotationDegrees(-leanDegrees));
        }

        markBodyRotated(entity.getId());
    }

    private static float computeAttackLeanDegrees(Mob entity, ISlashBladeState state, float partialTicks) {
        Map.Entry<Integer, ResourceLocation> entry = state.peekCurrentComboStateTicks(entity);
        ResourceLocation currentId = entry.getValue();
        float elapsed = Math.max(0.0F, entry.getKey() - 1.0F + partialTicks);
        if (BladeMoves.isActiveAttackState(currentId)) {
            float ramp = Mth.clamp(elapsed / LEAN_RAMP_TICKS, 0.0F, 1.0F);
            float scale = BladeMoves.RAPID_SLASH.equals(currentId) ? 1.35F : 1.0F;
            return MAX_ATTACK_LEAN_DEGREES * ramp * scale;
        }
        if (BladeMoves.isEndOrSheathState(currentId) && !BladeMoves.isNoneOrStandby(currentId)) {
            float decay = 1.0F - Mth.clamp(elapsed / LEAN_RECOVER_TICKS, 0.0F, 1.0F);
            return MAX_ATTACK_LEAN_DEGREES * decay;
        }
        return 0.0F;
    }
}

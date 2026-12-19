package net.mrqx.slashblade.maidpower.client.renderer;

import com.github.tartaricacid.touhoulittlemaid.client.model.bedrock.BedrockModel;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.animated.ILocationModel;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.util.RenderUtils;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mods.flammpfeil.slashblade.capability.slashblade.CapabilitySlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.client.renderer.layers.LayerMainBlade;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.combo.BladePoseSpace;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.util.TimeValueHelper;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.mrqx.slashblade.maidpower.client.animation.MaidBladeBodyAnimation;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.Map;

public class LayerMaidBladeRenderer<T extends Mob, M extends EntityModel<T>> extends LayerMainBlade<T, M> {
    public LayerMaidBladeRenderer(RenderLayerParent<T, M> entityRendererIn) {
        super(entityRendererIn);
    }

    @Override
    public void render(@NotNull PoseStack matrixStack, @NotNull MultiBufferSource bufferIn, int lightIn, @NotNull T entity, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        this.renderOffhandItem(matrixStack, bufferIn, lightIn, entity);

        ItemStack stack = entity.getItemInHand(InteractionHand.MAIN_HAND);
        if (stack.isEmpty()) {
            return;
        }

        ISlashBladeState s = stack.getCapability(CapabilitySlashBlade.BLADESTATE).orElse(null);
        if (s == null) {
            return;
        }

        Map.Entry<Integer, ResourceLocation> comboStateTicks = s.peekCurrentComboStateTicks(entity);
        ComboState combo = ComboStateRegistry.REGISTRY.get().getValue(comboStateTicks.getValue());
        if (combo == null) {
            combo = ComboStateRegistry.NONE.get();
        }

        float renderElapsedTicks = entity.level().isClientSide
            ? Math.max(0.0F, comboStateTicks.getKey() - 1 + partialTicks)
            : comboStateTicks.getKey() + partialTicks;

        double time = TimeValueHelper.getMSecFromTicks(renderElapsedTicks);

        if (combo == ComboStateRegistry.NONE.get()) {
            ComboState rootCombo = ComboStateRegistry.REGISTRY.get().getValue(s.getComboRoot());
            combo = rootCombo != null ? rootCombo : ComboStateRegistry.STANDBY.get();
        }

        double maxSeconds = this.getMaxSeconds(combo);
        double start = TimeValueHelper.getMSecFromFrames(combo.getStartFrame());
        double end = TimeValueHelper.getMSecFromFrames(combo.getEndFrame());
        double speed = combo.getSpeed() <= 0.0f ? 1.0 : combo.getSpeed();
        double span = Math.min(maxSeconds, Math.abs(end - start)) / speed;

        if (span > 0.0) {
            if (combo.getLoop()) {
                time = time % span;
            }
            time = Math.min(span, time);
        } else {
            time = 0.0;
        }

        time = start + time * speed;

        this.renderMainBlade(matrixStack, bufferIn, lightIn, entity, partialTicks, stack, s, combo, time);
    }

    @Override
    public void renderOffhandItem(PoseStack matrixStack, MultiBufferSource bufferIn, int lightIn, T entity) {
    }

    @SuppressWarnings("rawtypes")
    @Override
    public void setUserPose(PoseStack matrixStack, T entity, float partialTicks, @Nullable ISlashBladeState state, BladePoseSpace poseSpace) {
        M model = getParentModel();
        if (model instanceof BedrockModel bedrockModel && bedrockModel.hasWaistPositioningModel(HumanoidArm.LEFT)) {
            bedrockModel.translateToPositioningWaist(HumanoidArm.LEFT, matrixStack);
        } else if (model instanceof ILocationModel iLocationModel) {
            RenderUtils.prepMatrixForLocator(matrixStack, iLocationModel.leftHandBones());
        } else {
            matrixStack.translate(0.25F, 0.85, 0.0F);
            matrixStack.mulPose(Axis.XP.rotationDegrees(-20.0F));
        }
        matrixStack.translate(-0.3F, -0.2F, -0.5F);
        matrixStack.mulPose(Axis.YP.rotationDegrees(15.0F));
        if (!MaidBladeBodyAnimation.consumeBodyRotated(entity.getId())) {
            super.setUserPose(matrixStack, entity, partialTicks, state, poseSpace);
        }
    }
}

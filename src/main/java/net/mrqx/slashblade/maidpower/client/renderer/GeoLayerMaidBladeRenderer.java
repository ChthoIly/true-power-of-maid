package net.mrqx.slashblade.maidpower.client.renderer;

import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.GeoLayerRenderer;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.IGeoEntityRenderer;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.animated.ILocationModel;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.util.RenderUtils;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import jp.nyatla.nymmd.MmdException;
import jp.nyatla.nymmd.MmdMotionPlayerGL2;
import jp.nyatla.nymmd.MmdPmdModelMc;
import jp.nyatla.nymmd.MmdVmdMotionMc;
import mods.flammpfeil.slashblade.capability.slashblade.CapabilitySlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.client.renderer.model.BladeModelManager;
import mods.flammpfeil.slashblade.client.renderer.model.BladeMotionManager;
import mods.flammpfeil.slashblade.client.renderer.model.obj.WavefrontObject;
import mods.flammpfeil.slashblade.client.renderer.util.BladeRenderState;
import mods.flammpfeil.slashblade.client.renderer.util.MSAutoCloser;
import mods.flammpfeil.slashblade.event.client.UserPoseOverrider;
import mods.flammpfeil.slashblade.init.DefaultResources;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.util.TimeValueHelper;
import mods.flammpfeil.slashblade.util.VectorHelper;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.mrqx.slashblade.maidpower.TruePowerOfMaid;
import net.mrqx.slashblade.maidpower.client.animation.MaidBladeBodyAnimation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.Map;

public class GeoLayerMaidBladeRenderer<T extends Mob, R extends IGeoEntityRenderer<T>> extends GeoLayerRenderer<T, R> {
    private static final ResourceLocation CREEPER_ARMOR = ResourceLocation.withDefaultNamespace("textures/entity/creeper/creeper_armor.png");

    @Nullable
    private MmdPmdModelMc cachedBladeHolder;
    @Nullable
    private MmdMotionPlayerGL2 cachedMotionPlayer;
    private boolean vmdApplied = false;

    private final float[] boneMatrixBuf = new float[16];
    private final Matrix3f normalMatrixTmp = new Matrix3f();

    public GeoLayerMaidBladeRenderer(R entityRendererIn) {
        super(entityRendererIn);
    }

    @Nullable
    private MmdPmdModelMc getBladeHolder() {
        if (cachedBladeHolder == null) {
            try {
                cachedBladeHolder = new MmdPmdModelMc(ResourceLocation.fromNamespaceAndPath("slashblade", "model/bladeholder.pmd"));
            } catch (IOException | MmdException e) {
                TruePowerOfMaid.LOGGER.warn("Failed to load bladeholder model:", e);
            }
        }
        return cachedBladeHolder;
    }

    @Nullable
    private MmdMotionPlayerGL2 getMotionPlayer() {
        if (cachedMotionPlayer == null) {
            MmdPmdModelMc pmd = getBladeHolder();
            if (pmd == null) {
                return null;
            }
            MmdMotionPlayerGL2 mmp = new MmdMotionPlayerGL2();
            try {
                mmp.setPmd(pmd);
            } catch (MmdException e) {
                TruePowerOfMaid.LOGGER.warn("Failed to bind bladeholder model to motion player:", e);
                return null;
            }
            cachedMotionPlayer = mmp;
        }
        return cachedMotionPlayer;
    }

    @Override
    public GeoLayerMaidBladeRenderer<T, R> copy(R renderer) {
        return new GeoLayerMaidBladeRenderer<>(renderer);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int light, T entity, float limbSwing,
                       float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        ItemStack stack = entity.getItemInHand(InteractionHand.MAIN_HAND);
        if (stack.isEmpty()) {
            return;
        }
        ISlashBladeState state = stack.getCapability(CapabilitySlashBlade.BLADESTATE).orElse(null);
        if (state == null) {
            return;
        }
        MmdMotionPlayerGL2 mmp = getMotionPlayer();
        if (mmp == null) {
            return;
        }
        renderBlade(poseStack, buffer, light, entity, partialTicks, stack, state, mmp);
    }

    private void renderBlade(PoseStack poseStack, MultiBufferSource buffer, int light, T entity, float partialTicks,
                             ItemStack stack, ISlashBladeState state, MmdMotionPlayerGL2 mmp) {
        float yOffset = 1.5F;
        double motionScale = 0.125F;
        double modelScaleBase = 0.0078125F;

        Map.Entry<Integer, ResourceLocation> comboStateTicks = state.peekCurrentComboStateTicks(entity);
        ComboState combo = ComboStateRegistry.REGISTRY.get().getValue(comboStateTicks.getValue());
        if (combo == null) {
            combo = ComboStateRegistry.NONE.get();
        }

        float renderElapsedTicks = entity.level().isClientSide
            ? Math.max(0.0F, comboStateTicks.getKey() - 1 + partialTicks)
            : comboStateTicks.getKey() + partialTicks;

        double time = TimeValueHelper.getMSecFromTicks(renderElapsedTicks);

        if (combo == ComboStateRegistry.NONE.get()) {
            ComboState rootCombo = ComboStateRegistry.REGISTRY.get().getValue(state.getComboRoot());
            combo = rootCombo != null ? rootCombo : ComboStateRegistry.STANDBY.get();
        }

        MmdVmdMotionMc motion = BladeMotionManager.getInstance().getMotion(combo.getMotionLoc());
        if (motion == null && !vmdApplied) {
            return;
        }

        double maxSeconds = motion != null ? TimeValueHelper.getMSecFromFrames(motion.getMaxFrame()) : 0.0;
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

        try {
            if (motion != null) {
                mmp.setVmd(motion);
                vmdApplied = true;
            }
            mmp.updateMotionBones((float) time);
            mmp.updateSkinningMatrices();
        } catch (MmdException e) {
            TruePowerOfMaid.LOGGER.warn("Failed to update maid blade motion:", e);
        }

        try (MSAutoCloser ignored = MSAutoCloser.pushMatrix(poseStack)) {
            setUserPose(poseStack, entity, partialTicks, state);
            poseStack.translate(0.0F, yOffset, 0.0F);
            poseStack.scale((float) motionScale, (float) motionScale, (float) motionScale);
            poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
            ResourceLocation textureLocation = state.getTexture().orElse(DefaultResources.resourceDefaultTexture);
            WavefrontObject obj = BladeModelManager.getInstance().getModel(state.getModel().orElse(DefaultResources.resourceDefaultModel));
            renderBladePart(poseStack, buffer, light, stack, obj, mmp, modelScaleBase, motionScale, state, textureLocation);
            renderSheathPart(poseStack, buffer, light, stack, obj, mmp, modelScaleBase, motionScale, state, textureLocation, entity, partialTicks);
        }
    }

    private void applyHardpoint(PoseStack poseStack, MmdMotionPlayerGL2 mmp, String boneName) {
        int idx = mmp.getBoneIndexByName(boneName);
        if (idx < 0) {
            return;
        }
        mmp._skinning_mat[idx].getValue(boneMatrixBuf);
        Matrix4f mat = VectorHelper.matrix4fFromArray(boneMatrixBuf);
        poseStack.scale(-1.0F, 1.0F, 1.0F);
        PoseStack.Pose entry = poseStack.last();
        entry.pose().mul(mat);
        entry.normal().mul(normalMatrixTmp.set(mat).invert().transpose());
        poseStack.scale(-1.0F, 1.0F, 1.0F);
    }

    private void renderBladePart(PoseStack poseStack, MultiBufferSource buffer, int light, ItemStack stack, WavefrontObject obj,
                                 MmdMotionPlayerGL2 mmp, double modelScaleBase, double motionScale,
                                 ISlashBladeState state, ResourceLocation textureLocation) {
        try (MSAutoCloser ignored = MSAutoCloser.pushMatrix(poseStack)) {
            applyHardpoint(poseStack, mmp, "hardpointA");
            float modelScale = (float) (modelScaleBase * ((double) 1.0F / motionScale));
            poseStack.scale(modelScale, modelScale, modelScale);
            String part = state.isBroken() ? "blade_damaged" : "blade";
            BladeRenderState.renderOverrided(stack, obj, part, textureLocation, poseStack, buffer, light);
            BladeRenderState.renderOverridedLuminous(stack, obj, part + "_luminous", textureLocation, poseStack, buffer, light);
        }
    }

    private void renderSheathPart(PoseStack poseStack, MultiBufferSource buffer, int light, ItemStack stack, WavefrontObject obj,
                                  MmdMotionPlayerGL2 mmp, double modelScaleBase, double motionScale,
                                  ISlashBladeState state, ResourceLocation textureLocation, T entity, float partialTicks) {
        try (MSAutoCloser ignored = MSAutoCloser.pushMatrix(poseStack)) {
            applyHardpoint(poseStack, mmp, "hardpointB");
            float modelScale = (float) (modelScaleBase * ((double) 1.0F / motionScale));
            poseStack.scale(modelScale, modelScale, modelScale);
            BladeRenderState.renderOverrided(stack, obj, "sheath", textureLocation, poseStack, buffer, light);
            BladeRenderState.renderOverridedLuminous(stack, obj, "sheath_luminous", textureLocation, poseStack, buffer, light);
            if (state.isCharged(entity)) {
                float f = (float) entity.tickCount + partialTicks;
                BladeRenderState.renderChargeEffect(stack, f, obj, "effect", CREEPER_ARMOR, poseStack, buffer, light);
            }
        }
    }

    public void setUserPose(PoseStack poseStack, T entity, float partialTicks) {
        setUserPose(poseStack, entity, partialTicks, null);
    }

    public void setUserPose(PoseStack poseStack, T entity, float partialTicks, @Nullable ISlashBladeState state) {
        ILocationModel model = getLocationModel(entity);
        RenderUtils.prepMatrixForLocator(poseStack, model.leftHandBones());
        poseStack.translate(-0.35F, -0.8F, -0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(15.0F));
        if (!MaidBladeBodyAnimation.consumeBodyRotated(entity.getId())) {
            float comboRot = state != null
                ? UserPoseOverrider.getInterpolatedComboRotation(state, entity, partialTicks)
                : UserPoseOverrider.getInterpolatedComboRotation(entity, partialTicks);
            if (comboRot != 0.0F) {
                poseStack.mulPose(Axis.YP.rotationDegrees(comboRot));
            }
        }
    }
}

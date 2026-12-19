package net.mrqx.slashblade.maidpower.event;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.mrqx.slashblade.maidpower.config.TruePowerOfMaidCommonConfig;
import net.mrqx.slashblade.maidpower.entity.ISlashBladeMaid;
import net.mrqx.slashblade.maidpower.entity.ai.combat.BladeMoves;
import net.mrqx.slashblade.maidpower.item.SlashBladeMaidBauble;

@Mod.EventBusSubscriber
public class DoSlashHandler {
    public static final String LAST_DO_SLASH_TIME = "truePowerOfMaid.lastDoSlashTime";

    @SubscribeEvent
    public static void onDoSlashEvent(SlashBladeEvent.DoSlashEvent event) {
        if (event.getUser() instanceof EntityMaid maid) {
            long gameTime = maid.level().getGameTime();
            CompoundTag data = maid.getPersistentData();
            data.putLong(LAST_DO_SLASH_TIME, gameTime);
            if (maid instanceof ISlashBladeMaid slashBladeMaid) {
                slashBladeMaid.getCombatContext().recordSlash(gameTime);
            }
            if (TruePowerOfMaidCommonConfig.isShowcaseStyle() && maid.level() instanceof ServerLevel serverLevel) {
                maid.getMainHandItem().getCapability(ItemSlashBlade.BLADESTATE).ifPresent(state -> {
                    if (BladeMoves.RAPID_SLASH.equals(state.resolvCurrentComboState(maid))) {
                        serverLevel.sendParticles(
                            ParticleTypes.SWEEP_ATTACK,
                            maid.getX(),
                            maid.getY() + maid.getBbHeight() * 0.5,
                            maid.getZ(),
                            1,
                            0.2,
                            0.1,
                            0.2,
                            0.0
                        );
                        serverLevel.sendParticles(
                            ParticleTypes.END_ROD,
                            maid.getX(),
                            maid.getY() + maid.getBbHeight() * 0.4,
                            maid.getZ(),
                            4,
                            0.3,
                            0.2,
                            0.3,
                            0.02
                        );
                    }
                });
            }
            if (SlashBladeMaidBauble.UnlimitedBladeWorks.checkBauble(maid)) {
                float roll = event.getRoll();
                boolean mute = false;
                boolean critical = event.isCritical();
                double damage = event.getDamage();
                Vec3 pos = maid.position().add(maid.level().random.nextDouble(), maid.level().random.nextDouble(), maid.level().random.nextDouble());
                float xRot = maid.getXRot();
                float yRot = maid.getYRot();

                SlashBladeMaidBauble.UnlimitedBladeWorks.ubwDoSlash(maid, pos, xRot, yRot, roll, mute, critical, damage);
            }
        }
    }
}

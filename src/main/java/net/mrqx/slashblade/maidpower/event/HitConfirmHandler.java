package net.mrqx.slashblade.maidpower.event;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.mrqx.slashblade.maidpower.entity.ISlashBladeMaid;

/**
 * Records SlashBlade hit confirmations on the maid's combat context for whiff detection and follow-up chains.
 */
@Mod.EventBusSubscriber
public class HitConfirmHandler {
    @SubscribeEvent
    public static void onSlashBladeHit(SlashBladeEvent.HitEvent event) {
        if (event.getUser() instanceof EntityMaid maid && maid instanceof ISlashBladeMaid slashBladeMaid) {
            int targetId = event.getTarget() != null ? event.getTarget().getId() : -1;
            slashBladeMaid.getCombatContext().recordHit(maid.level().getGameTime(), targetId);
        }
    }
}

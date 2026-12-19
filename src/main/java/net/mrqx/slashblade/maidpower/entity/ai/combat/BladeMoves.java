package net.mrqx.slashblade.maidpower.entity.ai.combat;

import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.mrqx.slashblade.maidpower.event.ChargeActionHandler;
import net.mrqx.truepower.registry.TruePowerComboStateRegistry;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Centralized registry IDs and state predicates for SlashBlade combo moves.
 * Isolates move ID lookups so upstream SlashBlade changes only touch one file.
 */
public final class BladeMoves {
    public static final ResourceLocation NONE = SlashBlade.prefix("none");
    public static final ResourceLocation STANDBY = SlashBlade.prefix("standby");

    public static final ResourceLocation COMBO_A1 = SlashBlade.prefix("combo_a1");
    public static final ResourceLocation COMBO_A1_END = SlashBlade.prefix("combo_a1_end");
    public static final ResourceLocation COMBO_A2 = SlashBlade.prefix("combo_a2");
    public static final ResourceLocation COMBO_A2_END = SlashBlade.prefix("combo_a2_end");
    public static final ResourceLocation COMBO_C = SlashBlade.prefix("combo_c");
    public static final ResourceLocation COMBO_C_END = SlashBlade.prefix("combo_c_end");
    public static final ResourceLocation COMBO_A3 = SlashBlade.prefix("combo_a3");
    public static final ResourceLocation COMBO_A3_END = SlashBlade.prefix("combo_a3_end");
    public static final ResourceLocation COMBO_A4 = SlashBlade.prefix("combo_a4");
    public static final ResourceLocation COMBO_A4_END = SlashBlade.prefix("combo_a4_end");
    public static final ResourceLocation COMBO_A4_EX = SlashBlade.prefix("combo_a4_ex");
    public static final ResourceLocation COMBO_A4_EX_END = SlashBlade.prefix("combo_a4_ex_end");
    public static final ResourceLocation COMBO_A5 = SlashBlade.prefix("combo_a5");
    public static final ResourceLocation COMBO_A5_END = SlashBlade.prefix("combo_a5_end");

    public static final ResourceLocation COMBO_B1 = SlashBlade.prefix("combo_b1");
    public static final ResourceLocation COMBO_B1_END = SlashBlade.prefix("combo_b1_end");
    public static final ResourceLocation COMBO_B2 = SlashBlade.prefix("combo_b2");
    public static final ResourceLocation COMBO_B3 = SlashBlade.prefix("combo_b3");
    public static final ResourceLocation COMBO_B4 = SlashBlade.prefix("combo_b4");
    public static final ResourceLocation COMBO_B5 = SlashBlade.prefix("combo_b5");
    public static final ResourceLocation COMBO_B6 = SlashBlade.prefix("combo_b6");
    public static final ResourceLocation COMBO_B7 = SlashBlade.prefix("combo_b7");
    public static final ResourceLocation COMBO_B_END = SlashBlade.prefix("combo_b_end");
    public static final ResourceLocation COMBO_B_END2 = SlashBlade.prefix("combo_b_end2");

    public static final ResourceLocation AERIAL_RAVE_A1 = SlashBlade.prefix("aerial_rave_a1");
    public static final ResourceLocation AERIAL_RAVE_A2 = SlashBlade.prefix("aerial_rave_a2");
    public static final ResourceLocation AERIAL_RAVE_A2_END = SlashBlade.prefix("aerial_rave_a2_end");
    public static final ResourceLocation AERIAL_RAVE_A3 = SlashBlade.prefix("aerial_rave_a3");
    public static final ResourceLocation AERIAL_RAVE_B3 = SlashBlade.prefix("aerial_rave_b3");
    public static final ResourceLocation AERIAL_RAVE_B4 = SlashBlade.prefix("aerial_rave_b4");

    public static final ResourceLocation UPPERSLASH = SlashBlade.prefix("upperslash");
    public static final ResourceLocation UPPERSLASH_JUMP = SlashBlade.prefix("upperslash_jump");
    public static final ResourceLocation AERIAL_CLEAVE = SlashBlade.prefix("aerial_cleave");
    public static final ResourceLocation AERIAL_CLEAVE_LOOP = SlashBlade.prefix("aerial_cleave_loop");
    public static final ResourceLocation AERIAL_CLEAVE_LANDING = SlashBlade.prefix("aerial_cleave_landing");

    public static final ResourceLocation RAPID_SLASH = SlashBlade.prefix("rapid_slash");
    public static final ResourceLocation RAPID_SLASH_QUICK = SlashBlade.prefix("rapid_slash_quick");
    public static final ResourceLocation RAPID_SLASH_END = SlashBlade.prefix("rapid_slash_end");
    public static final ResourceLocation RISING_STAR = SlashBlade.prefix("rising_star");

    public static final ResourceLocation JUDGEMENT_CUT = SlashBlade.prefix("judgement_cut");
    public static final ResourceLocation JUDGEMENT_CUT_SLASH = SlashBlade.prefix("judgement_cut_slash");
    public static final ResourceLocation JUDGEMENT_CUT_SLASH_AIR = SlashBlade.prefix("judgement_cut_slash_air");
    public static final ResourceLocation JUDGEMENT_CUT_SLASH_JUST = SlashBlade.prefix("judgement_cut_slash_just");
    public static final ResourceLocation JUDGEMENT_CUT_SLASH_JUST2 = SlashBlade.prefix("judgement_cut_slash_just2");
    public static final ResourceLocation JUDGEMENT_CUT_SHEATH = SlashBlade.prefix("judgement_cut_sheath");
    public static final ResourceLocation JUDGEMENT_CUT_SHEATH_AIR = SlashBlade.prefix("judgement_cut_sheath_air");
    public static final ResourceLocation JUDGEMENT_CUT_SHEATH_JUST = SlashBlade.prefix("judgement_cut_sheath_just");

    public static final ResourceLocation VOID_SLASH = SlashBlade.prefix("void_slash");
    public static final ResourceLocation VOID_SLASH_SHEATH = SlashBlade.prefix("void_slash_sheath");

    private static final Set<ResourceLocation> BIG_FINISHERS = Set.of(
        COMBO_A4, COMBO_A4_END,
        COMBO_A5, COMBO_A5_END,
        COMBO_B7, COMBO_B_END2,
        COMBO_C, COMBO_C_END,
        AERIAL_RAVE_B4, AERIAL_CLEAVE_LANDING,
        VOID_SLASH, VOID_SLASH_SHEATH
    );

    private static final Set<ResourceLocation> FINISHER_STATES = Set.of(
        COMBO_A4, COMBO_A5, COMBO_C, COMBO_B7, COMBO_B_END2,
        AERIAL_RAVE_A3, AERIAL_RAVE_B4, AERIAL_CLEAVE_LANDING,
        RISING_STAR, RAPID_SLASH_END, VOID_SLASH
    );

    private static final Set<ResourceLocation> LONG_WINDUP_MOVES = Set.of(
        COMBO_A4, COMBO_A4_EX, COMBO_A5, COMBO_C, COMBO_B7,
        AERIAL_RAVE_B3, AERIAL_RAVE_B4, AERIAL_CLEAVE, AERIAL_CLEAVE_LOOP,
        RAPID_SLASH, RISING_STAR, VOID_SLASH,
        JUDGEMENT_CUT, JUDGEMENT_CUT_SLASH, JUDGEMENT_CUT_SLASH_AIR,
        JUDGEMENT_CUT_SLASH_JUST, JUDGEMENT_CUT_SLASH_JUST2
    );

    private static final Map<String, ResourceLocation> BY_KEY = buildKeyMap();

    private BladeMoves() {
    }

    private static Map<String, ResourceLocation> buildKeyMap() {
        Map<String, ResourceLocation> map = new HashMap<>(48);
        put(map, NONE);
        put(map, STANDBY);
        put(map, COMBO_A1);
        put(map, COMBO_A1_END);
        put(map, COMBO_A2);
        put(map, COMBO_A2_END);
        put(map, COMBO_C);
        put(map, COMBO_C_END);
        put(map, COMBO_A3);
        put(map, COMBO_A3_END);
        put(map, COMBO_A4);
        put(map, COMBO_A4_END);
        put(map, COMBO_A4_EX);
        put(map, COMBO_A4_EX_END);
        put(map, COMBO_A5);
        put(map, COMBO_A5_END);
        put(map, COMBO_B1);
        put(map, COMBO_B1_END);
        put(map, COMBO_B2);
        put(map, COMBO_B3);
        put(map, COMBO_B4);
        put(map, COMBO_B5);
        put(map, COMBO_B6);
        put(map, COMBO_B7);
        put(map, COMBO_B_END);
        put(map, COMBO_B_END2);
        put(map, AERIAL_RAVE_A1);
        put(map, AERIAL_RAVE_A2);
        put(map, AERIAL_RAVE_A2_END);
        put(map, AERIAL_RAVE_A3);
        put(map, AERIAL_RAVE_B3);
        put(map, AERIAL_RAVE_B4);
        put(map, UPPERSLASH);
        put(map, UPPERSLASH_JUMP);
        put(map, AERIAL_CLEAVE);
        put(map, AERIAL_CLEAVE_LOOP);
        put(map, AERIAL_CLEAVE_LANDING);
        put(map, RAPID_SLASH);
        put(map, RAPID_SLASH_QUICK);
        put(map, RAPID_SLASH_END);
        put(map, RISING_STAR);
        put(map, JUDGEMENT_CUT);
        put(map, JUDGEMENT_CUT_SLASH);
        put(map, JUDGEMENT_CUT_SLASH_AIR);
        put(map, JUDGEMENT_CUT_SLASH_JUST);
        put(map, JUDGEMENT_CUT_SLASH_JUST2);
        put(map, JUDGEMENT_CUT_SHEATH);
        put(map, JUDGEMENT_CUT_SHEATH_AIR);
        put(map, JUDGEMENT_CUT_SHEATH_JUST);
        put(map, VOID_SLASH);
        put(map, VOID_SLASH_SHEATH);
        return Map.copyOf(map);
    }

    private static void put(Map<String, ResourceLocation> map, ResourceLocation id) {
        map.put(id.getPath(), id);
    }

    @Nullable
    public static ResourceLocation byKey(@Nullable String key) {
        if (key == null || key.isEmpty()) {
            return null;
        }
        ResourceLocation known = BY_KEY.get(key);
        if (known != null) {
            return known;
        }
        return key.contains(":") ? ResourceLocation.tryParse(key) : SlashBlade.prefix(key);
    }

    @Nullable
    public static ComboState resolve(@Nullable ResourceLocation id) {
        if (id == null) {
            return null;
        }
        return ComboStateRegistry.REGISTRY.get().getValue(id);
    }

    public static boolean isNoneOrStandby(@Nullable ResourceLocation id) {
        return id == null || NONE.equals(id) || STANDBY.equals(id);
    }

    public static boolean isEndOrSheathState(@Nullable ResourceLocation id) {
        if (id == null) {
            return true;
        }
        if (isNoneOrStandby(id)) {
            return true;
        }
        String path = id.getPath();
        return path.endsWith("_end")
            || path.endsWith("_end2")
            || path.endsWith("_end3")
            || path.contains("_sheath")
            || path.endsWith("_landing");
    }

    /**
     * Returns true when a forced combo start is visually legal (idle, recovery/end state, or finisher tail).
     */
    public static boolean isLegalCancelPoint(LivingEntity entity, @Nullable ResourceLocation currentId) {
        if (isNoneOrStandby(currentId)) {
            return true;
        }
        if (isEndOrSheathState(currentId)) {
            return true;
        }
        ComboState current = resolve(currentId);
        if (current == null) {
            return true;
        }
        ResourceLocation next = current.getNext(entity);
        return NONE.equals(next);
    }

    public static boolean isActiveAttackState(@Nullable ResourceLocation id) {
        return id != null && !isNoneOrStandby(id) && !isEndOrSheathState(id);
    }

    public static boolean isFinisherState(@Nullable ResourceLocation id) {
        return id != null && (FINISHER_STATES.contains(id) || isVoidSlashState(id));
    }

    public static boolean isBigFinisher(@Nullable ResourceLocation id) {
        return id != null && (BIG_FINISHERS.contains(id) || isVoidSlashState(id));
    }

    public static boolean isJudgementCutState(@Nullable ResourceLocation id) {
        if (id == null) {
            return false;
        }
        return ChargeActionHandler.isJudgementCut(id)
            || JUDGEMENT_CUT_SHEATH.equals(id)
            || JUDGEMENT_CUT_SHEATH_AIR.equals(id);
    }

    public static boolean isVoidSlashState(@Nullable ResourceLocation id) {
        if (id == null) {
            return false;
        }
        if (VOID_SLASH.equals(id) || VOID_SLASH_SHEATH.equals(id)) {
            return true;
        }
        return id.equals(TruePowerComboStateRegistry.VOID_SLASH.getId())
            || id.equals(TruePowerComboStateRegistry.VOID_SLASH_SHEATH.getId());
    }

    /**
     * Minimum ticks after entering a move before whiff detection may cancel the route.
     * Prevents false-positive whiff cancels on long wind-up or movement moves.
     */
    public static int getMinWhiffTicks(@Nullable ResourceLocation id) {
        if (id == null) {
            return 10;
        }
        if (isVoidSlashState(id)) {
            return 45;
        }
        if (isJudgementCutState(id)) {
            return 30;
        }
        if (COMBO_A5.equals(id) || COMBO_B7.equals(id)) {
            return 28;
        }
        if (COMBO_C.equals(id) || COMBO_A4.equals(id) || COMBO_A4_EX.equals(id) || RISING_STAR.equals(id)) {
            return 20;
        }
        if (RAPID_SLASH.equals(id) || AERIAL_CLEAVE.equals(id) || AERIAL_CLEAVE_LOOP.equals(id)) {
            return 18;
        }
        if (LONG_WINDUP_MOVES.contains(id)) {
            return 16;
        }
        return 10;
    }

    public static ResourceLocation getCurrentMoveId(ISlashBladeState state, LivingEntity entity) {
        Map.Entry<Integer, ResourceLocation> entry = state.resolvCurrentComboStateTicks(entity);
        return entry.getValue();
    }

    public static boolean isWindowOpen(LivingEntity entity, @Nullable ResourceLocation currentId) {
        if (currentId == null) {
            return false;
        }
        ComboState current = resolve(currentId);
        if (current == null) {
            return false;
        }
        ResourceLocation next = current.getNext(entity);
        return !currentId.equals(next);
    }
}

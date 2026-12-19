package net.mrqx.slashblade.maidpower.config;

import com.google.common.collect.Range;
import com.google.common.collect.RangeMap;
import com.google.common.collect.TreeRangeMap;
import com.google.common.util.concurrent.AtomicDouble;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber
public class TruePowerOfMaidCommonConfig {
    public enum CombatStyle {
        CLASSIC,
        SHOWCASE
    }

    public static final ForgeConfigSpec COMMON_CONFIG;

    public static final ForgeConfigSpec.ConfigValue<List<? extends List<?>>> UNAWAKENED_SOUL_LIST;
    public static final ForgeConfigSpec.IntValue TRUE_POWER_MAX_SOUL_COUNT;
    public static final RangeMap<Double, String> UNAWAKENED_SOUL_RANGE_MAP = TreeRangeMap.create();
    public static double unawakenedSoulTotalRange;

    public static final ForgeConfigSpec.EnumValue<CombatStyle> COMBAT_STYLE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends List<?>>> ROUTE_WEIGHTS;
    public static final ForgeConfigSpec.BooleanValue ANTI_REPEAT;
    public static final ForgeConfigSpec.DoubleValue ZANSHIN_CHANCE;
    public static final ForgeConfigSpec.BooleanValue FOOTWORK_ORBIT;
    public static final ForgeConfigSpec.BooleanValue FOOTWORK_BACKSTEP;
    public static final ForgeConfigSpec.BooleanValue FOOTWORK_FLANK;
    public static final ForgeConfigSpec.BooleanValue DODGE_PROJECTILE;
    public static final ForgeConfigSpec.BooleanValue DODGE_CREEPER;
    public static final ForgeConfigSpec.DoubleValue DODGE_MELEE_CHANCE;
    public static final ForgeConfigSpec.IntValue MIRAGE_FALLBACK_SECONDS;
    public static final ForgeConfigSpec.IntValue SUPER_JUDGEMENT_CUT_MIN_ENEMIES;
    public static final ForgeConfigSpec.BooleanValue ALLOW_BLADE_SLASH_ARTS;
    public static final ForgeConfigSpec.BooleanValue SET_PIECES;
    public static final ForgeConfigSpec.LongValue DEBUG_FIXED_SEED;

    static {
        ForgeConfigSpec.Builder commonBuilder = new ForgeConfigSpec.Builder();

        commonBuilder.comment("TLM: True POWER common settings");

        UNAWAKENED_SOUL_LIST = commonBuilder
            .comment("Set the weight for Unawakened Soul finished products.")
            .defineListAllowEmpty(List.of("unawakened_soul_weight_list"),
                List.of(
                    List.of("true_power_of_maid:soul_of_combo_b", 1.0),
                    List.of("true_power_of_maid:soul_of_combo_c", 1.0),
                    List.of("true_power_of_maid:soul_of_rapid_slash", 1.0),
                    List.of("true_power_of_maid:soul_of_air_combo", 1.0),
                    List.of("true_power_of_maid:soul_of_mirage_blade", 1.0),
                    List.of("true_power_of_maid:soul_of_trick", 1.0),
                    List.of("true_power_of_maid:soul_of_judgement_cut", 1.0),
                    List.of("true_power_of_maid:soul_of_just_judgement_cut", 1.0),
                    List.of("true_power_of_maid:soul_of_void_slash", 1.0),
                    List.of("true_power_of_maid:soul_of_guard", 1.0),
                    List.of("true_power_of_maid:soul_of_health", 1.0),
                    List.of("true_power_of_maid:soul_of_exp", 1.0),
                    List.of("true_power_of_maid:soul_of_power", 0.5),
                    List.of("true_power_of_maid:soul_of_true_power", 0.001)
                ),
                it -> it instanceof List<?> list && list.size() == 2
                    && list.get(0) instanceof String
                    && list.get(1) instanceof Number
                    && ((Number) list.get(1)).doubleValue() >= 0.0);

        TRUE_POWER_MAX_SOUL_COUNT = commonBuilder
            .comment("Set max soul count of. (default: 10)")
            .defineInRange("true_power_max_soul_count", 10, 0, Integer.MAX_VALUE);

        commonBuilder.push("combat");

        COMBAT_STYLE = commonBuilder
            .comment("Maid SlashBlade AI style: SHOWCASE (choreographed combos, footwork, and set pieces) or CLASSIC (legacy behavior). (default: SHOWCASE)")
            .defineEnum("combat_style", CombatStyle.SHOWCASE);

        ROUTE_WEIGHTS = commonBuilder
            .comment("Override base weights for combo routes in SHOWCASE style. Set weight to 0.0 to disable a route. Format: [[\"G-A\", 1.0], ...]")
            .defineListAllowEmpty(List.of("route_weights"),
                List.of(
                    List.of("G-A", 1.0),
                    List.of("G-AEX", 1.2),
                    List.of("G-A2", 0.8),
                    List.of("G-C", 1.1),
                    List.of("G-B", 1.1),
                    List.of("G-Bs", 0.9),
                    List.of("L-U", 0.9),
                    List.of("L-R", 0.9),
                    List.of("L-AU", 0.8),
                    List.of("A-A", 1.0),
                    List.of("A-B", 1.2),
                    List.of("A-C", 0.9),
                    List.of("D-R", 1.0),
                    List.of("D-RR", 1.1),
                    List.of("R-JC", 1.0),
                    List.of("V-S", 1.3),
                    List.of("SP-IAI", 0.85),
                    List.of("SP-SKY_DANCE", 0.95),
                    List.of("SP-FLURRY_CUT", 0.95),
                    List.of("SP-BACKSTAB", 0.9),
                    List.of("SP-SWORD_ARRAY", 0.95),
                    List.of("SP-JC_CHAIN", 1.05),
                    List.of("SP-VOID_DOMAIN", 1.4),
                    List.of("SP-AIR_CHASE", 1.2)
                ),
                it -> it instanceof List<?> list && list.size() == 2
                    && list.get(0) instanceof String
                    && list.get(1) instanceof Number
                    && ((Number) list.get(1)).doubleValue() >= 0.0);

        ANTI_REPEAT = commonBuilder
            .comment("Reduce weight of recently performed combo routes to prevent repetitive loops. (default: true)")
            .define("anti_repeat", true);

        ZANSHIN_CHANCE = commonBuilder
            .comment("Minimum probability of holding a brief zanshin sheath pause after big finishers. (default: 0.3)")
            .defineInRange("zanshin_chance", 0.3, 0.0, 1.0);

        FOOTWORK_ORBIT = commonBuilder
            .comment("Enable lateral strafe/orbit footwork between combos. (default: true)")
            .define("footwork_orbit", true);

        FOOTWORK_BACKSTEP = commonBuilder
            .comment("Enable short backstep hops after finishers when safe ground exists behind the maid. (default: true)")
            .define("footwork_backstep", true);

        FOOTWORK_FLANK = commonBuilder
            .comment("Enable flanking Trick teleports behind the target when Trick soul is equipped. (default: true)")
            .define("footwork_flank", true);

        DODGE_PROJECTILE = commonBuilder
            .comment("Enable evasive footwork/trick against incoming hostile projectiles. (default: true)")
            .define("dodge_projectile", true);

        DODGE_CREEPER = commonBuilder
            .comment("Enable evasive footwork/trick away from swelling Creepers. (default: true)")
            .define("dodge_creeper", true);

        DODGE_MELEE_CHANCE = commonBuilder
            .comment("Optional chance to evade incoming melee hits (changes survivability/balance). (default: 0.0)")
            .defineInRange("dodge_melee_chance", 0.0, 0.0, 1.0);

        MIRAGE_FALLBACK_SECONDS = commonBuilder
            .comment("Seconds a ready Mirage Blade art waits for choreography before falling back to automatic casting. (default: 5)")
            .defineInRange("mirage_fallback_seconds", 5, 1, 60);

        SUPER_JUDGEMENT_CUT_MIN_ENEMIES = commonBuilder
            .comment("Minimum nearby enemies required to trigger Judgement Cut End in SHOWCASE style (unless facing a high-HP boss). (default: 3)")
            .defineInRange("super_judgement_cut_min_enemies", 3, 1, 32);

        ALLOW_BLADE_SLASH_ARTS = commonBuilder
            .comment("Allow maids with Soul of Judgement Cut to trigger their blade's native non-Judgement Cut Slash Arts without Unlimited Blade Works. (default: false)")
            .define("allow_blade_slash_arts", false);

        SET_PIECES = commonBuilder
            .comment("Enable multi-step choreographed signature set-piece routines in SHOWCASE style. (default: true)")
            .define("set_pieces", true);

        DEBUG_FIXED_SEED = commonBuilder
            .comment("Optional fixed RNG seed for deterministic showcase combat replay (0 = use normal entity random). (default: 0)")
            .defineInRange("debug_fixed_seed", 0L, Long.MIN_VALUE, Long.MAX_VALUE);

        commonBuilder.pop();

        COMMON_CONFIG = commonBuilder.build();
    }

    public static boolean isShowcaseStyle() {
        return COMBAT_STYLE.get() == CombatStyle.SHOWCASE;
    }

    public static Map<String, Double> getRouteWeightOverrides() {
        List<? extends List<?>> entries = ROUTE_WEIGHTS.get();
        if (entries == null || entries.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Double> map = new HashMap<>(entries.size());
        for (List<?> entry : entries) {
            if (entry.size() == 2 && entry.get(0) instanceof String id && entry.get(1) instanceof Number weight) {
                map.put(id, Math.max(0.0, weight.doubleValue()));
            }
        }
        return map;
    }

    @SubscribeEvent
    public static void onServerStartingEvent(ServerStartingEvent event) {
        UNAWAKENED_SOUL_RANGE_MAP.clear();
        Map<String, Double> unawakenedSoulMap = new HashMap<>(16);
        UNAWAKENED_SOUL_LIST.get().forEach(chance -> unawakenedSoulMap.put((String) (chance.get(0)), ((Number) (chance.get(1))).doubleValue()));
        List<Map.Entry<String, Double>> sortedList = new ArrayList<>(unawakenedSoulMap.entrySet());
        sortedList.sort(Map.Entry.comparingByValue());
        AtomicDouble total = new AtomicDouble(0);
        sortedList.forEach(entry -> UNAWAKENED_SOUL_RANGE_MAP.put(Range.closedOpen(total.getAndAdd(entry.getValue()), total.get() + entry.getValue()), entry.getKey()));
        unawakenedSoulTotalRange = total.get();
    }
}

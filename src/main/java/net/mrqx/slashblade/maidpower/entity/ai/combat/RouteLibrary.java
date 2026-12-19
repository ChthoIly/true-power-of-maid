package net.mrqx.slashblade.maidpower.entity.ai.combat;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Registry of all choreographed combo routes.
 * Pure Java (no Minecraft/Forge types).
 */
public final class RouteLibrary {
    private static final Map<String, ComboRoute> ROUTES_BY_ID = new LinkedHashMap<>();
    private static final List<ComboRoute> ALL_ROUTES;

    static {
        // === Ground routes ===
        register(ComboRoute.builder("G-A", ComboRoute.Category.GROUND)
            .weight(1.0)
            .allowsRiding(true)
            .requiresGrounded(true)
            .bigFinisher()
            .requiresSituation(CombatSituation::withinMeleeRange)
            .steps(
                RouteStep.forceStart("combo_a1", 25, true),
                RouteStep.progress("combo_a2", 25, true),
                RouteStep.progress("combo_a3", 30, true),
                RouteStep.progress("combo_a4", 45, false)
            )
            .build());

        register(ComboRoute.builder("G-AEX", ComboRoute.Category.GROUND)
            .weight(1.2)
            .allowsRiding(true)
            .requiresGrounded(true)
            .highDamage()
            .bigFinisher()
            .requiresAbility(MaidBladeAbilities::powered)
            .requiresSituation(CombatSituation::withinMeleeRange)
            .steps(
                RouteStep.forceStart("combo_a1", 25, true),
                RouteStep.progress("combo_a2", 25, true),
                RouteStep.progress("combo_a3", 30, true),
                RouteStep.progress("combo_a4_ex", 40, false),
                RouteStep.progress("combo_a5", 65, false)
            )
            .build());

        register(ComboRoute.builder("G-A2", ComboRoute.Category.GROUND)
            .weight(0.8)
            .allowsRiding(true)
            .requiresGrounded(true)
            .shortRoute()
            .requiresSituation(CombatSituation::withinMeleeRange)
            .steps(
                RouteStep.forceStart("combo_a1", 25, true),
                RouteStep.progress("combo_a2", 25, true),
                RouteStep.waitFor("combo_a2_end", 30)
            )
            .build());

        register(ComboRoute.builder("G-C", ComboRoute.Category.GROUND)
            .weight(1.1)
            .allowsRiding(true)
            .requiresGrounded(true)
            .bigFinisher()
            .requiresAbility(MaidBladeAbilities::comboC)
            .requiresSituation(CombatSituation::withinMeleeRange)
            .steps(
                RouteStep.forceStart("combo_a1", 25, true),
                RouteStep.progress("combo_a2", 25, true),
                RouteStep.waitFor("combo_a2_end", 30),
                RouteStep.progress("combo_c", 45, false)
            )
            .build());

        register(ComboRoute.builder("G-B", ComboRoute.Category.GROUND)
            .weight(1.1)
            .allowsRiding(true)
            .requiresGrounded(true)
            .wideAoe()
            .highDamage()
            .bigFinisher()
            .requiresAbility(MaidBladeAbilities::comboB)
            .requiresSituation(CombatSituation::withinMeleeRange)
            .steps(
                RouteStep.forceStart("combo_a1", 25, true),
                RouteStep.progress("combo_a2", 25, true),
                RouteStep.progress("combo_a3", 30, true),
                RouteStep.waitFor("combo_a3_end", 30),
                RouteStep.progress("combo_b1", 30, true),
                RouteStep.progress("combo_b2", 25, false),
                RouteStep.progress("combo_b3", 25, false),
                RouteStep.progress("combo_b4", 25, false),
                RouteStep.progress("combo_b5", 25, false),
                RouteStep.progress("combo_b6", 25, false),
                RouteStep.progress("combo_b7", 50, false)
            )
            .build());

        register(ComboRoute.builder("G-Bs", ComboRoute.Category.GROUND)
            .weight(0.9)
            .allowsRiding(true)
            .requiresGrounded(true)
            .wideAoe()
            .bigFinisher()
            .requiresAbility(MaidBladeAbilities::comboB)
            .requiresSituation(CombatSituation::withinMeleeRange)
            .steps(
                RouteStep.forceStart("combo_a1", 25, true),
                RouteStep.progress("combo_a2", 25, true),
                RouteStep.progress("combo_a3", 30, true),
                RouteStep.waitFor("combo_a3_end", 30),
                RouteStep.progress("combo_b1", 30, true),
                RouteStep.progress("combo_b2", 25, false),
                RouteStep.progress("combo_b3", 25, false),
                RouteStep.zanshin(18)
            )
            .build());

        // === Launcher routes ===
        register(ComboRoute.builder("L-U", ComboRoute.Category.LAUNCHER)
            .weight(0.9)
            .allowsRiding(false)
            .requiresGrounded(true)
            .requiresAbility(MaidBladeAbilities::airCombo)
            .requiresSituation(s -> s.distance() <= s.reach() * 1.35)
            .steps(
                RouteStep.forceStart("upperslash", 30, false),
                RouteStep.waitFor("upperslash_jump", 20)
            )
            .build());

        register(ComboRoute.builder("L-R", ComboRoute.Category.LAUNCHER)
            .weight(0.9)
            .allowsRiding(false)
            .requiresGrounded(true)
            .requiresAbility(a -> a.rapidSlash() && a.airCombo())
            .requiresSituation(s -> s.distance() <= Math.max(s.reach() * 2.5, 8.0))
            .steps(
                RouteStep.forceStart("rapid_slash", 30, false),
                RouteStep.hitConfirmStart("rising_star", 30)
            )
            .build());

        register(ComboRoute.builder("L-AU", ComboRoute.Category.LAUNCHER)
            .weight(0.8)
            .allowsRiding(false)
            .requiresGrounded(true)
            .requiresAbility(MaidBladeAbilities::airCombo)
            .requiresSituation(CombatSituation::withinMeleeRange)
            .steps(
                RouteStep.forceStart("combo_a1", 25, true),
                RouteStep.progress("combo_a2", 25, true),
                RouteStep.waitFor("combo_a2_end", 30),
                RouteStep.forceStart("upperslash", 30, false),
                RouteStep.waitFor("upperslash_jump", 20)
            )
            .build());

        // === Aerial routes ===
        register(ComboRoute.builder("A-A", ComboRoute.Category.AERIAL)
            .weight(1.0)
            .allowsRiding(false)
            .requiresAirborne(true)
            .requiresAbility(MaidBladeAbilities::airCombo)
            .requiresSituation(s -> s.distance() <= s.reach() * 1.6)
            .steps(
                RouteStep.forceStart("aerial_rave_a1", 25, false),
                RouteStep.progress("aerial_rave_a2", 25, false),
                RouteStep.progress("aerial_rave_a3", 35, false)
            )
            .build());

        register(ComboRoute.builder("A-B", ComboRoute.Category.AERIAL)
            .weight(1.2)
            .allowsRiding(false)
            .requiresAirborne(true)
            .bigFinisher()
            .requiresAbility(a -> a.airCombo() && a.comboB())
            .requiresSituation(s -> s.distance() <= s.reach() * 1.6)
            .steps(
                RouteStep.forceStart("aerial_rave_a1", 25, false),
                RouteStep.progress("aerial_rave_a2", 25, false),
                RouteStep.waitFor("aerial_rave_a2_end", 25),
                RouteStep.progress("aerial_rave_b3", 35, false),
                RouteStep.progress("aerial_rave_b4", 40, false)
            )
            .build());

        register(ComboRoute.builder("A-C", ComboRoute.Category.AERIAL)
            .weight(0.9)
            .allowsRiding(false)
            .requiresAirborne(true)
            .bigFinisher()
            .requiresSituation(s -> s.maidHeightAboveTarget() > 1.5 || s.distance() <= s.reach() * 2.0)
            .steps(
                RouteStep.forceStart("aerial_cleave", 45, false)
            )
            .build());

        // === Dash routes ===
        register(ComboRoute.builder("D-R", ComboRoute.Category.DASH)
            .weight(1.0)
            .allowsRiding(false)
            .requiresGrounded(true)
            .shortRoute()
            .requiresAbility(MaidBladeAbilities::rapidSlash)
            .requiresSituation(CombatSituation::withinDashRange)
            .steps(
                RouteStep.forceStart("rapid_slash", 35, false)
            )
            .build());

        register(ComboRoute.builder("D-RR", ComboRoute.Category.DASH)
            .weight(1.1)
            .allowsRiding(false)
            .requiresGrounded(true)
            .requiresAbility(a -> a.rapidSlash() && a.powered())
            .requiresSituation(CombatSituation::withinDashRange)
            .steps(
                RouteStep.forceStart("rapid_slash", 30, false),
                RouteStep.progress("rapid_slash_quick", 20, false),
                RouteStep.waitFor("rapid_slash", 20),
                RouteStep.progress("rapid_slash_quick", 20, false),
                RouteStep.waitFor("rapid_slash", 25)
            )
            .build());

        ALL_ROUTES = List.copyOf(ROUTES_BY_ID.values());
    }

    private RouteLibrary() {
    }

    private static void register(ComboRoute route) {
        ROUTES_BY_ID.put(route.id(), route);
    }

    public static List<ComboRoute> allRoutes() {
        return ALL_ROUTES;
    }

    public static Optional<ComboRoute> byId(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(ROUTES_BY_ID.get(id));
    }

    public static Map<String, ComboRoute> routeMap() {
        return Collections.unmodifiableMap(ROUTES_BY_ID);
    }
}

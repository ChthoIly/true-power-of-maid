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

        // === Ranged & Conditional Slash Art routes (M3) ===
        register(ComboRoute.builder("R-JC", ComboRoute.Category.DASH)
            .weight(1.0)
            .allowsRiding(true)
            .anyElevation()
            .shortRoute()
            .bigFinisher()
            .requiresAbility(MaidBladeAbilities::judgementCut)
            .requiresSituation(s -> s.judgementCutReady()
                && s.distance() > s.reach() * 1.15
                && s.distance() <= Math.max(s.reach() * 4.5, 14.0))
            .steps(
                RouteStep.slashArt(35, 3)
            )
            .build());

        register(ComboRoute.builder("V-S", ComboRoute.Category.GROUND)
            .weight(1.3)
            .allowsRiding(true)
            .requiresGrounded(true)
            .wideAoe()
            .highDamage()
            .bigFinisher()
            .requiresAbility(MaidBladeAbilities::voidSlash)
            .requiresSituation(s -> s.voidSlashReady()
                && s.distance() <= Math.max(s.reach() * 2.0, 6.5)
                && (s.nearbyEnemyCount() >= 3 || s.targetHighHp()))
            .steps(
                RouteStep.voidSlash(55),
                RouteStep.zanshin(14)
            )
            .build());

        // === Signature Set Pieces (Plan 7.6) ===
        // 1. 居合一闪: Backstep -> Rapid Slash -> (Powered follow-up) -> Zanshin
        register(ComboRoute.builder("SP-IAI", ComboRoute.Category.SET_PIECE)
            .weight(0.85)
            .minRank(1)
            .allowsRiding(false)
            .requiresGrounded(true)
            .bigFinisher()
            .requiresAbility(MaidBladeAbilities::rapidSlash)
            .requiresSituation(s -> s.backstepEnabled() && s.distance() <= Math.max(s.reach() * 2.2, 7.5))
            .steps(
                RouteStep.backstep(),
                RouteStep.forceStart("rapid_slash", 30, false),
                RouteStep.progress("rapid_slash_quick", 20, false),
                RouteStep.zanshin(16)
            )
            .build());

        // 2. 升空连舞: A1 -> A2 -> UpperSlash -> Jump -> Aerial A1 -> A2 -> B3 -> B4 -> Zanshin
        register(ComboRoute.builder("SP-SKY_DANCE", ComboRoute.Category.SET_PIECE)
            .weight(0.95)
            .minRank(2)
            .allowsRiding(false)
            .requiresGrounded(true)
            .highDamage()
            .bigFinisher()
            .requiresAbility(a -> a.airCombo() && a.comboB())
            .requiresSituation(CombatSituation::withinMeleeRange)
            .steps(
                RouteStep.forceStart("combo_a1", 25, true),
                RouteStep.progress("combo_a2", 25, true),
                RouteStep.waitFor("combo_a2_end", 30),
                RouteStep.forceStart("upperslash", 30, false),
                RouteStep.waitFor("upperslash_jump", 20),
                RouteStep.forceStart("aerial_rave_a1", 30, false),
                RouteStep.progress("aerial_rave_a2", 25, false),
                RouteStep.waitFor("aerial_rave_a2_end", 25),
                RouteStep.progress("aerial_rave_b3", 35, false),
                RouteStep.progress("aerial_rave_b4", 40, false),
                RouteStep.zanshin(16)
            )
            .build());

        // 3. 乱舞收刀: A1 -> A2 -> A3 -> B1..B7 -> Judgement Cut
        register(ComboRoute.builder("SP-FLURRY_CUT", ComboRoute.Category.SET_PIECE)
            .weight(0.95)
            .minRank(2)
            .allowsRiding(true)
            .requiresGrounded(true)
            .wideAoe()
            .highDamage()
            .bigFinisher()
            .requiresAbility(a -> a.comboB() && a.judgementCut())
            .requiresSituation(s -> s.withinMeleeRange() && s.judgementCutReady())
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
                RouteStep.progress("combo_b7", 50, false),
                RouteStep.slashArt(40, 3)
            )
            .build());

        // 4. 回身斩: A1 -> A2 -> C -> Flank Behind -> A1 -> A2 -> A3 -> A4
        register(ComboRoute.builder("SP-BACKSTAB", ComboRoute.Category.SET_PIECE)
            .weight(0.90)
            .minRank(2)
            .allowsRiding(false)
            .requiresGrounded(true)
            .bigFinisher()
            .requiresAbility(a -> a.comboC() && a.canUseTrick())
            .requiresSituation(s -> s.withinMeleeRange() && s.flankEnabled() && s.flankTrickReady())
            .steps(
                RouteStep.forceStart("combo_a1", 25, true),
                RouteStep.progress("combo_a2", 25, true),
                RouteStep.waitFor("combo_a2_end", 30),
                RouteStep.progress("combo_c", 45, false),
                RouteStep.trickFlank(),
                RouteStep.forceStart("combo_a1", 25, true),
                RouteStep.progress("combo_a2", 25, true),
                RouteStep.progress("combo_a3", 30, true),
                RouteStep.progress("combo_a4", 45, false)
            )
            .build());

        // 5. 剑阵: Storm Swords -> AirTrick Approach -> A1 -> A2 -> A3 -> Backstep + Blistering -> Heavy Rain
        register(ComboRoute.builder("SP-SWORD_ARRAY", ComboRoute.Category.SET_PIECE)
            .weight(0.95)
            .minRank(2)
            .allowsRiding(false)
            .requiresGrounded(true)
            .wideAoe()
            .bigFinisher()
            .requiresAbility(a -> a.mirageBlade() && a.canUseTrick() && a.favorabilityLevel() >= 2)
            .requiresSituation(s -> s.stormSwordReady()
                && s.approachTrickReady()
                && s.distance() <= Math.max(s.reach() * 3.5, 11.0))
            .steps(
                RouteStep.mirage(RouteStep.MirageArtKind.STORM),
                RouteStep.trickApproach(),
                RouteStep.forceStart("combo_a1", 25, false),
                RouteStep.progress("combo_a2", 25, false),
                RouteStep.progress("combo_a3", 30, false),
                RouteStep.backstep(),
                RouteStep.mirage(RouteStep.MirageArtKind.BLISTERING),
                RouteStep.mirage(RouteStep.MirageArtKind.HEAVY_RAIN)
            )
            .build());

        // 6. 次元连斩: (Trick Reposition -> Just Judgement Cut) x3 or x5
        register(ComboRoute.builder("SP-JC_CHAIN", ComboRoute.Category.SET_PIECE)
            .weight(1.05)
            .minRank(3)
            .allowsRiding(false)
            .anyElevation()
            .highDamage()
            .bigFinisher()
            .requiresAbility(a -> a.justJudgementCut() && a.canUseTrick())
            .requiresSituation(s -> s.judgementCutReady()
                && s.flankEnabled()
                && s.distance() <= Math.max(s.reach() * 3.5, 12.0))
            .steps(
                RouteStep.slashArt(45, 5),
                RouteStep.zanshin(16)
            )
            .build());

        // 7. 刀界: Spiral Swords -> Void Slash -> Heavy Rain Swords
        register(ComboRoute.builder("SP-VOID_DOMAIN", ComboRoute.Category.SET_PIECE)
            .weight(1.4)
            .minRank(2)
            .allowsRiding(false)
            .requiresGrounded(true)
            .wideAoe()
            .highDamage()
            .bigFinisher()
            .requiresAbility(a -> a.voidSlash() && a.mirageBlade())
            .requiresSituation(s -> s.voidSlashReady()
                && s.distance() <= Math.max(s.reach() * 2.5, 8.0)
                && (s.nearbyEnemyCount() >= 3 || s.targetHighHp()))
            .steps(
                RouteStep.mirage(RouteStep.MirageArtKind.SPIRAL),
                RouteStep.voidSlash(60),
                RouteStep.mirage(RouteStep.MirageArtKind.HEAVY_RAIN),
                RouteStep.zanshin(16)
            )
            .build());

        // 8. 追空: Target airborne -> AirTrick -> Aerial Rave A1-A3 -> TrickDown
        register(ComboRoute.builder("SP-AIR_CHASE", ComboRoute.Category.SET_PIECE)
            .weight(1.2)
            .minRank(1)
            .allowsRiding(false)
            .anyElevation()
            .requiresAbility(a -> a.airCombo() && a.canUseAirTrick())
            .requiresSituation(s -> s.targetAirborne()
                && s.approachTrickReady()
                && s.distance() <= Math.max(s.reach() * 3.5, 11.0))
            .steps(
                RouteStep.trickApproach(),
                RouteStep.forceStart("aerial_rave_a1", 30, false),
                RouteStep.progress("aerial_rave_a2", 25, false),
                RouteStep.progress("aerial_rave_a3", 35, false),
                RouteStep.trickDown()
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

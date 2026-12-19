package net.mrqx.slashblade.maidpower.entity.ai.combat;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoutePlannerTest {
    private final RoutePlanner planner = new RoutePlanner();

    @Test
    void noSoulsGroundedCandidatesMatchBasicGroundRoutes() {
        MaidBladeAbilities noSouls = MaidBladeAbilities.builder().build();
        CombatSituation melee = CombatSituation.builder()
            .distance(2.0)
            .reach(3.5)
            .maidOnGround(true)
            .setPiecesEnabled(true)
            .build();

        Set<String> ids = candidateIds(noSouls, melee);
        assertEquals(Set.of("G-A", "G-A2"), ids);
    }

    @Test
    void comboCUnlocksWithoutReplacingComboA() {
        MaidBladeAbilities comboC = MaidBladeAbilities.builder().comboC(true).build();
        CombatSituation melee = CombatSituation.builder()
            .distance(2.0)
            .reach(3.5)
            .maidOnGround(true)
            .build();

        Set<String> ids = candidateIds(comboC, melee);
        assertEquals(Set.of("G-A", "G-A2", "G-C"), ids);
    }

    @Test
    void comboBUnlocksLongAndShortFlurryAlongsideComboA() {
        MaidBladeAbilities comboB = MaidBladeAbilities.builder().comboB(true).build();
        CombatSituation melee = CombatSituation.builder()
            .distance(2.0)
            .reach(3.5)
            .maidOnGround(true)
            .build();

        Set<String> ids = candidateIds(comboB, melee);
        assertEquals(Set.of("G-A", "G-A2", "G-B", "G-Bs"), ids);
    }

    @Test
    void fullSoulsAirborneCandidatesOnlyIncludeAerialRoutes() {
        MaidBladeAbilities full = MaidBladeAbilities.builder()
            .comboB(true)
            .comboC(true)
            .rapidSlash(true)
            .airCombo(true)
            .powered(true)
            .build();
        CombatSituation airborne = CombatSituation.builder()
            .distance(2.0)
            .reach(3.5)
            .maidOnGround(false)
            .maidHeightAboveTarget(2.5)
            .setPiecesEnabled(false)
            .build();

        Set<String> ids = candidateIds(full, airborne);
        assertEquals(Set.of("A-A", "A-B", "A-C"), ids);
    }

    @Test
    void ridingAndSittingOnlyAllowStationaryRoutes() {
        MaidBladeAbilities riding = MaidBladeAbilities.builder()
            .comboB(true)
            .comboC(true)
            .rapidSlash(true)
            .airCombo(true)
            .trick(true)
            .mirageBlade(true)
            .judgementCut(true)
            .justJudgementCut(true)
            .powered(true)
            .rankLevel(5)
            .riding(true)
            .build();
        CombatSituation melee = CombatSituation.builder()
            .distance(2.0)
            .reach(3.5)
            .maidOnGround(true)
            .judgementCutReady(true)
            .flankTrickReady(true)
            .approachTrickReady(true)
            .setPiecesEnabled(true)
            .build();

        List<ComboRoute> candidates = planner.filterCandidates(riding, melee);
        assertFalse(candidates.isEmpty());
        for (ComboRoute route : candidates) {
            assertTrue(route.allowsRiding(), "Route " + route.id() + " must allow riding");
        }
        Set<String> ids = candidates.stream().map(ComboRoute::id).collect(Collectors.toSet());
        assertFalse(ids.contains("L-U"));
        assertFalse(ids.contains("L-R"));
        assertFalse(ids.contains("D-R"));
        assertFalse(ids.contains("SP-BACKSTAB"));
    }

    @Test
    void antiRepeatPreventsMoreThanTwoConsecutiveIdenticalDrawsOverThousandIterations() {
        MaidBladeAbilities abilities = MaidBladeAbilities.builder()
            .comboB(true)
            .comboC(true)
            .airCombo(true)
            .rapidSlash(true)
            .powered(true)
            .rankLevel(3)
            .build();
        CombatSituation situation = CombatSituation.builder()
            .distance(2.0)
            .reach(3.5)
            .maidOnGround(true)
            .antiRepeatEnabled(true)
            .setPiecesEnabled(true)
            .build();

        Random rng = new Random(20261219L);
        Deque<String> recent = new ArrayDeque<>(3);
        Set<String> distinctSeen = new HashSet<>();
        String prev = null;
        int streak = 0;

        for (int i = 0; i < 1000; i++) {
            Optional<ComboRoute> picked = planner.selectRoute(abilities, situation, new ArrayList<>(recent), rng);
            assertTrue(picked.isPresent());
            String id = picked.get().id();
            distinctSeen.add(id);

            if (id.equals(prev)) {
                streak++;
            } else {
                prev = id;
                streak = 1;
            }
            assertTrue(streak <= 2, "Route " + id + " repeated " + streak + " times consecutively at iteration " + i);

            recent.addFirst(id);
            while (recent.size() > 3) {
                recent.removeLast();
            }
        }
        assertTrue(distinctSeen.size() >= 5, "Expected at least 5 distinct routes, saw: " + distinctSeen);
    }

    @Test
    void zeroWeightRouteIsNeverSelected() {
        MaidBladeAbilities abilities = MaidBladeAbilities.builder()
            .comboC(true)
            .build();
        CombatSituation situation = CombatSituation.builder()
            .distance(2.0)
            .reach(3.5)
            .maidOnGround(true)
            .routeWeightOverrides(Map.of("G-A", 0.0, "G-A2", 0.0))
            .build();

        Set<String> ids = candidateIds(abilities, situation);
        assertEquals(Set.of("G-C"), ids);

        Random rng = new Random(42L);
        for (int i = 0; i < 200; i++) {
            Optional<ComboRoute> picked = planner.selectRoute(abilities, situation, List.of(), rng);
            assertTrue(picked.isPresent());
            assertEquals("G-C", picked.get().id());
        }
    }

    @Test
    void situationalModifiersShiftWeightsAsDesigned() {
        MaidBladeAbilities abilities = MaidBladeAbilities.builder()
            .comboB(true)
            .airCombo(true)
            .rapidSlash(true)
            .powered(true)
            .rankLevel(2)
            .build();
        ComboRoute gB = RouteLibrary.byId("G-B").orElseThrow();
        ComboRoute gA2 = RouteLibrary.byId("G-A2").orElseThrow();
        ComboRoute dR = RouteLibrary.byId("D-R").orElseThrow();
        ComboRoute lU = RouteLibrary.byId("L-U").orElseThrow();

        CombatSituation singleEnemy = CombatSituation.builder().distance(2.0).reach(3.5).nearbyEnemyCount(1).build();
        CombatSituation swarm = CombatSituation.builder().distance(2.0).reach(3.5).nearbyEnemyCount(4).build();
        assertTrue(
            planner.computeWeight(gB, abilities, swarm, List.of(), true)
                > planner.computeWeight(gB, abilities, singleEnemy, List.of(), true)
        );
        assertTrue(
            planner.computeWeight(gA2, abilities, swarm, List.of(), true)
                < planner.computeWeight(gA2, abilities, singleEnemy, List.of(), true)
        );

        CombatSituation lowHp = CombatSituation.builder().distance(2.0).reach(3.5).targetHealthRatio(0.2).build();
        assertTrue(
            planner.computeWeight(gA2, abilities, lowHp, List.of(), true)
                > planner.computeWeight(gA2, abilities, singleEnemy, List.of(), true)
        );

        CombatSituation whiffed = CombatSituation.builder().distance(5.0).reach(3.5).lastActionWhiffed(true).build();
        CombatSituation normalRange = CombatSituation.builder().distance(5.0).reach(3.5).lastActionWhiffed(false).build();
        assertTrue(
            planner.computeWeight(dR, abilities, whiffed, List.of(), true)
                > planner.computeWeight(dR, abilities, normalRange, List.of(), true)
        );

        CombatSituation targetAirborne = CombatSituation.builder().distance(2.0).reach(3.5).targetAirborne(true).build();
        assertTrue(
            planner.computeWeight(lU, abilities, targetAirborne, List.of(), true)
                > planner.computeWeight(lU, abilities, singleEnemy, List.of(), true)
        );
    }

    @Test
    void setPiecesRespectConfigToggleAndRankThreshold() {
        MaidBladeAbilities lowRank = MaidBladeAbilities.builder()
            .comboB(true)
            .judgementCut(true)
            .rankLevel(0)
            .build();
        MaidBladeAbilities highRank = MaidBladeAbilities.builder()
            .comboB(true)
            .judgementCut(true)
            .rankLevel(3)
            .build();
        CombatSituation enabled = CombatSituation.builder()
            .distance(2.0)
            .reach(3.5)
            .judgementCutReady(true)
            .setPiecesEnabled(true)
            .build();
        CombatSituation disabled = CombatSituation.builder()
            .distance(2.0)
            .reach(3.5)
            .judgementCutReady(true)
            .setPiecesEnabled(false)
            .build();

        assertFalse(candidateIds(lowRank, enabled).contains("SP-FLURRY_CUT"));
        assertTrue(candidateIds(highRank, enabled).contains("SP-FLURRY_CUT"));
        assertFalse(candidateIds(highRank, disabled).contains("SP-FLURRY_CUT"));
    }

    @Test
    void rangedSelectionOffersBothRapidSlashAndJudgementCut() {
        MaidBladeAbilities abilities = MaidBladeAbilities.builder()
            .rapidSlash(true)
            .judgementCut(true)
            .build();
        CombatSituation ranged = CombatSituation.builder()
            .distance(6.0)
            .reach(3.5)
            .maidOnGround(true)
            .judgementCutReady(true)
            .setPiecesEnabled(false)
            .build();

        Set<String> ids = candidateIds(abilities, ranged);
        assertTrue(ids.contains("D-R"));
        assertTrue(ids.contains("R-JC"));

        Set<String> drawn = new HashSet<>();
        Random rng = new Random(12345L);
        for (int i = 0; i < 50; i++) {
            planner.selectRoute(abilities, ranged, List.of(), rng).ifPresent(r -> drawn.add(r.id()));
        }
        assertTrue(drawn.contains("D-R") && drawn.contains("R-JC"), "Expected both D-R and R-JC to be drawn, got " + drawn);
    }

    private Set<String> candidateIds(MaidBladeAbilities abilities, CombatSituation situation) {
        return planner.filterCandidates(abilities, situation).stream()
            .map(ComboRoute::id)
            .collect(Collectors.toSet());
    }
}

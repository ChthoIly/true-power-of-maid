package net.mrqx.slashblade.maidpower.entity.ai.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Pure-Java weighted combo route selector with situational modifiers and anti-repeat damping.
 */
public final class RoutePlanner {
    private static final double RECENT_1_MULTIPLIER = 0.25;
    private static final double RECENT_2_MULTIPLIER = 0.50;

    private final List<ComboRoute> routes;

    public RoutePlanner() {
        this(RouteLibrary.allRoutes());
    }

    public RoutePlanner(List<ComboRoute> routes) {
        this.routes = List.copyOf(routes);
    }

    /**
     * Filters all routes down to those legal for the maid's current abilities, situation, and config weights.
     */
    public List<ComboRoute> filterCandidates(MaidBladeAbilities abilities, CombatSituation situation) {
        List<ComboRoute> candidates = new ArrayList<>();
        for (ComboRoute route : routes) {
            if (isCandidate(route, abilities, situation)) {
                candidates.add(route);
            }
        }
        return candidates;
    }

    public boolean isCandidate(ComboRoute route, MaidBladeAbilities abilities, CombatSituation situation) {
        if (resolveBaseWeight(route, situation) <= 0.0) {
            return false;
        }
        if (route.isSetPiece() && !situation.setPiecesEnabled()) {
            return false;
        }
        if ((abilities.riding() || abilities.sitting()) && !route.allowsRiding()) {
            return false;
        }
        if (abilities.rankLevel() < route.minRankLevel()) {
            return false;
        }
        if (route.requiresGrounded() && !situation.maidOnGround()) {
            return false;
        }
        if (route.requiresAirborne() && situation.maidOnGround()) {
            return false;
        }
        if (!route.abilityRequirement().test(abilities)) {
            return false;
        }
        return route.situationRequirement().test(situation);
    }

    public double resolveBaseWeight(ComboRoute route, CombatSituation situation) {
        Double override = situation.routeWeightOverrides().get(route.id());
        if (override != null) {
            return Math.max(0.0, override);
        }
        return Math.max(0.0, route.defaultWeight());
    }

    public double computeWeight(
        ComboRoute route,
        MaidBladeAbilities abilities,
        CombatSituation situation,
        List<String> recentRoutes,
        boolean hasAlternativeCandidate
    ) {
        double weight = resolveBaseWeight(route, situation);
        if (weight <= 0.0) {
            return 0.0;
        }

        // Situational modifiers
        if (situation.nearbyEnemyCount() >= 3) {
            if (route.wideAoeRoute()) {
                weight *= 1.8;
            } else if (route.shortRoute()) {
                weight *= 0.55;
            }
        }

        if (situation.targetAirborne()) {
            if (route.category() == ComboRoute.Category.AERIAL) {
                weight *= 2.5;
            } else if (route.category() == ComboRoute.Category.LAUNCHER) {
                weight *= 1.8;
            }
        }

        if (situation.targetHighHp() && route.highDamageRoute()) {
            weight *= 1.5;
        }

        if (situation.targetHealthRatio() <= 0.30) {
            if (route.shortRoute()) {
                weight *= 1.8;
            } else if (route.category() == ComboRoute.Category.DASH) {
                weight *= 1.6;
            }
        }

        if (situation.lastActionWhiffed() && route.category() == ComboRoute.Category.DASH) {
            weight *= 2.0;
        }

        if (abilities.rankLevel() >= 3) {
            boolean stylishRoute = route.highDamageRoute()
                || route.category() == ComboRoute.Category.LAUNCHER
                || route.category() == ComboRoute.Category.AERIAL
                || route.isSetPiece();
            if (stylishRoute) {
                weight *= 1.0 + 0.08 * (abilities.rankLevel() - 2);
            }
        }

        // Anti-repeat damping + hard cap at 2 consecutive identical draws when alternatives exist
        if (situation.antiRepeatEnabled() && recentRoutes != null && !recentRoutes.isEmpty()) {
            boolean matchesLast = route.id().equals(recentRoutes.get(0));
            boolean matchesSecondLast = recentRoutes.size() >= 2 && route.id().equals(recentRoutes.get(1));
            if (matchesLast && matchesSecondLast && hasAlternativeCandidate) {
                return 0.0;
            }
            if (matchesLast) {
                weight *= RECENT_1_MULTIPLIER;
            }
            if (matchesSecondLast) {
                weight *= RECENT_2_MULTIPLIER;
            }
        }

        return weight;
    }

    public Optional<ComboRoute> selectRoute(
        MaidBladeAbilities abilities,
        CombatSituation situation,
        List<String> recentRoutes,
        Random random
    ) {
        List<ComboRoute> candidates = filterCandidates(abilities, situation);
        if (candidates.isEmpty()) {
            return Optional.empty();
        }

        boolean hasAlternatives = candidates.size() > 1;
        double[] weights = new double[candidates.size()];
        double totalWeight = 0.0;
        for (int i = 0; i < candidates.size(); i++) {
            double w = computeWeight(candidates.get(i), abilities, situation, recentRoutes, hasAlternatives);
            weights[i] = w;
            totalWeight += w;
        }

        if (totalWeight <= 0.0) {
            // Fallback to equal weight among valid candidates if every candidate got damped out
            return Optional.of(candidates.get(random.nextInt(candidates.size())));
        }

        double roll = random.nextDouble() * totalWeight;
        double cumulative = 0.0;
        for (int i = 0; i < candidates.size(); i++) {
            cumulative += weights[i];
            if (roll <= cumulative && weights[i] > 0.0) {
                return Optional.of(candidates.get(i));
            }
        }
        return Optional.of(candidates.get(candidates.size() - 1));
    }
}

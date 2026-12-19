package net.mrqx.slashblade.maidpower.entity.ai.combat;

import java.util.List;
import java.util.function.Predicate;

/**
 * Declarative combo route definition used by {@link RoutePlanner} and executed by {@link MaidBladeCombatBehavior}.
 * Pure Java (no Minecraft/Forge types).
 */
public record ComboRoute(
    String id,
    Category category,
    double defaultWeight,
    int minRankLevel,
    boolean allowsRiding,
    boolean requiresGrounded,
    boolean requiresAirborne,
    boolean shortRoute,
    boolean wideAoeRoute,
    boolean highDamageRoute,
    boolean endsWithBigFinisher,
    Predicate<MaidBladeAbilities> abilityRequirement,
    Predicate<CombatSituation> situationRequirement,
    List<RouteStep> steps
) {
    public enum Category {
        GROUND,
        LAUNCHER,
        AERIAL,
        DASH,
        SET_PIECE
    }

    public ComboRoute {
        steps = List.copyOf(steps);
    }

    public boolean isSetPiece() {
        return category == Category.SET_PIECE;
    }

    public static Builder builder(String id, Category category) {
        return new Builder(id, category);
    }

    public static final class Builder {
        private final String id;
        private final Category category;
        private double defaultWeight = 1.0;
        private int minRankLevel = 0;
        private boolean allowsRiding = false;
        private boolean requiresGrounded = true;
        private boolean requiresAirborne = false;
        private boolean shortRoute = false;
        private boolean wideAoeRoute = false;
        private boolean highDamageRoute = false;
        private boolean endsWithBigFinisher = false;
        private Predicate<MaidBladeAbilities> abilityRequirement = a -> true;
        private Predicate<CombatSituation> situationRequirement = s -> true;
        private List<RouteStep> steps = List.of();

        private Builder(String id, Category category) {
            this.id = id;
            this.category = category;
        }

        public Builder weight(double weight) {
            this.defaultWeight = weight;
            return this;
        }

        public Builder minRank(int rankLevel) {
            this.minRankLevel = rankLevel;
            return this;
        }

        public Builder allowsRiding(boolean value) {
            this.allowsRiding = value;
            return this;
        }

        public Builder requiresGrounded(boolean value) {
            this.requiresGrounded = value;
            if (value) {
                this.requiresAirborne = false;
            }
            return this;
        }

        public Builder requiresAirborne(boolean value) {
            this.requiresAirborne = value;
            if (value) {
                this.requiresGrounded = false;
            }
            return this;
        }

        public Builder anyElevation() {
            this.requiresGrounded = false;
            this.requiresAirborne = false;
            return this;
        }

        public Builder shortRoute() {
            this.shortRoute = true;
            return this;
        }

        public Builder wideAoe() {
            this.wideAoeRoute = true;
            return this;
        }

        public Builder highDamage() {
            this.highDamageRoute = true;
            return this;
        }

        public Builder bigFinisher() {
            this.endsWithBigFinisher = true;
            return this;
        }

        public Builder requiresAbility(Predicate<MaidBladeAbilities> predicate) {
            this.abilityRequirement = predicate;
            return this;
        }

        public Builder requiresSituation(Predicate<CombatSituation> predicate) {
            this.situationRequirement = predicate;
            return this;
        }

        public Builder steps(RouteStep... steps) {
            this.steps = List.of(steps);
            return this;
        }

        public ComboRoute build() {
            return new ComboRoute(
                id,
                category,
                defaultWeight,
                minRankLevel,
                allowsRiding,
                requiresGrounded,
                requiresAirborne,
                shortRoute,
                wideAoeRoute,
                highDamageRoute,
                endsWithBigFinisher,
                abilityRequirement,
                situationRequirement,
                steps
            );
        }
    }
}

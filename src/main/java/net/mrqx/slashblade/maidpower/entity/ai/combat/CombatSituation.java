package net.mrqx.slashblade.maidpower.entity.ai.combat;

import java.util.Collections;
import java.util.Map;

/**
 * Pure-Java snapshot of tactical combat context used by {@link RoutePlanner}.
 */
public record CombatSituation(
    double distance,
    double reach,
    boolean maidOnGround,
    boolean targetAirborne,
    double targetHeightDiff,
    double maidHeightAboveTarget,
    int nearbyEnemyCount,
    double targetHealthRatio,
    boolean targetHighHp,
    boolean lastActionWhiffed,
    boolean voidSlashReady,
    boolean judgementCutReady,
    boolean superJudgementCutReady,
    boolean stormSwordReady,
    boolean spiralSwordReady,
    boolean blisteringSwordReady,
    boolean heavyRainReady,
    boolean flankTrickReady,
    boolean approachTrickReady,
    boolean backstepEnabled,
    boolean flankEnabled,
    boolean setPiecesEnabled,
    boolean antiRepeatEnabled,
    Map<String, Double> routeWeightOverrides
) {
    public CombatSituation {
        routeWeightOverrides = routeWeightOverrides == null
            ? Collections.emptyMap()
            : Collections.unmodifiableMap(routeWeightOverrides);
    }

    public boolean withinMeleeRange() {
        return distance <= reach * 1.25;
    }

    public boolean withinDashRange() {
        return distance > reach * 0.85 && distance <= Math.max(reach * 3.5, 10.0);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private double distance = 2.0;
        private double reach = 3.5;
        private boolean maidOnGround = true;
        private boolean targetAirborne = false;
        private double targetHeightDiff = 0.0;
        private double maidHeightAboveTarget = 0.0;
        private int nearbyEnemyCount = 1;
        private double targetHealthRatio = 1.0;
        private boolean targetHighHp = false;
        private boolean lastActionWhiffed = false;
        private boolean voidSlashReady = false;
        private boolean judgementCutReady = false;
        private boolean superJudgementCutReady = false;
        private boolean stormSwordReady = false;
        private boolean spiralSwordReady = false;
        private boolean blisteringSwordReady = false;
        private boolean heavyRainReady = false;
        private boolean flankTrickReady = false;
        private boolean approachTrickReady = false;
        private boolean backstepEnabled = true;
        private boolean flankEnabled = true;
        private boolean setPiecesEnabled = true;
        private boolean antiRepeatEnabled = true;
        private Map<String, Double> routeWeightOverrides = Collections.emptyMap();

        public Builder distance(double value) {
            this.distance = value;
            return this;
        }

        public Builder reach(double value) {
            this.reach = value;
            return this;
        }

        public Builder maidOnGround(boolean value) {
            this.maidOnGround = value;
            return this;
        }

        public Builder targetAirborne(boolean value) {
            this.targetAirborne = value;
            return this;
        }

        public Builder targetHeightDiff(double value) {
            this.targetHeightDiff = value;
            return this;
        }

        public Builder maidHeightAboveTarget(double value) {
            this.maidHeightAboveTarget = value;
            return this;
        }

        public Builder nearbyEnemyCount(int value) {
            this.nearbyEnemyCount = value;
            return this;
        }

        public Builder targetHealthRatio(double value) {
            this.targetHealthRatio = value;
            return this;
        }

        public Builder targetHighHp(boolean value) {
            this.targetHighHp = value;
            return this;
        }

        public Builder lastActionWhiffed(boolean value) {
            this.lastActionWhiffed = value;
            return this;
        }

        public Builder voidSlashReady(boolean value) {
            this.voidSlashReady = value;
            return this;
        }

        public Builder judgementCutReady(boolean value) {
            this.judgementCutReady = value;
            return this;
        }

        public Builder superJudgementCutReady(boolean value) {
            this.superJudgementCutReady = value;
            return this;
        }

        public Builder stormSwordReady(boolean value) {
            this.stormSwordReady = value;
            return this;
        }

        public Builder spiralSwordReady(boolean value) {
            this.spiralSwordReady = value;
            return this;
        }

        public Builder blisteringSwordReady(boolean value) {
            this.blisteringSwordReady = value;
            return this;
        }

        public Builder heavyRainReady(boolean value) {
            this.heavyRainReady = value;
            return this;
        }

        public Builder flankTrickReady(boolean value) {
            this.flankTrickReady = value;
            return this;
        }

        public Builder approachTrickReady(boolean value) {
            this.approachTrickReady = value;
            return this;
        }

        public Builder backstepEnabled(boolean value) {
            this.backstepEnabled = value;
            return this;
        }

        public Builder flankEnabled(boolean value) {
            this.flankEnabled = value;
            return this;
        }

        public Builder setPiecesEnabled(boolean value) {
            this.setPiecesEnabled = value;
            return this;
        }

        public Builder antiRepeatEnabled(boolean value) {
            this.antiRepeatEnabled = value;
            return this;
        }

        public Builder routeWeightOverrides(Map<String, Double> value) {
            this.routeWeightOverrides = value == null ? Collections.emptyMap() : value;
            return this;
        }

        public CombatSituation build() {
            return new CombatSituation(
                distance,
                reach,
                maidOnGround,
                targetAirborne,
                targetHeightDiff,
                maidHeightAboveTarget,
                nearbyEnemyCount,
                targetHealthRatio,
                targetHighHp,
                lastActionWhiffed,
                voidSlashReady,
                judgementCutReady,
                superJudgementCutReady,
                stormSwordReady,
                spiralSwordReady,
                blisteringSwordReady,
                heavyRainReady,
                flankTrickReady,
                approachTrickReady,
                backstepEnabled,
                flankEnabled,
                setPiecesEnabled,
                antiRepeatEnabled,
                routeWeightOverrides
            );
        }
    }
}

package net.mrqx.slashblade.maidpower.entity.ai.combat;

/**
 * Pure-Java immutable snapshot of a maid's SlashBlade combat capabilities.
 * Kept free of Minecraft/Forge types so {@link RoutePlanner} can be unit-tested directly.
 */
public record MaidBladeAbilities(
    boolean comboB,
    boolean comboC,
    boolean rapidSlash,
    boolean airCombo,
    boolean mirageBlade,
    boolean trick,
    boolean power,
    boolean judgementCut,
    boolean justJudgementCut,
    boolean voidSlash,
    boolean guard,
    boolean truePower,
    boolean unlimitedBladeWorks,
    int favorabilityLevel,
    boolean powered,
    int rankLevel,
    boolean riding,
    boolean sitting,
    boolean guarding
) {
    public boolean isPowerful() {
        return truePower || unlimitedBladeWorks;
    }

    public boolean canMoveFreely() {
        return !riding && !sitting && (!guarding || truePower);
    }

    public boolean canUseAirTrick() {
        return trick && mirageBlade && !riding && !sitting && !guarding;
    }

    public boolean canUseTrick() {
        return trick && !riding && !sitting && !guarding;
    }

    public int maxJustJudgementCutCount() {
        if (!justJudgementCut) {
            return judgementCut ? 1 : 0;
        }
        return truePower ? 5 : 3;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private boolean comboB;
        private boolean comboC;
        private boolean rapidSlash;
        private boolean airCombo;
        private boolean mirageBlade;
        private boolean trick;
        private boolean power;
        private boolean judgementCut;
        private boolean justJudgementCut;
        private boolean voidSlash;
        private boolean guard;
        private boolean truePower;
        private boolean unlimitedBladeWorks;
        private int favorabilityLevel;
        private boolean powered;
        private int rankLevel;
        private boolean riding;
        private boolean sitting;
        private boolean guarding;

        public Builder comboB(boolean value) {
            this.comboB = value;
            return this;
        }

        public Builder comboC(boolean value) {
            this.comboC = value;
            return this;
        }

        public Builder rapidSlash(boolean value) {
            this.rapidSlash = value;
            return this;
        }

        public Builder airCombo(boolean value) {
            this.airCombo = value;
            return this;
        }

        public Builder mirageBlade(boolean value) {
            this.mirageBlade = value;
            return this;
        }

        public Builder trick(boolean value) {
            this.trick = value;
            return this;
        }

        public Builder power(boolean value) {
            this.power = value;
            return this;
        }

        public Builder judgementCut(boolean value) {
            this.judgementCut = value;
            return this;
        }

        public Builder justJudgementCut(boolean value) {
            this.justJudgementCut = value;
            if (value) {
                this.judgementCut = true;
            }
            return this;
        }

        public Builder voidSlash(boolean value) {
            this.voidSlash = value;
            return this;
        }

        public Builder guard(boolean value) {
            this.guard = value;
            return this;
        }

        public Builder truePower(boolean value) {
            this.truePower = value;
            if (value) {
                this.powered = true;
            }
            return this;
        }

        public Builder unlimitedBladeWorks(boolean value) {
            this.unlimitedBladeWorks = value;
            if (value) {
                this.powered = true;
            }
            return this;
        }

        public Builder favorabilityLevel(int value) {
            this.favorabilityLevel = value;
            return this;
        }

        public Builder powered(boolean value) {
            this.powered = value;
            return this;
        }

        public Builder rankLevel(int value) {
            this.rankLevel = value;
            return this;
        }

        public Builder riding(boolean value) {
            this.riding = value;
            return this;
        }

        public Builder sitting(boolean value) {
            this.sitting = value;
            return this;
        }

        public Builder guarding(boolean value) {
            this.guarding = value;
            return this;
        }

        public MaidBladeAbilities build() {
            return new MaidBladeAbilities(
                comboB,
                comboC,
                rapidSlash,
                airCombo,
                mirageBlade,
                trick,
                power,
                judgementCut || justJudgementCut,
                justJudgementCut,
                voidSlash,
                guard,
                truePower,
                unlimitedBladeWorks,
                favorabilityLevel,
                powered,
                rankLevel,
                riding,
                sitting,
                guarding
            );
        }
    }
}

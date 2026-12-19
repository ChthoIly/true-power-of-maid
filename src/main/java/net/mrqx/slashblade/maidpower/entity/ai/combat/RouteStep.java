package net.mrqx.slashblade.maidpower.entity.ai.combat;

import javax.annotation.Nullable;

/**
 * A single executable step inside a {@link ComboRoute}.
 * Pure Java (no Minecraft/Forge types) so routes can be planned and unit-tested offline.
 */
public record RouteStep(
    InputType inputType,
    @Nullable String targetMoveKey,
    int timeoutTicks,
    boolean checkWhiff,
    int durationTicks,
    MirageArtKind mirageArt,
    int repeatCount
) {
    public enum InputType {
        FORCE_START,
        PROGRESS,
        WAIT_FOR_STATE,
        HIT_CONFIRM_START,
        SLASH_ART,
        VOID_SLASH,
        TRICK_FLANK,
        TRICK_APPROACH,
        TRICK_DOWN,
        BACKSTEP,
        ZANSHIN,
        MIRAGE_ART
    }

    public enum MirageArtKind {
        NONE,
        BASE,
        STORM,
        SPIRAL,
        BLISTERING,
        HEAVY_RAIN
    }

    public static RouteStep forceStart(String moveKey, int timeoutTicks, boolean checkWhiff) {
        return new RouteStep(InputType.FORCE_START, moveKey, timeoutTicks, checkWhiff, 0, MirageArtKind.NONE, 1);
    }

    public static RouteStep progress(String expectedMoveKey, int timeoutTicks, boolean checkWhiff) {
        return new RouteStep(InputType.PROGRESS, expectedMoveKey, timeoutTicks, checkWhiff, 0, MirageArtKind.NONE, 1);
    }

    public static RouteStep waitFor(String stateKey, int timeoutTicks) {
        return new RouteStep(InputType.WAIT_FOR_STATE, stateKey, timeoutTicks, false, 0, MirageArtKind.NONE, 1);
    }

    public static RouteStep hitConfirmStart(String moveKey, int timeoutTicks) {
        return new RouteStep(InputType.HIT_CONFIRM_START, moveKey, timeoutTicks, false, 0, MirageArtKind.NONE, 1);
    }

    public static RouteStep slashArt(int timeoutTicks, int repeatCount) {
        return new RouteStep(InputType.SLASH_ART, null, timeoutTicks, false, 0, MirageArtKind.NONE, Math.max(1, repeatCount));
    }

    public static RouteStep voidSlash(int timeoutTicks) {
        return new RouteStep(InputType.VOID_SLASH, "void_slash", timeoutTicks, false, 0, MirageArtKind.NONE, 1);
    }

    public static RouteStep trickFlank() {
        return new RouteStep(InputType.TRICK_FLANK, null, 20, false, 0, MirageArtKind.NONE, 1);
    }

    public static RouteStep trickApproach() {
        return new RouteStep(InputType.TRICK_APPROACH, null, 25, false, 0, MirageArtKind.NONE, 1);
    }

    public static RouteStep trickDown() {
        return new RouteStep(InputType.TRICK_DOWN, null, 25, false, 0, MirageArtKind.NONE, 1);
    }

    public static RouteStep backstep() {
        return new RouteStep(InputType.BACKSTEP, null, 20, false, 10, MirageArtKind.NONE, 1);
    }

    public static RouteStep zanshin(int durationTicks) {
        return new RouteStep(InputType.ZANSHIN, null, durationTicks + 15, false, durationTicks, MirageArtKind.NONE, 1);
    }

    public static RouteStep mirage(MirageArtKind kind) {
        return new RouteStep(InputType.MIRAGE_ART, null, 15, false, 0, kind, 1);
    }
}

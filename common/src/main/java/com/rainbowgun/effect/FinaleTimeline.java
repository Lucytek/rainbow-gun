package com.rainbowgun.effect;

import com.rainbowgun.Round;

/** Timings and sizes of the finales, shared so that server and client play the same scene. */
public final class FinaleTimeline {
    /** Finale timeline (ticks): camera + sky 0-30, arc grows 10-46, gathers 46-64, falls 64-76, impact 76. */
    public static final int FINALE_IMPACT = 76;
    /** The camera gives control back at this tick. */
    public static final int FINALE_END = FINALE_IMPACT + 70;

    /** Speed (blocks per tick) of the wave that runs out from the impact and makes the flowers grow. */
    public static final double WAVE_SPEED = 0.42;
    /** Radius of the ring of flowers. */
    public static final double FLOWER_RADIUS = 9.5;

    /** Ticks after the impact when the wave reaches a spot {@code dist} blocks away (a flower grows there). */
    public static int flowerTick(double dist) {
        return 3 + (int) Math.round(dist / WAVE_SPEED);
    }

    /** Mini cinematic length (ticks): the camera gives control back here. */
    public static final int MINI_END = 72;

    /**
     * Tick when what is left of the body is gone (the target is killed and hidden). Between the strike and this,
     * the client plays the death on the real body: charred and crumbling, the frozen statue toppling...
     */
    public static int miniGone(Round r) {
        return switch (r) {
            case RED -> 54;       // charred, it crumbles into ash
            case BLUE -> 44;      // the frozen statue topples and shatters on the ground
            default -> miniImpact(r);
        };
    }

    /** Tick of each colour's mini finale when the target is destroyed (and disappears). */
    public static int miniImpact(Round r) {
        return switch (r) {
            case RED -> 32;       // the phoenix strikes
            case ORANGE -> 30;    // the rocket bursts high up
            case YELLOW -> 38;    // the sphere overloads
            case GREEN -> 38;     // pulled all the way under
            case BLUE -> 30;      // the crystal shatters
            case INDIGO -> 36;    // crushed into the point of light
            case VIOLET -> 46;    // the last piece of it is sucked into the crack
        };
    }

    /** Height above the ground of the indigo point of light the target orbits. */
    public static double orbitHeight(float h) {
        return Math.max(2.6, h / 2 + 0.9);
    }

    /** Height above its feet where the firework rocket bursts. */
    public static final double ROCKET_HEIGHT = 16;

    private FinaleTimeline() {}
}

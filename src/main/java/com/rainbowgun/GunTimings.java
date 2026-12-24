package com.rainbowgun;

/**
 * Animation lengths in ticks, shared by the server (cooldowns, sounds) and the client renderer
 * (procedural animations), so the sounds always land on the frame where the motion happens.
 */
public final class GunTimings {
    public static final int FIRE = 7;
    /** Reload: gun turns toward the camera and the cylinder swings out. */
    public static final int RELOAD_OPEN = 12;
    /** Spent casings slide out and fall. */
    public static final int RELOAD_EJECT = 15;
    /** One round: comes in, is pushed into its chamber, the cylinder clicks to the next one. */
    public static final int RELOAD_PER_ROUND = 11;
    /** When, inside its slot, a round is seated. */
    public static final int RELOAD_SEAT = 7;
    /** Spin, cylinder closes, gun goes back. */
    public static final int RELOAD_CLOSE = 20;
    public static final int INSPECT = 100;

    private GunTimings() {}

    public static int reload(int spent) {
        return RELOAD_OPEN + RELOAD_EJECT + spent * RELOAD_PER_ROUND + RELOAD_CLOSE;
    }

    /** Tick (from the reload start) when the {@code j}-th inserted round is pushed home. */
    public static int roundSeated(int j) {
        return RELOAD_OPEN + RELOAD_EJECT + j * RELOAD_PER_ROUND + RELOAD_SEAT;
    }

    public static int closeStart(int spent) {
        return RELOAD_OPEN + RELOAD_EJECT + spent * RELOAD_PER_ROUND;
    }
}

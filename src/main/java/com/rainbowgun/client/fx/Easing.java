package com.rainbowgun.client.fx;

import net.minecraft.util.Mth;

/** The easing curves shared by the effects and the cinematics: each takes 0..1 and returns how far the motion is. */
public final class Easing {
    private Easing() {}

    public static float clamp01(float k) {
        return Mth.clamp(k, 0, 1);
    }

    /** Slow start, slow end. */
    public static float ease(float k) {
        k = Mth.clamp(k, 0, 1);
        return k < 0.5f ? 4 * k * k * k : 1 - (float) Math.pow(-2 * k + 2, 3) / 2;
    }

    public static float easeIn(float k) {
        k = clamp01(k);
        return k * k * k;
    }

    public static float easeOut(float k) {
        k = Mth.clamp(k, 0, 1);
        return 1 - (1 - k) * (1 - k) * (1 - k);
    }

    public static float smooth(float k) {
        k = Mth.clamp(k, 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** Goes a little past the end, then settles. */
    public static float backOut(float k) {
        k = Mth.clamp(k, 0, 1) - 1;
        return 1 + k * k * (2.7f * k + 1.7f);
    }

    /** Springs past the end a few times before it settles. */
    public static float elasticOut(float k) {
        k = clamp01(k);
        if (k == 0 || k == 1) return k;
        return (float) (Math.pow(2, -10 * k) * Math.sin((k * 10 - 0.75) * (2 * Math.PI / 3)) + 1);
    }
}

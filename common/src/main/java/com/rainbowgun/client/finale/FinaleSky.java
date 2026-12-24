package com.rainbowgun.client.finale;

import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.finale.FinaleScene.*;

/** The storm over the whole sky, then back to normal (applied by the level mixin). */
public final class FinaleSky {
    private static final int STORM_SKY = 0xFF1C1E27, STORM_FOG = 0xFF25272F, STORM_CLOUD = 0xFF30323A;

    private FinaleSky() {}

    private static float stormK() {
        return active ? ease(time() / 10f) : 0;
    }

    private static float backK() {
        return active ? ease((time() - SKY_BACK) / 50f) : 1;
    }

    private static int sky(int value, int storm) {
        if (!active) return value;
        int c = ARGB.srgbLerp(stormK(), value, storm);
        float fl = lightning(time());
        if (fl > 0) c = ARGB.srgbLerp(fl * 0.35f, c, 0xFF8890A8);
        return ARGB.srgbLerp(backK(), c, value);
    }

    public static int skyColor(int value) {
        return sky(value, STORM_SKY);
    }

    public static int fogColor(int value) {
        return sky(value, STORM_FOG);
    }

    public static int cloudColor(int value) {
        return sky(value, STORM_CLOUD);
    }

    public static float starBrightness(float value) {
        if (!active) return value;
        return Mth.lerp(backK(), value * (1 - stormK()), value);
    }

    public static float skyLight(float value) {
        if (!active) return value;
        float s = Mth.lerp(stormK(), value, value * 0.45f);
        return Mth.lerp(backK(), s, value);
    }
}

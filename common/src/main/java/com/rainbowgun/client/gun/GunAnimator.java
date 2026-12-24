package com.rainbowgun.client.gun;

import com.rainbowgun.Drum;
import com.rainbowgun.GunTimings;
import com.rainbowgun.Round;
import com.rainbowgun.net.GunAnimPayload;

import java.util.ArrayList;
import java.util.List;

import static com.rainbowgun.client.gun.GunModel.STEP;

/**
 * Procedural animation: turns a {@link GunState} into a {@link Pose} (where every moving part
 * is this frame). Times are in ticks; curves are eased by hand for a weighty, cinematic feel.
 */
public final class GunAnimator {
    public static final int EMPTY = 0, SPENT = 1, LOADED = 2;
    /** Cylinder angle (degrees) where the chamber being reloaded sits, facing the camera. */
    private static final float LOAD_ANGLE = 15;

    public static final class Pose {
        public float tx, ty, tz, rx, ry, rz, twirl;
        public float hammer, trigger, swing, spin;
        public final int[] chamber = new int[7];
        /** Round colour index (0-6) of each chamber, for the loaded ones. */
        public final int[] colour = new int[7];
        public final float[] glow = new float[7];
        public float flash;
        public int flashColor;
        /** Rounds travelling into their chamber: {round, chamber, back (px), out (px), tilt (deg)}. */
        public final List<float[]> moving = new ArrayList<>();
        /** Ejected casings: {chamber, back, dx, dy, spin, scale, cylinder angle they left at}. */
        public final List<float[]> casings = new ArrayList<>();
    }

    private GunAnimator() {}

    public static Pose pose(GunState s) {
        Pose p = new Pose();
        int shots = Math.max(0, Math.min(7, s.shots()));
        p.spin = -shots * STEP;
        for (int j = 0; j < 7; j++) {
            int v = s.drum()[j];
            p.chamber[j] = Drum.loaded(v) ? LOADED : v == Drum.SPENT ? SPENT : EMPTY;
            p.colour[j] = Drum.loaded(v) ? v : j;
            p.glow[j] = 0.75f + 0.25f * (float) Math.sin(s.clock() * 0.12 + j * 0.9);
        }
        GunAnims.Anim a = s.anim();
        if (a == null) return p;
        float t = s.time();
        switch (a.action()) {
            case GunAnimPayload.FIRE -> fire(p, a.param(), t);
            case GunAnimPayload.RELOAD -> reload(p, a.param(), t);
            case GunAnimPayload.INSPECT -> inspect(p, a.param(), t);
        }
        if (!s.firstPerson()) {
            // third person: same moving parts, a much smaller body motion
            p.tx *= 0.3f; p.ty *= 0.3f; p.tz *= 0.3f;
            p.rx *= 0.35f; p.ry *= 0.35f; p.rz *= 0.35f;
        }
        return p;
    }

    // ------------------------------------------------------------------ fire

    private static void fire(Pose p, int param, float t) {
        int k = GunAnimPayload.fireChamber(param);
        p.colour[k] = GunAnimPayload.fireColour(param);
        float kick = t < 0.8f ? t / 0.8f : (float) (Math.exp(-(t - 0.8f) * 0.7f) * Math.cos((t - 0.8f) * 0.95f));
        p.rx += 24 * kick;
        p.tz += 2.6f * kick;
        p.ty += 0.5f * kick;
        p.hammer = t < 0.45f ? -34 * (1 - t / 0.45f) : 3 * (float) Math.exp(-(t - 0.45f) * 2);
        p.trigger = t < 1.2f ? 1 : Math.max(0, 1 - (t - 1.2f) / 2.5f);
        float adv = smooth((t - 1.6f) / 3.2f);
        p.spin = -(k + adv) * STEP;
        // the shot is predicted before the server updates the drum: this chamber is spent already
        p.chamber[k] = SPENT;
        p.glow[k] = Math.max(0, 2.5f * (1 - t / 3f));
        p.flash = Math.max(0, 1 - t / 2.2f);
        p.flashColor = Round.of(p.colour[k]).color;
    }

    // ------------------------------------------------------------------ reload

    private static float loadSpin(int j) {
        return LOAD_ANGLE - GunModel.chamberAngle(j);
    }

    private static void reload(Pose p, int param, float t) {
        int mask = GunAnimPayload.reloadMask(param), spentMask = GunAnimPayload.reloadSpentMask(param);
        int spent = Math.max(1, GunAnimPayload.reloadCount(param));
        int[] slot = new int[7];
        int[] order = new int[spent];
        java.util.Arrays.fill(slot, -1);
        for (int j = 0, i = 0; j < 7; j++) if ((mask >> j & 1) != 0 && i < spent) { slot[j] = i; order[i++] = j; }
        int open = GunTimings.RELOAD_OPEN, ejectEnd = open + GunTimings.RELOAD_EJECT, per = GunTimings.RELOAD_PER_ROUND;
        int close = GunTimings.closeStart(spent);
        // body: turn toward the camera, hold, come back
        float w = t < open ? easeInOut(t / open) : t < close + 10 ? 1 : 1 - easeInOut((t - close - 10) / 10f);
        p.ry += 30 * w;
        p.rx += 30 * w;
        p.rz += -26 * w;
        p.tx += -4 * w;
        p.ty += 2.8f * w;
        p.tz += 3.5f * w;
        // cylinder swings out, then snaps back in
        if (t < 3) p.swing = 0;
        else if (t < open) p.swing = 95 * backOut((t - 3) / (open - 3));
        else if (t < close + 6) p.swing = 95;
        else p.swing = 95 * (1 - easeIn(Math.min(1, (t - close - 6) / 4)));
        if (t >= close + 10 && t < close + 14) p.rx += 3 * (float) Math.sin((t - close - 10) / 4 * Math.PI);

        float idle = -GunAnimPayload.reloadOldShots(param) * STEP;
        // spin: still while the casings slide out, then to the first chamber, then one click per round
        float turn = ejectEnd - 6;
        if (t < turn) p.spin = idle;
        else if (t < ejectEnd) p.spin = lerp(idle, loadSpin(order[0]), easeInOut((t - turn) / 6));
        else if (t < close) {
            int i = Math.min(spent - 1, (int) ((t - ejectEnd) / per));
            float in = t - ejectEnd - i * per;
            p.spin = loadSpin(order[i]);
            if (i + 1 < spent && in > per - 3) p.spin = lerp(loadSpin(order[i]), loadSpin(order[i + 1]), easeInOut((in - (per - 3)) / 3));
        } else {
            float from = loadSpin(order[spent - 1]);
            float to = (float) Math.floor((from - 720) / 360) * 360;
            p.spin = lerp(from, to, easeOut(Math.min(1, (t - close) / 9)));
        }

        for (int j = 0; j < 7; j++) {
            boolean wasSpent = (spentMask >> j & 1) != 0;
            if (slot[j] < 0 && !wasSpent) continue;   // kept round (or a chamber left empty): as it is
            float te = t - open;
            if (te < 0) p.chamber[j] = wasSpent ? SPENT : EMPTY;
            else {
                p.chamber[j] = EMPTY;
                if (wasSpent && te < GunTimings.RELOAD_EJECT) {
                    // the ejector rod pushes them all the way out, then they tumble down
                    float slide = 3.6f * easeOut(te / 5);
                    float fly = Math.max(0, te - 4);
                    float dir = (j % 2 == 0 ? 1 : -1) * (0.6f + j * 0.12f);
                    float scale = Math.min(1, (GunTimings.RELOAD_EJECT - te) / 2);
                    p.casings.add(new float[]{j, slide + fly * 0.9f, fly * dir * 0.7f, -0.2f * fly * fly, fly * 40, scale, idle});
                }
            }
            if (slot[j] < 0) continue;
            float ts = t - ejectEnd - slot[j] * per;
            if (ts >= 0 && ts < GunTimings.RELOAD_SEAT) {
                float back, out, tilt;
                if (ts < 5) {
                    float k = easeOut(ts / 5);
                    back = lerp(10, 3.4f, k);
                    out = lerp(4, 0, k);
                    tilt = lerp(-40, 0, k);
                } else {
                    float k = easeIn((ts - 5) / 2);
                    back = lerp(3.4f, 0, k);
                    out = 0;
                    tilt = 0;
                }
                p.moving.add(new float[]{p.colour[j], j, back, out, tilt});
            } else if (ts >= GunTimings.RELOAD_SEAT) {
                p.chamber[j] = LOADED;
                float since = ts - GunTimings.RELOAD_SEAT;
                p.glow[j] = 1 + 2f * (float) Math.exp(-since * 0.45f);
                if (since < 3) p.rx += 2.5f * (float) Math.sin(since / 3 * Math.PI);
            }
        }
        if (t >= open && t < open + 2) p.rx += 2 * (float) Math.sin((t - open) / 2 * Math.PI);
        if (t >= close) for (int j = 0; j < 7; j++) if (slot[j] >= 0) p.chamber[j] = LOADED;
    }

    // ------------------------------------------------------------------ inspect

    private static void inspect(Pose p, int shots, float t) {
        float w = t < 14 ? easeInOut(t / 14) : t < 88 ? 1 : 1 - easeInOut((t - 88) / 12);
        p.ry += 72 * w;
        p.rx += 6 * w;
        p.rz += -8 * w;
        p.tx += -6 * w;
        p.ty += 3 * w;
        p.tz += 2 * w;
        if (t >= 14 && t < 24) p.swing = 90 * backOut((t - 14) / 10);
        else if (t >= 24 && t < 74) p.swing = 90;
        else if (t >= 74 && t < 78) p.swing = 90 * (1 - easeIn((t - 74) / 4));
        float idle = -shots * STEP;
        if (t < 24) p.spin = idle;
        else if (t < 64) p.spin = idle - 360 * easeInOut((t - 24) / 40);
        else if (t < 72) p.spin = idle - 360;
        else p.spin = idle - 360 - 720 * easeOut(Math.min(1, (t - 72) / 7));
        for (int j = 0, k = 0; j < 7; j++) {
            if (p.chamber[j] != LOADED) continue;
            float d = t - (30 + k++ * 6);
            p.glow[j] += 2.2f * (float) Math.exp(-d * d / 6);
        }
        if (t >= 80 && t < 96) p.twirl = 360 * easeInOut((t - 80) / 16);
    }

    // ------------------------------------------------------------------ curves

    static float clamp01(float x) {
        return x < 0 ? 0 : x > 1 ? 1 : x;
    }

    static float smooth(float x) {
        x = clamp01(x);
        return x * x * (3 - 2 * x);
    }

    static float easeInOut(float x) {
        x = clamp01(x);
        return x < 0.5f ? 4 * x * x * x : 1 - (float) Math.pow(-2 * x + 2, 3) / 2;
    }

    static float easeOut(float x) {
        x = clamp01(x);
        return 1 - (1 - x) * (1 - x) * (1 - x);
    }

    static float easeIn(float x) {
        x = clamp01(x);
        return x * x * x;
    }

    static float backOut(float x) {
        x = clamp01(x);
        float c1 = 1.70158f, c3 = c1 + 1;
        return 1 + c3 * (float) Math.pow(x - 1, 3) + c1 * (float) Math.pow(x - 1, 2);
    }

    static float lerp(float a, float b, float k) {
        return a + (b - a) * k;
    }
}

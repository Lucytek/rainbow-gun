package com.rainbowgun.client.fx.trail;

import com.rainbowgun.client.fx.Canvas;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.client.fx.Glow;
import com.rainbowgun.client.fx.Solid;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.rainbowgun.client.fx.Easing.*;

/** Violet: a dark rift twisting along the path, with amethyst splinters circling it until it swallows them. */
final class VoidTrail extends Trail {
    private static final int STRANDS = 2;
    private static final float CLOSE = 18;

    VoidTrail(ShotPath path) {
        super(path);
    }

    /** Points of one strand of the rift; {@code swell} makes room for its glowing sheath. */
    private float[] strand(int k, double head, float t, float swell, List<Vec3> points) {
        int n = (int) Math.max(4, Math.min(110, head / 0.18));
        float[] radius = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            double s = head * i / n;
            float age = path.since(s, t), open = easeOut(age / 3) * (1 - easeIn(age / CLOSE));
            points.add(path.around(s, s * 1.9 - t * 0.35 + k * Math.PI, 0.075 * path.girth(s) * open));
            radius[i] = path.girth(s) * open * swell * (0.075f + 0.025f * (float) Math.sin(s * 4 + t * 0.8));
        }
        return radius;
    }

    @Override
    protected void solids(Canvas c, float t) {
        double head = path.head(t);
        for (int k = 0; k < STRANDS; k++) {
            List<Vec3> points = new ArrayList<>();
            float[] radius = strand(k, head, t, 1, points);
            int[] colors = new int[radius.length];
            for (int i = 0; i < colors.length; i++) colors[i] = i % 6 < 3 ? 0x16041F : 0x34104A;
            Solid.tube(c, points, radius, colors, 8);
        }
        int i = 0;
        for (double s = 0.4; s < head; s += path.step(0.2, 150), i++) splinter(c, i, s, path.since(s, t));
    }

    private void splinter(Canvas c, int i, double s, float age) {
        float life = 14 + 8 * path.random(i, 0), k = age / life;
        if (k >= 1) return;
        // thrown out first, then pulled back in faster and faster
        double r = path.girth(s) * (0.12 + (0.22 + 0.24 * path.random(i, 1)) * easeOut(k * 3)) * (1 - easeIn(k));
        double angle = i * 2.4 + age * (0.16 + 0.3 * k);
        float size = path.girth(s) * (1 - k * k) * (0.13f + 0.16f * path.random(i, 2));
        Vec3 way = path.dir().scale(0.8).add(path.out(angle + 1.6 + age * 0.1));
        int tint = FxDraw.lerpRgb(0xF0C4FF, 0xBF5AF2, path.random(i, 3));
        Solid.centered(c, path.around(s, angle, r), way, size, size * 0.75f, age * 0.25, Solid.GEM, shades(Solid.GEM, 0x6A1FA8, tint), 5);
    }

    @Override
    protected void glows(Canvas c, float t) {
        for (int k = 0; k < STRANDS; k++) {
            List<Vec3> points = new ArrayList<>();
            float[] radius = strand(k, path.head(t), t, 3.4f, points);
            int[] colors = new int[radius.length];
            java.util.Arrays.fill(colors, FxDraw.argb(0.2f * clamp01((CLOSE + 2 - t) / 8), 0xBF5AF2));
            Glow.tube(c, points, radius, colors, 10);
        }
        streak(c, t, 0.5f, 13, 0.3f, 0x9A3AE0);
    }
}

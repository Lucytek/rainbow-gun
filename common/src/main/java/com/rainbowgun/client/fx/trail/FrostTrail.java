package com.rainbowgun.client.fx.trail;

import com.rainbowgun.client.fx.Canvas;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.client.fx.Solid;
import net.minecraft.world.phys.Vec3;

import static com.rainbowgun.client.fx.Easing.*;

/** Blue: ice crystals that shoot out all around the path, then break off and drop, among drifting snow. */
final class FrostTrail extends Trail {
    private static final float BREAK = 12;
    /** Six-sided prism with a point. */
    private static final float[] CRYSTAL = {0, 0, 0.04f, 0.38f, 0.7f, 0.5f, 1, 0};

    FrostTrail(ShotPath path) {
        super(path);
    }

    private void crystal(Canvas c, int i, double s, float age) {
        float fall = clamp01((age - BREAK - 3 * path.random(i, 0)) / 9);
        if (age <= 0 || fall >= 1) return;
        double angle = i * 2.4 + path.random(i, 1);
        Vec3 way = path.out(angle).add(path.dir().scale(0.75 - 0.5 * path.random(i, 2))).add(0, -fall, 0);
        float size = path.girth(s) * backOut(age / 3.5f) * (1 - fall * fall);
        Vec3 base = path.at(s).add(path.out(angle).scale(0.2 * fall)).add(0, -1.1 * fall * fall, 0);
        float width = size * (0.12f + 0.09f * path.random(i, 4));
        int[] colors = {0x2F8FD0, 0x4DB4EC, FxDraw.lerpRgb(0x8FDCFF, 0xD8F5FF, path.random(i, 5)), 0xFFFFFF};
        Solid.turned(c, base, way, size * (0.26f + 0.4f * path.random(i, 3)), width, i, CRYSTAL, colors, 6);
    }

    @Override
    protected void solids(Canvas c, float t) {
        double head = path.head(t);
        int i = 0;
        for (double s = 0.4; s < head; s += path.step(0.22, 130), i++) {
            float age = path.since(s, t);
            crystal(c, i, s, age);
            float k = age / (14 + 10 * path.random(i, 6));
            if (k >= 1) continue;
            Vec3 p = path.around(s, path.random(i, 7) * 6.3 + age * 0.08, 0.12 + 0.5 * easeOut(k) * path.random(i, 8)).add(0, -0.35 * k, 0);
            Solid.cube(c, p, tumble(age * 0.2, path.random(i, 9)), 0.024f * path.girth(s) * (1 - k), i % 3 == 0 ? 0x9FE2FF : 0xF4FCFF);
        }
    }

    @Override
    protected void glows(Canvas c, float t) {
        streak(c, t, 0.45f, 12, 0.32f, 0x30B0FF);
        streak(c, t, 0.1f, 5, 0.9f, 0xE8FAFF);
    }
}

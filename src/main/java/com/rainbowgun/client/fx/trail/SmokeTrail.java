package com.rainbowgun.client.fx.trail;

import com.rainbowgun.client.fx.Canvas;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.client.fx.Solid;
import net.minecraft.world.phys.Vec3;

import static com.rainbowgun.client.fx.Easing.*;

/** Orange: puffs of powder smoke, glowing at first, that swell, roll and thin out, while hot cinders rain down. */
final class SmokeTrail extends Trail {
    SmokeTrail(ShotPath path) {
        super(path);
    }

    @Override
    protected boolean shines() {
        return false;
    }

    @Override
    protected void solids(Canvas c, float t) {
        double head = path.head(t), step = path.step(0.24, 130);
        int i = 0;
        for (double s = 0.3; s < head; s += step, i++) {
            puff(c, i, s, path.since(s, t));
            if (i % 2 == 0) cinder(c, i, s, path.since(s, t));
        }
    }

    private void puff(Canvas c, int i, double s, float age) {
        float life = 15 + 9 * path.random(i, 0), k = age / life;
        if (k >= 1) return;
        float swell = 0.3f + 0.7f * easeOut(age / 7);
        float size = path.girth(s) * swell * (1 - k * k * k) * (0.24f + 0.24f * path.random(i, 1));
        double angle = path.random(i, 2) * Math.PI * 2 + age * 0.05;
        Vec3 p = path.around(s, angle, path.girth(s) * (0.04 + 0.2 * easeOut(k))).add(0, 0.3 * k, 0);
        float cool = clamp01(age / 5 - 0.3f * path.random(i, 3));
        int lit = FxDraw.lerpRgb(0xFFC45A, FxDraw.lerpRgb(0xA89A90, 0x7A6D66, path.random(i, 4)), cool);
        int shade = FxDraw.lerpRgb(0xFF6A10, 0x4A403C, cool);
        // three uneven balls grown into one lump, so it reads as a cloud and not as a bead
        for (int b = 0; b < 3; b++) {
            double around = angle * 2 + b * 2.1 + age * 0.04;
            float part = size * (1 - 0.24f * b);
            Vec3 center = p.add(path.out(around).scale(size * 0.34)).add(path.dir().scale(size * 0.4 * (b - 1)));
            Solid.puff(c, center, part * 0.47f, shade, lit);
        }
    }

    private void cinder(Canvas c, int i, double s, float age) {
        float life = 10 + 9 * path.random(i, 5), k = age / life;
        if (k >= 1) return;
        Vec3 p = path.around(s, path.random(i, 6) * Math.PI * 2, 0.08 + 0.035 * age).add(0, 0.05 * age - 0.009 * age * age, 0);
        Solid.cube(c, p, tumble(age * 0.5, path.random(i, 7)), 0.035f * path.girth(s) * (1 - k), FxDraw.lerpRgb(0xFFD070, 0xB03A08, k));
    }

    @Override
    protected void glows(Canvas c, float t) {
        streak(c, t, 0.45f, 7, 0.4f, 0xFF8A1F);
        streak(c, t, 0.12f, 4, 0.9f, 0xFFE7B8);
    }
}

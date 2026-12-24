package com.rainbowgun.client.fx.trail;

import com.rainbowgun.client.fx.Canvas;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.client.fx.Solid;
import net.minecraft.world.phys.Vec3;

import static com.rainbowgun.client.fx.Easing.*;

/** Red: tongues of fire that lick upward and burn out, with embers floating off. */
final class FlameTrail extends Trail {
    FlameTrail(ShotPath path) {
        super(path);
    }

    @Override
    protected void solids(Canvas c, float t) {
        double head = path.head(t), step = path.step(0.17, 160);
        int i = 0;
        for (double s = 0.3; s < head; s += step, i++) {
            tongue(c, i, s, path.since(s, t), t);
            if (i % 2 == 0) ember(c, i, s, path.since(s, t));
        }
    }

    private void tongue(Canvas c, int i, double s, float age, float t) {
        float life = 9 + 8 * path.random(i, 0), k = age / life;
        if (k >= 1) return;
        float size = path.girth(s) * easeOut(age / 2) * (1 - k * k) * (0.22f + 0.5f * path.random(i, 1) * path.random(i, 7));
        double lean = path.random(i, 2) * Math.PI * 2;
        // first dragged back by the round, then straight up as fire does
        Vec3 way = path.dir().scale(-1.3 * (1 - k)).add(path.out(lean).scale(0.5)).add(0, 0.5 + k, 0)
                .add(path.out(t * 0.9 + i).scale(0.16));
        Vec3 base = path.around(s, lean, 0.05 * path.girth(s)).add(0, k * k * 0.35, 0);
        // yellow heart, orange body, red tip: it cools from the tip down
        int heart = FxDraw.lerpRgb(0xFFF7C0, 0xFFA51F, k * 1.3f), body = FxDraw.lerpRgb(0xFFB52E, 0xE2400F, k * 1.3f);
        int tip = FxDraw.lerpRgb(0xFF4A12, 0x8E1208, k * 1.2f);
        int[] colors = {heart, heart, FxDraw.lerpRgb(heart, body, 0.55f), body, tip, tip};
        Solid.turned(c, base, way, size, size * (1 - 0.3f * k), t * 0.3 + i, Solid.FLAME, colors, 8);
    }

    private void ember(Canvas c, int i, double s, float age) {
        float life = 14 + 10 * path.random(i, 3), k = age / life;
        if (k >= 1) return;
        double angle = path.random(i, 4) * Math.PI * 2;
        Vec3 p = path.around(s, angle, 0.1 + 0.5 * easeOut(k) * path.random(i, 5)).add(path.out(age * 0.35 + i).scale(0.06)).add(0, k * 0.9, 0);
        Solid.cube(c, p, tumble(age * 0.3, path.random(i, 6)), 0.028f * path.girth(s) * (1 - k), FxDraw.lerpRgb(0xFFE07A, 0xC22A10, k));
    }

    @Override
    protected void glows(Canvas c, float t) {
        streak(c, t, 0.5f, 13, 0.3f, 0xFF5A1A);
        streak(c, t, 0.13f, 5, 0.9f, 0xFFE0A0);
    }
}

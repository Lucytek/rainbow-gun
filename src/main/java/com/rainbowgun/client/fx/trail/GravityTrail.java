package com.rainbowgun.client.fx.trail;

import com.rainbowgun.client.fx.Canvas;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.client.fx.Solid;
import net.minecraft.world.phys.Vec3;

import static com.rainbowgun.client.fx.Easing.*;

/** Indigo: rings that open like waves in space and slowly tilt, each with small moons going round it. */
final class GravityTrail extends Trail {
    GravityTrail(ShotPath path) {
        super(path);
    }

    @Override
    protected void solids(Canvas c, float t) {
        double head = path.head(t);
        int i = 0;
        for (double s = 0.9; s < head; s += path.step(0.85, 45), i++) {
            float age = path.since(s, t), k = age / (17 + 5 * path.random(i, 0));
            if (k < 1) ring(c, i, s, age, k);
        }
    }

    private void ring(Canvas c, int i, double s, float age, float k) {
        float girth = path.girth(s), radius = girth * (0.08f + (i % 2 == 0 ? 0.46f : 0.3f) * easeOut(k * 1.3f));
        double turn = i * 1.3 + age * 0.07;
        Vec3 axis = path.dir().add(path.out(turn).scale(0.75 * smooth(k))).normalize();
        float left = 1 - k * k;
        Solid.torus(c, path.at(s), axis, radius, 0.032f * girth * left, 0xD9D6FF, 0x5856D6, 26);
        Vec3 u = axis.cross(path.e1()).normalize(), v = axis.cross(u);
        for (int m = 0; m < 2; m++) {
            double a = age * 0.42 * (i % 2 == 0 ? 1 : -1) + m * Math.PI + i;
            Vec3 p = path.at(s).add(u.scale(Math.cos(a) * radius)).add(v.scale(Math.sin(a) * radius));
            float size = girth * left * (m == 0 ? 0.17f : 0.11f);
            Solid.centered(c, p, axis, size, size, age * 0.2, Solid.BALL, shades(Solid.BALL, 0x3A38A8, m == 0 ? 0xB8B0FF : 0xFFFFFF), 8);
        }
    }

    @Override
    protected void glows(Canvas c, float t) {
        streak(c, t, 0.5f, 14, 0.35f, 0x5856D6);
        streak(c, t, 0.09f, 8, 0.9f, 0xC9C5FF);
    }
}

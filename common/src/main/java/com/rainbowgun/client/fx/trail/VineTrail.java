package com.rainbowgun.client.fx.trail;

import com.rainbowgun.client.fx.Canvas;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.client.fx.Solid;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.rainbowgun.client.fx.Easing.*;

/** Green: vines that braid behind the round, put out leaves and buds, then wither while the leaves fall. */
final class VineTrail extends Trail {
    private static final int VINES = 3;
    private static final float WITHER = 13;

    VineTrail(ShotPath path) {
        super(path);
    }

    @Override
    protected boolean shines() {
        return false;
    }

    private Vec3 vine(int v, double s) {
        double wave = 0.16 + 0.05 * Math.sin(s * 1.9 + v * 2);
        return path.around(s, s * 2.6 + v * Math.PI * 2 / VINES, wave * path.girth(s));
    }

    @Override
    protected void solids(Canvas c, float t) {
        double head = path.head(t);
        for (int v = 0; v < VINES; v++) stem(c, v, head, t);
        int i = 0;
        for (double s = 0.6; s < head; s += path.step(0.3, 110), i++) {
            if (i % 5 == 4) bud(c, i, s, path.since(s, t));
            else leaf(c, i, s, path.since(s, t));
        }
    }

    private void stem(Canvas c, int v, double head, float t) {
        int n = (int) Math.max(4, Math.min(120, head / 0.16));
        List<Vec3> points = new ArrayList<>();
        float[] radius = new float[n + 1];
        int[] colors = new int[n + 1];
        for (int i = 0; i <= n; i++) {
            double s = head * i / n;
            float age = path.since(s, t), dry = clamp01((age - WITHER) / 9);
            points.add(vine(v, s));
            radius[i] = 0.036f * path.girth(s) * easeOut(age / 2.5f) * (1 - dry);
            colors[i] = FxDraw.lerpRgb(i % 4 < 2 ? 0x2E9E48 : 0x237A38, 0x6B5A2E, dry * 1.3f);
        }
        Solid.tube(c, points, radius, colors, 6);
    }

    private void leaf(Canvas c, int i, double s, float age) {
        float grow = backOut((age - 1) / 5), fall = clamp01((age - WITHER) / 10);
        if (age < 1 || fall >= 1) return;
        double angle = s * 2.6 + i % VINES * Math.PI * 2 / VINES;
        Vec3 stem = vine(i % VINES, s).add(path.out(angle + age).scale(fall * 0.25)).add(0, -0.7 * fall * fall, 0);
        Vec3 way = path.out(angle + fall * 3).add(path.dir().scale(0.5 - path.random(i, 0))).add(0, 0.25 - fall, 0).normalize();
        Vec3 side = way.cross(path.dir()).normalize();
        float size = path.girth(s) * grow * (1 - fall * fall) * (0.2f + 0.13f * path.random(i, 1));
        int green = FxDraw.lerpRgb(0x7BE05A, 0x3FBF55, path.random(i, 2));
        Solid.leaf(c, stem, way, side, size, FxDraw.lerpRgb(green, 0xC9A83A, fall), FxDraw.lerpRgb(0x1F8A3C, 0x7A6420, fall));
    }

    private void bud(Canvas c, int i, double s, float age) {
        float grow = backOut((age - 2) / 5), wilt = clamp01((age - WITHER) / 7);
        if (age < 2 || wilt >= 1) return;
        double angle = s * 2.6 + i % VINES * Math.PI * 2 / VINES;
        float size = 0.13f * path.girth(s) * grow * (1 - wilt);
        Solid.turned(c, vine(i % VINES, s), path.out(angle), size, size, age * 0.1, Solid.BALL, shades(Solid.BALL, 0x9BE36B, 0xF6FFB0), 6);
    }

    @Override
    protected void glows(Canvas c, float t) {
        streak(c, t, 0.4f, 9, 0.3f, 0x4BE070);
        streak(c, t, 0.1f, 4, 0.8f, 0xE0FFD0);
    }
}

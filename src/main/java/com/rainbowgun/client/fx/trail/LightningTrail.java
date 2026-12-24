package com.rainbowgun.client.fx.trail;

import com.rainbowgun.client.fx.Canvas;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.client.fx.Glow;
import com.rainbowgun.client.fx.Solid;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.rainbowgun.client.fx.Easing.*;

/** Yellow: a bolt that keeps changing its way, wrapped by thinner arcs, throwing branches and sparks. */
final class LightningTrail extends Trail {
    private static final float BOLT_LIFE = 13;

    LightningTrail(ShotPath path) {
        super(path);
    }

    @Override
    protected void solids(Canvas c, float t) {
        double head = path.head(t), step = path.step(0.3, 110);
        int i = 0;
        for (double s = 0.4; s < head; s += step, i++) {
            float age = path.since(s, t), k = age / (9 + 9 * path.random(i, 0));
            if (k >= 1) continue;
            Vec3 p = path.around(s, path.random(i, 1) * Math.PI * 2, 0.06 + age * 0.05 * path.random(i, 2)).add(0, 0.05 * age - 0.007 * age * age, 0);
            float size = 0.13f * path.girth(s) * (1 - k);
            Solid.centered(c, p, path.out(i * 2.4 + age * 0.4), size, size * 0.9f, age * 0.5, Solid.GEM, shades(Solid.GEM, 0xFFFBE0, 0xFFC400), 4);
        }
    }

    @Override
    protected void glows(Canvas c, float t) {
        float fade = clamp01(1 - (t - ShotPath.TRAVEL) / BOLT_LIFE);
        if (fade > 0) {
            // a new shape every tick and a half, as real lightning flickers
            Random shape = new Random(path.seed() + (int) (t / 1.5f));
            double head = path.head(t);
            List<Vec3> bolt = zigzag(shape, head, 0.24);
            bolt(c, bolt, 0.045f, fade);
            bolt(c, zigzag(shape, head, 0.5), 0.016f, fade * 0.8f);
            bolt(c, zigzag(shape, head, 0.5), 0.016f, fade * 0.8f);
            for (int b = 0; b < Math.min(9, 2 + head / 2.5); b++) branch(c, shape, bolt.get(1 + shape.nextInt(bolt.size() - 1)), fade);
        }
        streak(c, t, 0.55f, 9, 0.25f, 0xFFD60A);
    }

    private List<Vec3> zigzag(Random shape, double head, double wander) {
        int n = (int) Math.max(3, Math.min(56, head / 0.38));
        List<Vec3> points = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            double s = head * i / n, r = i == 0 || i == n ? 0 : wander * path.girth(s) * (0.3 + 0.7 * shape.nextDouble());
            points.add(path.around(s, shape.nextDouble() * Math.PI * 2, r));
        }
        return points;
    }

    private void branch(Canvas c, Random shape, Vec3 from, float fade) {
        Vec3 way = path.out(shape.nextDouble() * Math.PI * 2).add(path.dir().scale(0.7)).normalize();
        double size = 0.3 * path.girth(from.distanceTo(path.from()));
        List<Vec3> points = new ArrayList<>(List.of(from));
        for (int i = 0; i < 4; i++) {
            Vec3 last = points.get(points.size() - 1);
            points.add(last.add(way.scale(size * (0.6 + 0.6 * shape.nextDouble()))).add(path.out(shape.nextDouble() * 7).scale(size * 0.5)));
        }
        bolt(c, points, 0.02f, fade * 0.9f);
    }

    /** White-hot core inside a yellow sheath; it gets thinner toward its end when it is a branch. */
    private void bolt(Canvas c, List<Vec3> points, float radius, float fade) {
        int n = points.size();
        float[] core = new float[n], sheath = new float[n];
        int[] white = new int[n], yellow = new int[n];
        for (int i = 0; i < n; i++) {
            float girth = path.girth(points.get(i).distanceTo(path.from())) * (n > 5 ? 1 : 1 - 0.8f * i / n);
            core[i] = radius * girth;
            sheath[i] = radius * 4.5f * girth;
            white[i] = FxDraw.argb(fade, 0xFFFFF0);
            yellow[i] = FxDraw.argb(fade * 0.6f, 0xFFC400);
        }
        Glow.tube(c, points, sheath, yellow, 8);
        Glow.tube(c, points, core, white, 6);
    }
}

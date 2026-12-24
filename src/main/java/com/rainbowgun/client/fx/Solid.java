package com.rainbowgun.client.fx;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/** Real 3D shapes for the effects, shaded face by face. Draw them with {@link FxDraw#OPAQUE}: they vanish by shrinking. */
public final class Solid {
    // Profiles to turn around an axis: (distance along it, radius) pairs, for a shape one block long.
    public static final float[] BALL = {0, 0, 0.1f, 0.3f, 0.32f, 0.47f, 0.68f, 0.47f, 0.9f, 0.3f, 1, 0};
    public static final float[] FLAME = {0, 0, 0.08f, 0.17f, 0.26f, 0.25f, 0.5f, 0.17f, 0.76f, 0.07f, 1, 0};
    public static final float[] GEM = {0, 0, 0.36f, 0.24f, 1, 0};
    public static final float[] BULLET = {0, 0, 0, 0.17f, 0.06f, 0.2f, 0.42f, 0.2f, 0.46f, 0.18f, 0.72f, 0.13f, 0.9f, 0.06f, 1, 0};

    private Solid() {}

    /** Unit vectors square to {@code axis}. */
    static Vector3f[] frame(Vector3f axis) {
        Vector3f e1 = Math.abs(axis.y) < 0.9f ? new Vector3f(0, 1, 0).cross(axis).normalize() : new Vector3f(1, 0, 0).cross(axis).normalize();
        return new Vector3f[]{e1, new Vector3f(axis).cross(e1).normalize()};
    }

    static Vector3f around(Vector3f[] frame, double angle) {
        return new Vector3f(frame[0]).mul((float) Math.cos(angle)).add(new Vector3f(frame[1]).mul((float) Math.sin(angle)));
    }

    /**
     * Turns a profile around {@code direction}, starting at {@code base}.
     *
     * @param colors one RGB per profile point
     * @param facets few sides look cut like a stone, many look round
     */
    public static void turned(Canvas c, Vec3 base, Vec3 direction, float length, float width, double spin, float[] profile, int[] colors, int facets) {
        if (length < 0.002f || width < 0.002f) return;
        Vector3f axis = direction.toVector3f().normalize(), origin = FxDraw.rel(base, c.cam());
        Vector3f[] frame = frame(axis);
        for (int i = 0; i + 3 < profile.length; i += 2) {
            float t0 = profile[i] * length, r0 = profile[i + 1] * width, t1 = profile[i + 2] * length, r1 = profile[i + 3] * width;
            int from = 0xFF000000 | colors[i / 2], to = 0xFF000000 | colors[i / 2 + 1];
            for (int s = 0; s < facets; s++) {
                double a0 = spin + Math.PI * 2 * s / facets, a1 = spin + Math.PI * 2 * (s + 1) / facets;
                Vector3f d0 = around(frame, a0), d1 = around(frame, a1);
                Vector3f normal = around(frame, (a0 + a1) / 2).mul(t1 - t0).add(new Vector3f(axis).mul(r0 - r1)).normalize();
                quad(c, normal, ringPoint(origin, axis, t0, d0, r0), ringPoint(origin, axis, t0, d1, r0),
                        ringPoint(origin, axis, t1, d1, r1), ringPoint(origin, axis, t1, d0, r1), from, from, to, to);
            }
        }
    }

    /** A turned shape centred on {@code center} instead of starting there. */
    public static void centered(Canvas c, Vec3 center, Vec3 direction, float length, float width, double spin, float[] profile, int[] colors, int facets) {
        turned(c, center.subtract(direction.normalize().scale(length / 2)), direction, length, width, spin, profile, colors, facets);
    }

    /** Ball with soft shading, no visible faces: for smoke. */
    public static void puff(Canvas c, Vec3 center, float radius, int bottom, int top) {
        if (radius < 0.002f) return;
        Vector3f origin = FxDraw.rel(center, c.cam());
        int rows = 6, columns = 10;
        for (int i = 0; i < rows; i++) {
            for (int s = 0; s < columns; s++) {
                puffVertex(c, origin, radius, i, s, bottom, top);
                puffVertex(c, origin, radius, i + 1, s, bottom, top);
                puffVertex(c, origin, radius, i + 1, s + 1, bottom, top);
                puffVertex(c, origin, radius, i, s + 1, bottom, top);
            }
        }
    }

    private static void puffVertex(Canvas c, Vector3f origin, float radius, int row, int column, int bottom, int top) {
        double up = Math.PI * (row / 6.0 - 0.5), a = Math.PI * 2 * column / 10;
        Vector3f n = new Vector3f((float) (Math.cos(up) * Math.cos(a)), (float) Math.sin(up), (float) (Math.cos(up) * Math.sin(a)));
        vertex(c, new Vector3f(origin).add(new Vector3f(n).mul(radius)), FxDraw.lerpRgb(bottom, top, 0.5f + 0.5f * n.y), 0.45f + 0.55f * shade(c, n));
    }

    private static Vector3f ringPoint(Vector3f origin, Vector3f axis, float along, Vector3f out, float r) {
        return new Vector3f(origin).add(new Vector3f(axis).mul(along)).add(new Vector3f(out).mul(r));
    }

    /** Doughnut around {@code normal}. */
    public static void torus(Canvas c, Vec3 center, Vec3 normal, float radius, float thickness, int inner, int outer, int segments) {
        if (thickness < 0.002f) return;
        int sides = 6;
        Vector3f axis = normal.toVector3f().normalize(), origin = FxDraw.rel(center, c.cam());
        Vector3f[] frame = frame(axis);
        for (int i = 0; i < segments; i++) {
            Vector3f d0 = around(frame, Math.PI * 2 * i / segments), d1 = around(frame, Math.PI * 2 * (i + 1) / segments);
            for (int s = 0; s < sides; s++) {
                double a0 = Math.PI * 2 * s / sides, a1 = Math.PI * 2 * (s + 1) / sides, mid = (a0 + a1) / 2;
                Vector3f normalOut = new Vector3f(d0).add(d1).normalize().mul((float) Math.cos(mid)).add(new Vector3f(axis).mul((float) Math.sin(mid)));
                int col0 = 0xFF000000 | FxDraw.lerpRgb(inner, outer, 0.5f + 0.5f * (float) Math.cos(a0));
                int col1 = 0xFF000000 | FxDraw.lerpRgb(inner, outer, 0.5f + 0.5f * (float) Math.cos(a1));
                quad(c, normalOut, torusPoint(origin, axis, d0, radius, thickness, a0), torusPoint(origin, axis, d1, radius, thickness, a0),
                        torusPoint(origin, axis, d1, radius, thickness, a1), torusPoint(origin, axis, d0, radius, thickness, a1), col0, col0, col1, col1);
            }
        }
    }

    private static Vector3f torusPoint(Vector3f origin, Vector3f axis, Vector3f out, float radius, float thickness, double angle) {
        return new Vector3f(origin).add(new Vector3f(out).mul(radius + thickness * (float) Math.cos(angle))).add(new Vector3f(axis).mul(thickness * (float) Math.sin(angle)));
    }

    /** Round bar through {@code points}, with its own radius and RGB at each one. */
    public static void tube(Canvas c, List<Vec3> points, float[] radius, int[] colors, int sides) {
        Tube tube = Tube.through(points, radius, c.cam(), sides);
        for (int i = 0; i + 1 < points.size(); i++) {
            if (radius[i] < 0.002f && radius[i + 1] < 0.002f) continue;
            int from = 0xFF000000 | colors[i], to = 0xFF000000 | colors[i + 1];
            for (int s = 0; s < sides; s++) {
                Vector3f normal = new Vector3f(tube.out[i][s]).add(tube.out[i][s + 1]).normalize();
                quad(c, normal, tube.skin[i][s], tube.skin[i][s + 1], tube.skin[i + 1][s + 1], tube.skin[i + 1][s], from, from, to, to);
            }
        }
    }

    /** Tumbling cube. */
    public static void cube(Canvas c, Vec3 center, Quaternionf turn, float half, int rgb) {
        if (half < 0.002f) return;
        FxDraw.box(c.vc(), c.pose(), c.cam(), center, turn, half, half, half, 0.5f, 0.5f, 0.5f, 0.5f, 0xFF000000 | rgb, c.light());
    }

    /** Leaf folded along its midrib, from its stem along {@code direction}. */
    public static void leaf(Canvas c, Vec3 stem, Vec3 direction, Vec3 side, float length, int light, int dark) {
        if (length < 0.01f) return;
        Vec3 up = side.cross(direction).normalize();
        Vec3 belly = stem.add(direction.scale(length * 0.45)), tip = stem.add(direction.scale(length)).add(up.scale(-length * 0.12));
        for (int k = -1; k <= 1; k += 2) {
            Vec3 edge = belly.add(side.scale(k * length * 0.3)).add(up.scale(length * 0.14));
            Vector3f a = FxDraw.rel(stem, c.cam()), b = FxDraw.rel(edge, c.cam()), d = FxDraw.rel(tip, c.cam()), rib = FxDraw.rel(belly, c.cam());
            Vector3f normal = up.subtract(side.scale(k * 0.45)).normalize().toVector3f();
            int l = 0xFF000000 | light, r = 0xFF000000 | dark;
            // the order of the corners decides which side is the front one
            if (k > 0) quad(c, normal, a, rib, d, b, r, r, l, l);
            else quad(c, normal, a, b, d, rib, r, l, l, r);
        }
    }

    private static void quad(Canvas c, Vector3f n, Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, int c0, int c1, int c2, int c3) {
        float shade = shade(c, n);
        vertex(c, p0, c0, shade);
        vertex(c, p1, c1, shade);
        vertex(c, p2, c2, shade);
        vertex(c, p3, c3, shade);
    }

    /** Light from above and a little from one side; softer on what shines by itself, or fire would look brown. */
    private static float shade(Canvas c, Vector3f n) {
        float lit = Math.max(0, Math.min(1, 0.5f + 0.42f * n.y + 0.2f * n.x - 0.12f * n.z));
        return c.light() == FxDraw.FULL_BRIGHT ? 0.74f + 0.26f * lit : 0.5f + 0.5f * lit;
    }

    /** The shade is in the colour already: the game gets a normal that points up, which it lights in full. */
    private static void vertex(Canvas c, Vector3f p, int color, float shade) {
        c.vc().addVertex(c.pose(), p.x, p.y, p.z).setColor(0xFF000000 | FxDraw.lerpRgb(0, color, shade)).setUv(0.5f, 0.5f)
                .setOverlay(FxDraw.NO_OVERLAY).setLight(c.light()).setNormal(c.pose(), 0, 1, 0);
    }
}

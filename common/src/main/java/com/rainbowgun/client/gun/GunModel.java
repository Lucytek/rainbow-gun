package com.rainbowgun.client.gun;

import com.rainbowgun.RainbowGun;
import com.rainbowgun.Round;
import com.rainbowgun.client.render.Geo;
import com.rainbowgun.client.render.Geo.Mat;
import com.rainbowgun.client.render.Mesh;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;

import static com.rainbowgun.client.render.Geo.P;

/**
 * The revolver, modelled in code: turned barrel and cylinder, bevelled frame, mother-of-pearl
 * grip, gold trigger guard, seven gem-tipped rounds. Model pixels, barrel along -Z, top +Y.
 * Pieces that overlap never share a plane (no z-fighting while walking).
 */
public final class GunModel {
    public static final Identifier TEXTURE = RainbowGun.id("textures/item/rainbow_gun.png");
    private static final float T = 256;
    static final Mat STEEL = new Mat(0, 0, 128, 128, 6, T);
    static final Mat PEARL = new Mat(128, 0, 256, 128, 8, T);
    static final Mat BRASS = new Mat(0, 128, 64, 192, 10, T);
    static final Mat POLISH = new Mat(64, 128, 128, 192, 6, T);
    static final Mat GOLD = new Mat(128, 128, 192, 192, 10, T);
    static final Mat DARK = new Mat(192, 128, 256, 192, 4, T);
    static final Mat GEM = new Mat(0, 192, 64, 256, 12, T);
    static final Mat GLOW = new Mat(70, 198, 122, 250, 2, T);
    static final Mat CHECKER = new Mat(128, 192, 192, 256, 12, T);
    static final Mat BLUED = new Mat(192, 192, 256, 256, 6, T);

    public static final float STEP = 360f / Round.COUNT;
    /** Cylinder axis height; the top chamber (CYL_Y + CHAMBER_R) lines up with the bore (2.65). */
    public static final float CYL_Y = 1.53f, CYL_R = 2.0f, CHAMBER_R = 1.12f, BORE_R = 0.42f;
    /** Cylinder faces along u (rear -3.6, front 1.6); in model space z = -u. */
    public static final float CYL_REAR_U = -3.6f, CYL_FRONT_U = 1.6f;
    public static final float CRANE_X = -1.0f, CRANE_Y = -1.1f;
    public static final Vector3f HAMMER_PIVOT = P(-4.6f, 3.2f, 0);
    public static final Vector3f MUZZLE = P(13.2f, 2.65f, 0);
    public static final Vector3f GRIP_PIVOT = P(-4.8f, -1.8f, 0);

    public static final Mesh FRAME = new Mesh(), HAMMER = new Mesh(), CRANE = new Mesh(), CYLINDER = new Mesh();
    /** Emissive, always lit: the rainbow inlay along the rib, the grip medallion gem. */
    public static final Mesh INLAY = new Mesh(), MEDALLION_GEM = new Mesh();
    /** Per chamber, in cylinder space (origin on the cylinder axis). */
    public static final Mesh[] FRONT_TIP = new Mesh[7], CASE_MOUTH = new Mesh[7], FLUTE_GLOW = new Mesh[7];
    public static final Mesh[] REAR_LOADED = new Mesh[7], REAR_PRIMER = new Mesh[7], REAR_SPENT = new Mesh[7];
    /** A whole round along -Z from its base at the origin; the band glows in the round's colour. */
    public static final Mesh[] BULLET = new Mesh[7], BULLET_GLOW = new Mesh[7];
    public static final Mesh CASING = new Mesh();

    private static final int WHITE = 0xFFFFFFFF;

    static {
        frame();
        barrel();
        grip();
        hammer();
        cylinder();
        for (Round r : Round.values()) bullet(r);
        casing();
    }

    private GunModel() {}

    /** Side-profile rectangle (u0, v0) - (u1, v1) for {@link Geo#extrude}. */
    private static float[] rect(float u0, float v0, float u1, float v1) {
        return new float[]{u0, v0, u1, v0, u1, v1, u0, v1};
    }

    public static void init() {}

    public static float chamberAngle(int j) {
        return 90 + j * STEP;
    }

    // ------------------------------------------------------------------ frame

    private static void frame() {
        Geo.extrude(FRAME, new float[]{-4.0f, 3.55f, 2.0f, 3.55f, 2.0f, 4.3f, -4.0f, 4.3f}, -1.0f, 1.0f, 0.2f, BLUED, WHITE);
        Geo.extrude(FRAME, new float[]{-4.0f, -1.4f, 2.0f, -1.4f, 2.0f, -0.75f, -4.0f, -0.75f}, -1.05f, 1.05f, 0.18f, BLUED, WHITE);
        Geo.extrude(FRAME, new float[]{1.75f, -1.45f, 3.0f, -1.45f, 3.6f, 0.0f, 3.6f, 3.9f, 3.25f, 4.35f, 1.75f, 4.35f},
                -1.15f, 1.15f, 0.18f, STEEL, WHITE);
        Geo.extrude(FRAME, new float[]{-5.0f, -1.45f, -3.75f, -1.45f, -3.75f, 4.35f, -4.3f, 4.55f, -5.2f, 4.1f, -5.65f, 3.0f, -5.55f, 0.6f},
                -1.2f, 1.2f, 0.2f, STEEL, WHITE);
        // trigger guard (gold) and trigger
        Geo.torus(FRAME, P(-2.3f, -1.5f, 0), new Vector3f(0, 0, -1), new Vector3f(0, 1, 0), 1.3f, 0.26f,
                (float) Math.PI, (float) (Math.PI * 2), 18, 8, GOLD, WHITE);
        Geo.extrude(FRAME, new float[]{-1.95f, -1.35f, -1.6f, -1.35f, -1.75f, -2.0f, -2.15f, -2.55f, -2.6f, -2.75f, -2.45f, -2.35f, -2.1f, -1.9f},
                -0.28f, 0.28f, 0.08f, GOLD, WHITE);
        // screws
        screw(P(2.6f, -0.6f, 0), 1.15f, 0.32f);
        screw(P(-4.6f, 3.2f, 0), 1.2f, 0.36f);
        screw(P(-4.5f, 0.4f, 0), 1.2f, 0.3f);
    }

    private static void screw(Vector3f at, float side, float r) {
        for (int s = -1; s <= 1; s += 2) {
            Vector3f o = new Vector3f(side * s, at.y, at.z);
            Geo.lathe(FRAME, o, new Vector3f(s, 0, 0), new Vector3f(0, 1, 0),
                    new float[]{-0.05f, 0, -0.05f, r, 0.06f, r, 0.1f, r * 0.7f, 0.1f, 0}, 10, GOLD, WHITE, false, 0);
        }
    }

    private static void barrel() {
        Vector3f fwd = new Vector3f(0, 0, -1), up = new Vector3f(0, 1, 0);
        Geo.lathe(FRAME, P(3.4f, 2.65f, 0), fwd, up,
                new float[]{0, 0, 0, 1.08f, 0.5f, 1.08f, 0.75f, 0.95f, 9.4f, 0.95f, 9.62f, 0.9f, 9.8f, 0.78f, 9.8f, 0.43f, 9.75f, 0.43f, 9.75f, 0}, 28, STEEL, WHITE, false, 0);
        Geo.disc(FRAME, P(13.17f, 2.65f, 0), fwd, up, 0.42f, 16, DARK, WHITE);
        Geo.lathe(FRAME, P(3.4f, 2.65f, 0), fwd, up, new float[]{8.55f, 0.96f, 8.55f, 1.03f, 8.95f, 1.03f, 8.95f, 0.96f}, 28, GOLD, WHITE, false, 0);
        // top rib, front sight, ejector lug
        Geo.extrude(FRAME, new float[]{3.4f, 3.3f, 13.0f, 3.3f, 13.0f, 3.68f, 3.4f, 3.86f}, -0.42f, 0.42f, 0.1f, BLUED, WHITE);
        // front sight: a square blade with a gold bead on top
        Geo.extrude(FRAME, rect(12.0f, 3.62f, 12.7f, 4.25f), -0.16f, 0.16f, 0.02f, BLUED, WHITE);
        Geo.extrude(FRAME, rect(12.15f, 4.25f, 12.55f, 4.5f), -0.12f, 0.12f, 0.02f, GOLD, WHITE);
        Geo.lathe(FRAME, P(3.4f, 1.35f, 0), fwd, up,
                new float[]{0, 0, 0, 0.62f, 5.0f, 0.62f, 5.3f, 0.55f, 5.5f, 0.38f, 5.6f, 0}, 18, STEEL, WHITE, false, 0);
        // rainbow inlay along both sides of the rib
        for (int s = -1; s <= 1; s += 2) {
            for (Round r : Round.values()) {
                float u0 = 4.3f + r.ordinal() * 1.08f, u1 = u0 + 1.0f;
                quadX(INLAY, s * 0.44f, s, u0, 3.43f, u1, 3.57f, 0xFF000000 | r.color);
            }
        }
    }

    /** A flat quad facing +-X in the profile plane. */
    private static void quadX(Mesh m, float x, int side, float u0, float v0, float u1, float v1, int color) {
        Vector3f n = new Vector3f(side, 0, 0);
        m.vertex(P(u0, v0, x), n, GLOW.u0() / T + 0.03f, GLOW.v0() / T + 0.03f, color);
        m.vertex(P(u1, v0, x), n, GLOW.u0() / T + 0.17f, GLOW.v0() / T + 0.03f, color);
        m.vertex(P(u1, v1, x), n, GLOW.u0() / T + 0.17f, GLOW.v0() / T + 0.17f, color);
        m.vertex(P(u0, v1, x), n, GLOW.u0() / T + 0.03f, GLOW.v0() / T + 0.17f, color);
    }

    private static void grip() {
        float[] grip = {-5.6f, 0.6f, -3.6f, -1.0f, -4.1f, -3.0f, -4.7f, -5.4f, -5.1f, -7.2f, -5.35f, -7.9f, -6.0f, -8.3f,
                -7.4f, -8.3f, -7.9f, -7.8f, -7.6f, -5.6f, -7.0f, -3.2f, -6.4f, -1.0f, -6.0f, 0.0f};
        Geo.extrude(FRAME, grip, -1.0f, 1.0f, 0.25f, STEEL, WHITE);
        float[] panel = {-4.35f, -1.55f, -4.8f, -3.4f, -5.25f, -5.4f, -5.6f, -7.2f, -6.15f, -7.65f, -7.15f, -7.6f,
                -7.3f, -5.6f, -6.75f, -3.4f, -6.2f, -1.6f, -5.3f, -1.15f};
        Geo.extrude(FRAME, panel, -1.32f, 1.32f, 0.3f, PEARL, WHITE);
        // butt cap
        Geo.extrude(FRAME, new float[]{-5.9f, -8.55f, -7.5f, -8.55f, -7.95f, -7.95f, -5.4f, -7.95f}, -1.08f, 1.08f, 0.15f, GOLD, WHITE);
        for (int s = -1; s <= 1; s += 2) {
            Vector3f c = P(-6.05f, -4.4f, s * 1.3f);
            Vector3f ax = new Vector3f(s, 0, 0);
            Geo.lathe(FRAME, c, ax, new Vector3f(0, 1, 0), new float[]{0, 0, 0, 0.78f, 0.08f, 0.78f, 0.14f, 0.62f, 0.14f, 0}, 20, GOLD, WHITE, false, 0);
            Geo.lathe(MEDALLION_GEM, new Vector3f(c).add(s * 0.14f, 0, 0), ax, new Vector3f(0, 1, 0),
                    new float[]{0, 0, 0, 0.42f, 0.08f, 0.38f, 0.16f, 0.2f, 0.18f, 0}, 8, GEM, WHITE, true, 0);
        }
    }

    private static void hammer() {
        // blocky stepped hammer: a stack of clean boxes instead of a faceted curve
        Geo.extrude(HAMMER, rect(-4.95f, 3.0f, -4.2f, 4.45f), -0.4f, 0.4f, 0.04f, BLUED, WHITE);
        Geo.extrude(HAMMER, rect(-5.5f, 4.45f, -4.35f, 5.05f), -0.4f, 0.4f, 0.04f, BLUED, WHITE);
        Geo.extrude(HAMMER, rect(-6.15f, 5.05f, -5.05f, 5.55f), -0.44f, 0.44f, 0.04f, CHECKER, WHITE);
        Geo.extrude(HAMMER, rect(-6.75f, 5.25f, -6.15f, 5.75f), -0.44f, 0.44f, 0.04f, CHECKER, WHITE);
    }

    // ------------------------------------------------------------------ cylinder

    /** Radius of the fluted cylinder at angle {@code phi} (radians) and position {@code u}. */
    private static float cylRadius(float phi, float u) {
        float r = CYL_R;
        if (u < -3.35f) r -= (u + 3.35f) * -1.0f;                // rear chamfer
        if (u > 1.35f) r -= (u - 1.35f) * 0.8f;                  // front chamfer
        float mid = -0.75f, half = 1.65f, k = (u - mid) / half;
        if (Math.abs(k) < 1) {
            float depth = 0.4f * (float) Math.sqrt(1 - k * k);
            float best = 10;
            for (int j = 0; j < 7; j++) {
                double f = Math.toRadians(chamberAngle(j) + STEP / 2);
                double d = Math.atan2(Math.sin(phi - f), Math.cos(phi - f));
                best = Math.min(best, (float) Math.abs(d));
            }
            float w = 0.3f;
            if (best < w) {
                float c = (float) Math.cos(best / w * Math.PI / 2);
                r -= depth * c * c;
            }
        }
        return r;
    }

    private static Vector3f cylPoint(float phi, float u) {
        float r = cylRadius(phi, u);
        return new Vector3f((float) Math.cos(phi) * r, (float) Math.sin(phi) * r, -u);
    }

    private static void cylinder() {
        int segs = 84;
        float[] us = {-3.6f, -3.48f, -3.35f, -2.8f, -2.4f, -2.2f, -1.9f, -1.5f, -1.1f, -0.75f, -0.4f, 0.0f, 0.4f, 0.7f, 0.9f, 1.15f, 1.35f, 1.6f};
        for (int i = 0; i + 1 < us.length; i++) {
            for (int s = 0; s < segs; s++) {
                float a = (float) (Math.PI * 2 * s / segs), b = (float) (Math.PI * 2 * (s + 1) / segs);
                float[][] pts = {{a, us[i]}, {a, us[i + 1]}, {b, us[i + 1]}, {b, us[i]}};
                for (float[] q : pts) {
                    Vector3f p = cylPoint(q[0], q[1]);
                    Vector3f dPhi = cylPoint(q[0] + 0.01f, q[1]).sub(cylPoint(q[0] - 0.01f, q[1]));
                    Vector3f dU = cylPoint(q[0], q[1] + 0.01f).sub(cylPoint(q[0], q[1] - 0.01f));
                    Vector3f n = new Vector3f(dU).cross(dPhi).normalize();
                    if (n.dot(p.x, p.y, 0) < 0) n.negate();
                    m(CYLINDER, p, n, BLUED.u(q[1] + 3.6f), BLUED.v(q[0] * CYL_R));
                }
            }
        }
        Vector3f back = new Vector3f(0, 0, 1), front = new Vector3f(0, 0, -1), up = new Vector3f(0, 1, 0);
        drilledFace(3.6f, back, CYL_R - 0.25f);
        drilledFace(-1.6f, front, CYL_R - 0.2f);
        // ratchet star at the back, centre pin at the front
        Geo.lathe(CYLINDER, new Vector3f(0, 0, 3.6f), back, up, new float[]{0.01f, 0, 0.01f, 0.5f, 0.12f, 0.5f, 0.12f, 0}, 7, GOLD, WHITE, true, 0);
        Geo.disc(CYLINDER, new Vector3f(0, 0, -1.62f), front, up, 0.3f, 12, DARK, WHITE);

        for (int j = 0; j < 7; j++) {
            double a = Math.toRadians(chamberAngle(j));
            float cx = (float) Math.cos(a) * CHAMBER_R, cy = (float) Math.sin(a) * CHAMBER_R;
            FRONT_TIP[j] = new Mesh();
            CASE_MOUTH[j] = new Mesh();
            REAR_LOADED[j] = new Mesh();
            REAR_PRIMER[j] = new Mesh();
            REAR_SPENT[j] = new Mesh();
            FLUTE_GLOW[j] = new Mesh();
            // the bore, open from face to face, with thin steel rims (no brass: an empty chamber must look empty)
            Geo.lathe(CYLINDER, new Vector3f(cx, cy, 3.6f), front, up, new float[]{5.2f, BORE_R, 0, BORE_R}, 18, BLUED, 0xFF70707A, false, 0);
            Geo.annulus(CYLINDER, new Vector3f(cx, cy, -1.615f), front, up, BORE_R, BORE_R + 0.05f, 18, POLISH, WHITE);
            Geo.annulus(CYLINDER, new Vector3f(cx, cy, 3.615f), back, up, BORE_R, BORE_R + 0.05f, 18, POLISH, WHITE);
            // front: gem tip of a loaded round peeking out, or the burnt mouth of a fired casing deep inside
            Geo.lathe(FRONT_TIP[j], new Vector3f(cx, cy, -1.6f), front, up,
                    new float[]{0.01f, 0, 0.01f, 0.5f, 0.1f, 0.47f, 0.26f, 0.3f, 0.36f, 0}, 7, GEM, WHITE, true, (float) a);
            Geo.disc(CASE_MOUTH[j], new Vector3f(cx, cy, -0.4f), front, up, BORE_R, 18, DARK, WHITE);
            // rear: loaded case head with glowing primer, or fired case head
            Geo.lathe(REAR_LOADED[j], new Vector3f(cx, cy, 3.6f), back, up, new float[]{0.01f, 0, 0.01f, 0.53f, 0.06f, 0.53f, 0.08f, 0.45f, 0.08f, 0}, 16, BRASS, WHITE, false, 0);
            Geo.disc(REAR_PRIMER[j], new Vector3f(cx, cy, 3.69f), back, up, 0.19f, 12, GLOW, WHITE);
            Geo.lathe(REAR_SPENT[j], new Vector3f(cx, cy, 3.6f), back, up, new float[]{0.01f, 0, 0.01f, 0.53f, 0.06f, 0.53f, 0.08f, 0.45f, 0.08f, 0}, 16, BRASS, 0xFF9A8A70, false, 0);
            Geo.disc(REAR_SPENT[j], new Vector3f(cx, cy, 3.685f), back, up, 0.19f, 12, DARK, WHITE);
            // a glowing strip at the bottom of the flute next to the chamber
            fluteGlow(FLUTE_GLOW[j], (float) Math.toRadians(chamberAngle(j) + STEP / 2));
        }
        // crane + ejector rod (swing with the cylinder, do not spin)
        Geo.extrude(CRANE, new float[]{1.62f, 1.7f, 1.74f, 1.7f, 1.74f, -0.95f, 1.62f, -0.95f}, -1.15f, 0.35f, 0.02f, STEEL, WHITE);
        Geo.lathe(CRANE, P(1.6f, CYL_Y, 0), new Vector3f(0, 0, -1), new Vector3f(0, 1, 0),
                new float[]{0, 0, 0, 0.27f, 2.6f, 0.27f, 2.6f, 0.38f, 3.0f, 0.38f, 3.05f, 0}, 10, POLISH, WHITE, false, 0);
    }

    /** An end face of the cylinder with its seven chambers drilled through: one wedge per chamber, with a round hole. */
    private static void drilledFace(float z, Vector3f normal, float radius) {
        int rays = 36;
        double half = Math.toRadians(STEP / 2);
        for (int j = 0; j < 7; j++) {
            double mid = Math.toRadians(chamberAngle(j));
            double cx = Math.cos(mid) * CHAMBER_R, cy = Math.sin(mid) * CHAMBER_R;
            // directions seen from the hole centre: evenly spaced, plus the exact corners of the wedge
            double[] dirs = new double[rays + 3];
            for (int i = 0; i < rays; i++) dirs[i] = Math.PI * 2 * i / rays;
            dirs[rays] = angleTo(-cx, -cy);
            for (int s = 0; s < 2; s++) {
                double edge = mid + (s == 0 ? -half : half);
                dirs[rays + 1 + s] = angleTo(Math.cos(edge) * radius - cx, Math.sin(edge) * radius - cy);
            }
            java.util.Arrays.sort(dirs);
            for (int i = 0; i < dirs.length; i++) {
                double a = dirs[i], b = dirs[(i + 1) % dirs.length];
                double ra = wedgeReach(cx, cy, a, mid, half, radius), rb = wedgeReach(cx, cy, b, mid, half, radius);
                facePoint(cx, cy, a, BORE_R, z, normal);
                facePoint(cx, cy, a, ra, z, normal);
                facePoint(cx, cy, b, rb, z, normal);
                facePoint(cx, cy, b, BORE_R, z, normal);
            }
        }
    }

    private static double angleTo(double x, double y) {
        double a = Math.atan2(y, x);
        return a < 0 ? a + Math.PI * 2 : a;
    }

    /** How far the wedge around {@code mid} extends from (cx, cy) in direction {@code dir}. */
    private static double wedgeReach(double cx, double cy, double dir, double mid, double half, double radius) {
        double dx = Math.cos(dir), dy = Math.sin(dir);
        double along = cx * dx + cy * dy;
        double reach = -along + Math.sqrt(along * along - (cx * cx + cy * cy) + radius * radius);
        for (int s = -1; s <= 1; s += 2) {
            // outward normal of this straight side of the wedge
            double nx = -Math.sin(mid + s * half) * s, ny = Math.cos(mid + s * half) * s;
            double toward = dx * nx + dy * ny;
            if (toward > 1e-9) reach = Math.min(reach, -(cx * nx + cy * ny) / toward);
        }
        return reach;
    }

    private static void facePoint(double cx, double cy, double dir, double r, float z, Vector3f normal) {
        float x = (float) (cx + Math.cos(dir) * r), y = (float) (cy + Math.sin(dir) * r);
        m(CYLINDER, new Vector3f(x, y, z), normal, BLUED.u(x + CYL_R), BLUED.v(y + CYL_R));
    }

    private static void fluteGlow(Mesh m, float phi) {
        float[] us = {-1.9f, -1.5f, -1.1f, -0.75f, -0.4f, 0.0f, 0.4f};
        float w = 0.09f;
        for (int i = 0; i + 1 < us.length; i++) {
            Vector3f a0 = cylPoint(phi - w, us[i]).mul(1.02f), a1 = cylPoint(phi + w, us[i]).mul(1.02f);
            Vector3f b0 = cylPoint(phi - w, us[i + 1]).mul(1.02f), b1 = cylPoint(phi + w, us[i + 1]).mul(1.02f);
            a0.z = -us[i]; a1.z = -us[i]; b0.z = -us[i + 1]; b1.z = -us[i + 1];
            Vector3f n = new Vector3f((float) Math.cos(phi), (float) Math.sin(phi), 0);
            float gu = GLOW.u0() / T + 0.05f, gv = GLOW.v0() / T + 0.05f;
            m.vertex(a0, n, gu, gv, WHITE);
            m.vertex(b0, n, gu + 0.1f, gv, WHITE);
            m.vertex(b1, n, gu + 0.1f, gv + 0.1f, WHITE);
            m.vertex(a1, n, gu, gv + 0.1f, WHITE);
        }
    }

    private static void m(Mesh mesh, Vector3f p, Vector3f n, float u, float v) {
        mesh.vertex(p, n, u, v, WHITE);
    }

    // ------------------------------------------------------------------ rounds

    private static void bullet(Round r) {
        Mesh b = new Mesh(), g = new Mesh();
        Vector3f o = new Vector3f(), fwd = new Vector3f(0, 0, -1), up = new Vector3f(0, 1, 0);
        Geo.lathe(b, o, fwd, up, new float[]{0, 0, 0, 0.6f, 0.16f, 0.6f, 0.16f, 0.48f, 0.28f, 0.5f, 2.9f, 0.5f, 2.9f, 0}, 16, BRASS, WHITE, false, 0);
        Geo.lathe(g, o, fwd, up, new float[]{2.4f, 0, 2.4f, 0.52f, 2.88f, 0.52f, 2.88f, 0}, 16, GLOW, WHITE, false, 0);
        Geo.disc(g, new Vector3f(0, 0, 0.01f), new Vector3f(0, 0, 1), up, 0.18f, 10, GLOW, WHITE);
        int tint = 0xFF000000 | r.color;
        switch (r) {
            case RED -> Geo.lathe(b, o, fwd, up, new float[]{2.9f, 0, 2.9f, 0.5f, 3.15f, 0.52f, 3.6f, 0.4f, 4.35f, 0}, 6, GEM, tint, true, 0);
            case ORANGE -> Geo.lathe(b, o, fwd, up, new float[]{2.9f, 0, 2.9f, 0.5f, 3.3f, 0.5f, 3.6f, 0.45f, 3.85f, 0.33f, 4.0f, 0.18f, 4.06f, 0}, 14, GEM, tint, false, 0);
            case YELLOW -> Geo.lathe(b, o, fwd, up, new float[]{2.9f, 0, 2.9f, 0.52f, 3.2f, 0.52f, 4.5f, 0}, 4, GEM, tint, true, (float) Math.PI / 4);
            case GREEN -> Geo.lathe(b, o, fwd, up, new float[]{2.9f, 0, 2.9f, 0.5f, 3.3f, 0.5f, 3.5f, 0.42f, 3.75f, 0.28f, 3.8f, 0}, 8, GEM, tint, true, 0);
            case BLUE -> Geo.lathe(b, o, fwd, up, new float[]{2.9f, 0, 2.9f, 0.46f, 3.75f, 0.46f, 4.6f, 0}, 6, GEM, tint, true, 0);
            case INDIGO -> {
                float[] sphere = new float[22];
                for (int i = 0; i <= 10; i++) {
                    double a = Math.PI * i / 10;
                    sphere[i * 2] = 3.42f - (float) Math.cos(a) * 0.5f;
                    sphere[i * 2 + 1] = (float) Math.sin(a) * 0.5f;
                }
                Geo.lathe(b, o, fwd, up, sphere, 14, GEM, tint, false, 0);
                Geo.torus(g, new Vector3f(0, 0, -3.42f), new Vector3f(1, 0, 0), new Vector3f(0, 0.5f, -0.85f).normalize(), 0.72f, 0.06f,
                        0, (float) (Math.PI * 2), 24, 6, GLOW, WHITE);
            }
            case VIOLET -> {
                Geo.lathe(b, o, fwd, up, new float[]{2.9f, 0, 2.9f, 0.42f, 3.55f, 0.42f, 4.35f, 0}, 6, GEM, tint, true, 0);
                for (int s = -1; s <= 1; s += 2) {
                    Vector3f side = new Vector3f(0, 0, -1).add(s * 0.45f, 0.2f, 0).normalize();
                    Geo.lathe(b, new Vector3f(s * 0.22f, 0.05f, -2.95f), side, up, new float[]{0, 0, 0, 0.2f, 0.45f, 0.2f, 0.95f, 0}, 6, GEM, tint, true, 0);
                }
            }
        }
        BULLET[r.ordinal()] = b;
        BULLET_GLOW[r.ordinal()] = g;
    }

    private static void casing() {
        Vector3f o = new Vector3f(), fwd = new Vector3f(0, 0, -1), up = new Vector3f(0, 1, 0);
        Geo.lathe(CASING, o, fwd, up, new float[]{0, 0, 0, 0.6f, 0.16f, 0.6f, 0.16f, 0.48f, 0.28f, 0.5f, 2.9f, 0.5f, 2.9f, 0.42f, 2.6f, 0.42f, 2.6f, 0},
                16, BRASS, 0xFFB8A27A, false, 0);
    }
}

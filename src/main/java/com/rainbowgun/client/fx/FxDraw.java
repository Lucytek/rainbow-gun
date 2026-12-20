package com.rainbowgun.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rainbowgun.RainbowGun;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * Hand-made drawing primitives for the world effects. Every position is a world {@link Vec3};
 * the helpers subtract the camera so the geometry is camera-relative, as the level renderer wants.
 * Additive shapes (POSITION_COLOR, back-face culled) are emitted double-sided.
 */
public final class FxDraw {
    public static final int FULL_BRIGHT = 15728880;
    public static final int NO_OVERLAY = OverlayTexture.NO_OVERLAY;

    public static final Identifier SOFT_TEX = RainbowGun.id("textures/fx/soft.png");
    public static final Identifier SMOKE_TEX = RainbowGun.id("textures/fx/smoke.png");
    public static final Identifier BARK_TEX = RainbowGun.id("textures/fx/bark.png");
    public static final Identifier LEAF_TEX = RainbowGun.id("textures/fx/leaf.png");
    public static final Identifier ICE_TEX = RainbowGun.id("textures/fx/ice.png");
    public static final Identifier PETAL_TEX = RainbowGun.id("textures/fx/petal.png");

    /** Additive glow, untextured: the hot cores of every effect. */
    public static final RenderType ADD = RenderTypes.lightning();
    /** Soft textured sprites/ribbons, alpha blended, always lit (dark smoke works too). */
    public static final RenderType SOFT = RenderTypes.entityTranslucentEmissive(SOFT_TEX);
    public static final RenderType SMOKE = RenderTypes.entityTranslucentEmissive(SMOKE_TEX);
    public static final RenderType PETAL = RenderTypes.entityTranslucentEmissive(PETAL_TEX);
    public static final Identifier BAND_TEX = RainbowGun.id("textures/fx/band.png");
    /** Ribbon texture: soft across its width, constant along its length (rainbow bands, void core). */
    public static final RenderType BAND = RenderTypes.entityTranslucentEmissive(BAND_TEX);
    /** Lit solid geometry. */
    public static final RenderType BARK = RenderTypes.entityCutout(BARK_TEX);
    public static final RenderType LEAF = RenderTypes.entityCutout(LEAF_TEX);
    public static final RenderType ICE = RenderTypes.entityTranslucent(ICE_TEX);
    public static final Identifier SOLID_TEX = RainbowGun.id("textures/fx/solid.png");
    /** Opaque-looking, always lit surfaces (the finale's solid rainbow); u runs across a band. */
    public static final RenderType SOLID = RenderTypes.entityTranslucentEmissive(SOLID_TEX);
    /** Fully opaque, unsorted: for big solid shapes (the finale's beam and storm clouds). */
    public static final RenderType OPAQUE = RenderTypes.entityCutout(SOLID_TEX);

    private FxDraw() {}

    public static Vector3f rel(Vec3 p, Vec3 cam) {
        return new Vector3f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
    }

    /** Light at a point of the world, never darker than {@code minBlock}. */
    public static int light(ClientLevel level, Vec3 p, int minBlock) {
        int l = LightCoordsUtil.getLightCoords(level, BlockPos.containing(p));
        return LightCoordsUtil.pack(Math.max(minBlock, LightCoordsUtil.block(l)), LightCoordsUtil.sky(l));
    }

    public static int argb(float a, int rgb) {
        int al = (int) (Math.max(0, Math.min(1, a)) * 255);
        return al << 24 | (rgb & 0xFFFFFF);
    }

    public static int lerpRgb(int a, int b, float k) {
        k = Math.max(0, Math.min(1, k));
        int r = (int) (((a >> 16) & 255) + ((((b >> 16) & 255) - ((a >> 16) & 255)) * k));
        int g = (int) (((a >> 8) & 255) + ((((b >> 8) & 255) - ((a >> 8) & 255)) * k));
        int bl = (int) ((a & 255) + (((b & 255) - (a & 255)) * k));
        return r << 16 | g << 8 | bl;
    }

    // ------------------------------------------------------------------ additive

    public static void quad2(VertexConsumer vc, PoseStack.Pose pose, Vector3f a, Vector3f b, Vector3f c, Vector3f d, int ca, int cb, int cc, int cd) {
        vc.addVertex(pose, a.x, a.y, a.z).setColor(ca);
        vc.addVertex(pose, b.x, b.y, b.z).setColor(cb);
        vc.addVertex(pose, c.x, c.y, c.z).setColor(cc);
        vc.addVertex(pose, d.x, d.y, d.z).setColor(cd);
        vc.addVertex(pose, d.x, d.y, d.z).setColor(cd);
        vc.addVertex(pose, c.x, c.y, c.z).setColor(cc);
        vc.addVertex(pose, b.x, b.y, b.z).setColor(cb);
        vc.addVertex(pose, a.x, a.y, a.z).setColor(ca);
    }

    /** Camera-facing glowing segment: bright along its centre, fading to nothing at the edges. */
    public static void line(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 a, Vec3 b, float width, int colA, int colB) {
        Vector3f pa = rel(a, cam), pb = rel(b, cam);
        Vector3f side = side(pa, pb, width * 0.5f);
        int ea = colA & 0xFFFFFF, eb = colB & 0xFFFFFF;
        quad2(vc, pose, pa, pb, new Vector3f(pb).add(side), new Vector3f(pa).add(side), colA, colB, eb, ea);
        quad2(vc, pose, pa, pb, new Vector3f(pb).sub(side), new Vector3f(pa).sub(side), colA, colB, eb, ea);
    }

    /** A chain of glowing segments with per-point width and colour. */
    public static void path(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, List<Vec3> pts, float[] width, int[] color) {
        for (int i = 0; i + 1 < pts.size(); i++) {
            Vector3f pa = rel(pts.get(i), cam), pb = rel(pts.get(i + 1), cam);
            Vector3f sa = side(pa, pb, width[i] * 0.5f), sb = side(pa, pb, width[i + 1] * 0.5f);
            int ca = color[i], cb = color[i + 1];
            quad2(vc, pose, pa, pb, new Vector3f(pb).add(sb), new Vector3f(pa).add(sa), ca, cb, cb & 0xFFFFFF, ca & 0xFFFFFF);
            quad2(vc, pose, pa, pb, new Vector3f(pb).sub(sb), new Vector3f(pa).sub(sa), ca, cb, cb & 0xFFFFFF, ca & 0xFFFFFF);
        }
    }

    private static Vector3f side(Vector3f pa, Vector3f pb, float half) {
        Vector3f dir = new Vector3f(pb).sub(pa);
        Vector3f mid = new Vector3f(pa).add(pb).mul(0.5f);
        Vector3f s = dir.cross(mid);
        if (s.lengthSquared() < 1e-10f) s.set(0, 1, 0);
        return s.normalize().mul(half);
    }

    /** Round glow (a radial fan, centre colour to transparent rim), facing the camera. */
    public static void dot(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 c, float r, int color, Basis b) {
        Vector3f pc = rel(c, cam);
        int rim = color & 0xFFFFFF;
        int segs = 10;
        for (int i = 0; i < segs; i++) {
            double a0 = Math.PI * 2 * i / segs, a1 = Math.PI * 2 * (i + 1) / segs;
            Vector3f p0 = new Vector3f(pc).add(b.offset((float) Math.cos(a0) * r, (float) Math.sin(a0) * r));
            Vector3f p1 = new Vector3f(pc).add(b.offset((float) Math.cos(a1) * r, (float) Math.sin(a1) * r));
            quad2(vc, pose, pc, p0, p1, p1, color, rim, rim, rim);
        }
    }

    /** Four-pointed twinkle star. */
    public static void star(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 c, float r, float rot, int color, Basis b) {
        Vector3f pc = rel(c, cam);
        int rim = color & 0xFFFFFF;
        for (int i = 0; i < 4; i++) {
            double a = rot + Math.PI / 2 * i;
            Vector3f tip = new Vector3f(pc).add(b.offset((float) Math.cos(a) * r, (float) Math.sin(a) * r));
            Vector3f l = new Vector3f(pc).add(b.offset((float) Math.cos(a + 0.6) * r * 0.18f, (float) Math.sin(a + 0.6) * r * 0.18f));
            Vector3f rr = new Vector3f(pc).add(b.offset((float) Math.cos(a - 0.6) * r * 0.18f, (float) Math.sin(a - 0.6) * r * 0.18f));
            quad2(vc, pose, pc, l, tip, rr, color, color, rim, color);
        }
    }

    /** Glowing ring around {@code normal}: bright in the middle, soft on both sides. */
    public static void ring(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 c, Vector3f normal, float radius, float width, int color, int segs) {
        Vector3f n = new Vector3f(normal).normalize();
        Vector3f e1 = Math.abs(n.y) < 0.9f ? new Vector3f(0, 1, 0).cross(n).normalize() : new Vector3f(1, 0, 0).cross(n).normalize();
        Vector3f e2 = new Vector3f(n).cross(e1).normalize();
        Vector3f pc = rel(c, cam);
        int edge = color & 0xFFFFFF;
        for (int i = 0; i < segs; i++) {
            double a0 = Math.PI * 2 * i / segs, a1 = Math.PI * 2 * (i + 1) / segs;
            Vector3f d0 = new Vector3f(e1).mul((float) Math.cos(a0)).add(new Vector3f(e2).mul((float) Math.sin(a0)));
            Vector3f d1 = new Vector3f(e1).mul((float) Math.cos(a1)).add(new Vector3f(e2).mul((float) Math.sin(a1)));
            Vector3f m0 = new Vector3f(pc).add(new Vector3f(d0).mul(radius)), m1 = new Vector3f(pc).add(new Vector3f(d1).mul(radius));
            Vector3f o0 = new Vector3f(pc).add(new Vector3f(d0).mul(radius + width)), o1 = new Vector3f(pc).add(new Vector3f(d1).mul(radius + width));
            Vector3f i0 = new Vector3f(pc).add(new Vector3f(d0).mul(Math.max(0, radius - width))), i1 = new Vector3f(pc).add(new Vector3f(d1).mul(Math.max(0, radius - width)));
            quad2(vc, pose, m0, m1, o1, o0, color, color, edge, edge);
            quad2(vc, pose, i0, i1, m1, m0, edge, edge, color, color);
        }
    }

    /** Vertical-ish glowing column between two points, made of {@code segs} side faces. */
    public static void column(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 bottom, Vec3 top, float r, int colBottom, int colTop, int segs) {
        Vector3f pb = rel(bottom, cam), pt = rel(top, cam);
        Vector3f axis = new Vector3f(pt).sub(pb).normalize();
        Vector3f e1 = Math.abs(axis.y) < 0.9f ? new Vector3f(0, 1, 0).cross(axis).normalize() : new Vector3f(1, 0, 0).cross(axis).normalize();
        Vector3f e2 = new Vector3f(axis).cross(e1).normalize();
        for (int i = 0; i < segs; i++) {
            double a0 = Math.PI * 2 * i / segs, a1 = Math.PI * 2 * (i + 1) / segs;
            Vector3f d0 = new Vector3f(e1).mul((float) Math.cos(a0) * r).add(new Vector3f(e2).mul((float) Math.sin(a0) * r));
            Vector3f d1 = new Vector3f(e1).mul((float) Math.cos(a1) * r).add(new Vector3f(e2).mul((float) Math.sin(a1) * r));
            quad2(vc, pose, new Vector3f(pb).add(d0), new Vector3f(pb).add(d1), new Vector3f(pt).add(d1), new Vector3f(pt).add(d0),
                    colBottom, colBottom, colTop, colTop);
        }
    }

    // ------------------------------------------------------------------ textured

    /** Camera-facing textured sprite (whole texture), for SOFT / SMOKE / PETAL / LEAF. */
    public static void sprite(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 c, float size, float rot, int color, int light, Basis b) {
        Vector3f pc = rel(c, cam);
        float cs = (float) Math.cos(rot) * size, sn = (float) Math.sin(rot) * size;
        Vector3f n = b.normal();
        float[][] corners = {{-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, 0}, {-1, 1, 0, 0}};
        for (float[] k : corners) {
            float x = k[0] * cs - k[1] * sn, y = k[0] * sn + k[1] * cs;
            Vector3f p = new Vector3f(pc).add(b.offset(x, y));
            vc.addVertex(pose, p.x, p.y, p.z).setColor(color).setUv(k[2], k[3]).setOverlay(NO_OVERLAY).setLight(light).setNormal(pose, n.x, n.y, n.z);
        }
    }

    /** Soft textured ribbon along a path (used for smoke and the dark void core). */
    public static void ribbon(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, List<Vec3> pts, float[] width, int[] color, int light) {
        for (int i = 0; i + 1 < pts.size(); i++) {
            Vector3f pa = rel(pts.get(i), cam), pb = rel(pts.get(i + 1), cam);
            Vector3f sa = side(pa, pb, width[i] * 0.5f), sb = side(pa, pb, width[i + 1] * 0.5f);
            Vector3f n = new Vector3f(pa).negate().normalize();
            float v0 = 0, v1 = 1;
            put(vc, pose, new Vector3f(pa).sub(sa), color[i], 0, v0, light, n);
            put(vc, pose, new Vector3f(pb).sub(sb), color[i + 1], 0, v1, light, n);
            put(vc, pose, new Vector3f(pb).add(sb), color[i + 1], 1, v1, light, n);
            put(vc, pose, new Vector3f(pa).add(sa), color[i], 1, v0, light, n);
        }
    }

    /** Lit textured tube through {@code pts}; the texture repeats every {@code vScale} blocks. */
    public static void tube(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, List<Vec3> pts, float[] radius, int segs, int color, int light, float vScale) {
        Vector3f prevE1 = null;
        float vAcc = 0;
        Vector3f[][] rings = new Vector3f[pts.size()][];
        Vector3f[][] norms = new Vector3f[pts.size()][];
        float[] vs = new float[pts.size()];
        for (int i = 0; i < pts.size(); i++) {
            Vector3f p = rel(pts.get(i), cam);
            Vector3f t = i + 1 < pts.size() ? rel(pts.get(i + 1), cam).sub(p) : new Vector3f(p).sub(rel(pts.get(i - 1), cam));
            t.normalize();
            // parallel transport: keep the previous ring's orientation, minus its component along t
            Vector3f e1 = prevE1 == null ? (Math.abs(t.y) < 0.9f ? new Vector3f(0, 1, 0).cross(t) : new Vector3f(1, 0, 0).cross(t))
                    : new Vector3f(prevE1).sub(new Vector3f(t).mul(t.dot(prevE1)));
            if (e1.lengthSquared() < 1e-8f) e1.set(1, 0, 0);
            e1.normalize();
            prevE1 = e1;
            Vector3f e2 = new Vector3f(t).cross(e1).normalize();
            rings[i] = new Vector3f[segs + 1];
            norms[i] = new Vector3f[segs + 1];
            for (int s = 0; s <= segs; s++) {
                double a = Math.PI * 2 * s / segs;
                Vector3f d = new Vector3f(e1).mul((float) Math.cos(a)).add(new Vector3f(e2).mul((float) Math.sin(a)));
                norms[i][s] = d;
                rings[i][s] = new Vector3f(p).add(new Vector3f(d).mul(radius[i]));
            }
            if (i > 0) vAcc += (float) pts.get(i).distanceTo(pts.get(i - 1)) / vScale;
            // triangle wave: the texture runs forward then mirrored, seamless without relying on wrap mode
            float m = vAcc % 2f;
            vs[i] = m > 1 ? 2 - m : m;
        }
        for (int i = 0; i + 1 < pts.size(); i++) {
            for (int s = 0; s < segs; s++) {
                float u0 = (float) s / segs, u1 = (float) (s + 1) / segs;
                put(vc, pose, rings[i][s], color, u0, vs[i], light, norms[i][s]);
                put(vc, pose, rings[i + 1][s], color, u0, vs[i + 1], light, norms[i + 1][s]);
                put(vc, pose, rings[i + 1][s + 1], color, u1, vs[i + 1], light, norms[i + 1][s + 1]);
                put(vc, pose, rings[i][s + 1], color, u1, vs[i], light, norms[i][s + 1]);
            }
        }
    }

    /** Textured box (centre, rotation, half extents) using one texture rectangle on every face. */
    public static void box(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 c, Quaternionf rot, float hx, float hy, float hz,
                           float u0, float v0, float u1, float v1, int color, int light) {
        Vector3f pc = rel(c, cam);
        float[][] faces = {
                {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (float[] f : faces) {
            Vector3f n = new Vector3f(f[0], f[1], f[2]);
            Vector3f a = Math.abs(n.y) > 0.5f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
            Vector3f bb = new Vector3f(n).cross(a);
            Vector3f[] q = new Vector3f[4];
            float[][] k = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
            for (int i = 0; i < 4; i++) {
                Vector3f local = new Vector3f(n).add(new Vector3f(a).mul(k[i][0])).add(new Vector3f(bb).mul(k[i][1])).mul(hx, hy, hz);
                q[i] = rot.transform(local).add(pc);
            }
            Vector3f wn = rot.transform(new Vector3f(n));
            put(vc, pose, q[0], color, u0, v0, light, wn);
            put(vc, pose, q[1], color, u1, v0, light, wn);
            put(vc, pose, q[2], color, u1, v1, light, wn);
            put(vc, pose, q[3], color, u0, v1, light, wn);
        }
    }

    /** Crystal: hexagonal prism with a pointed tip, from {@code base} along {@code dir}. */
    public static void crystal(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 base, Vector3f dir, float len, float r, int color, int light) {
        Vector3f ax = new Vector3f(dir).normalize();
        Vector3f e1 = Math.abs(ax.y) < 0.9f ? new Vector3f(0, 1, 0).cross(ax).normalize() : new Vector3f(1, 0, 0).cross(ax).normalize();
        Vector3f e2 = new Vector3f(ax).cross(e1).normalize();
        Vector3f pb = rel(base, cam);
        Vector3f shoulder = new Vector3f(pb).add(new Vector3f(ax).mul(len * 0.72f));
        Vector3f tip = new Vector3f(pb).add(new Vector3f(ax).mul(len));
        for (int i = 0; i < 6; i++) {
            double a0 = Math.PI / 3 * i, a1 = Math.PI / 3 * (i + 1);
            Vector3f d0 = new Vector3f(e1).mul((float) Math.cos(a0)).add(new Vector3f(e2).mul((float) Math.sin(a0)));
            Vector3f d1 = new Vector3f(e1).mul((float) Math.cos(a1)).add(new Vector3f(e2).mul((float) Math.sin(a1)));
            Vector3f n = new Vector3f(d0).add(d1).normalize();
            Vector3f b0 = new Vector3f(pb).add(new Vector3f(d0).mul(r * 0.8f)), b1 = new Vector3f(pb).add(new Vector3f(d1).mul(r * 0.8f));
            Vector3f s0 = new Vector3f(shoulder).add(new Vector3f(d0).mul(r)), s1 = new Vector3f(shoulder).add(new Vector3f(d1).mul(r));
            put(vc, pose, b0, color, 0, 1, light, n);
            put(vc, pose, b1, color, 1, 1, light, n);
            put(vc, pose, s1, color, 1, 0.3f, light, n);
            put(vc, pose, s0, color, 0, 0.3f, light, n);
            Vector3f tn = new Vector3f(n).add(new Vector3f(ax).mul(0.7f)).normalize();
            put(vc, pose, s0, color, 0, 0.3f, light, tn);
            put(vc, pose, s1, color, 1, 0.3f, light, tn);
            put(vc, pose, tip, color, 0.5f, 0, light, tn);
            put(vc, pose, tip, color, 0.5f, 0, light, tn);
        }
    }

    /** Textured quad seen from both sides: a-b along u = 0, c-d along u = 1. */
    public static void texQuad(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, int light, Vec3 normal) {
        Vector3f pa = rel(a, cam), pb = rel(b, cam), pc = rel(c, cam), pd = rel(d, cam);
        Vector3f n = new Vector3f((float) normal.x, (float) normal.y, (float) normal.z);
        Vector3f nn = new Vector3f(n).negate();
        put(vc, pose, pa, color, 0, 0, light, n);
        put(vc, pose, pb, color, 0, 1, light, n);
        put(vc, pose, pc, color, 1, 1, light, n);
        put(vc, pose, pd, color, 1, 0, light, n);
        put(vc, pose, pd, color, 1, 0, light, nn);
        put(vc, pose, pc, color, 1, 1, light, nn);
        put(vc, pose, pb, color, 0, 1, light, nn);
        put(vc, pose, pa, color, 0, 0, light, nn);
    }

    /** Like {@link #texQuad} but with the texture's u running from {@code u0} (a-b) to {@code u1} (c-d). */
    public static void texQuadU(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u0, float u1, int color, int light, Vec3 normal) {
        Vector3f pa = rel(a, cam), pb = rel(b, cam), pc = rel(c, cam), pd = rel(d, cam);
        Vector3f n = new Vector3f((float) normal.x, (float) normal.y, (float) normal.z);
        Vector3f nn = new Vector3f(n).negate();
        put(vc, pose, pa, color, u0, 0, light, n);
        put(vc, pose, pb, color, u0, 1, light, n);
        put(vc, pose, pc, color, u1, 1, light, n);
        put(vc, pose, pd, color, u1, 0, light, n);
        put(vc, pose, pd, color, u1, 0, light, nn);
        put(vc, pose, pc, color, u1, 1, light, nn);
        put(vc, pose, pb, color, u0, 1, light, nn);
        put(vc, pose, pa, color, u0, 0, light, nn);
    }

    /** Entity-format quad (both sides) with its own colour at each corner, for {@link #OPAQUE}-like types. */
    public static void colorQuad(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                                 int ca, int cb, int cc, int cd, int light, Vec3 normal) {
        Vector3f pa = rel(a, cam), pb = rel(b, cam), pc = rel(c, cam), pd = rel(d, cam);
        Vector3f n = new Vector3f((float) normal.x, (float) normal.y, (float) normal.z);
        Vector3f nn = new Vector3f(n).negate();
        put(vc, pose, pa, ca, 0.5f, 0.5f, light, n);
        put(vc, pose, pb, cb, 0.5f, 0.5f, light, n);
        put(vc, pose, pc, cc, 0.5f, 0.5f, light, n);
        put(vc, pose, pd, cd, 0.5f, 0.5f, light, n);
        put(vc, pose, pd, cd, 0.5f, 0.5f, light, nn);
        put(vc, pose, pc, cc, 0.5f, 0.5f, light, nn);
        put(vc, pose, pb, cb, 0.5f, 0.5f, light, nn);
        put(vc, pose, pa, ca, 0.5f, 0.5f, light, nn);
    }

    /** Position-colour quad (both sides) in world space, for the additive types. */
    public static void glowQuad(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
        quad2(vc, pose, rel(a, cam), rel(b, cam), rel(c, cam), rel(d, cam), ca, cb, cc, cd);
    }

    /** Axis-aligned box with its own colour on top, sides and bottom (flat texture sample), seen from anywhere. */
    public static void shadedBox(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 c, float hx, float hy, float hz, int top, int side, int bottom, int light) {
        Vector3f p = rel(c, cam);
        float x0 = p.x - hx, x1 = p.x + hx, y0 = p.y - hy, y1 = p.y + hy, z0 = p.z - hz, z1 = p.z + hz;
        float u = 0.5f, v = 0.5f;
        Vector3f[][] faces = {
                {new Vector3f(x0, y1, z0), new Vector3f(x0, y1, z1), new Vector3f(x1, y1, z1), new Vector3f(x1, y1, z0), new Vector3f(0, 1, 0)},
                {new Vector3f(x0, y0, z0), new Vector3f(x1, y0, z0), new Vector3f(x1, y0, z1), new Vector3f(x0, y0, z1), new Vector3f(0, -1, 0)},
                {new Vector3f(x0, y0, z0), new Vector3f(x0, y1, z0), new Vector3f(x1, y1, z0), new Vector3f(x1, y0, z0), new Vector3f(0, 0, -1)},
                {new Vector3f(x0, y0, z1), new Vector3f(x1, y0, z1), new Vector3f(x1, y1, z1), new Vector3f(x0, y1, z1), new Vector3f(0, 0, 1)},
                {new Vector3f(x0, y0, z0), new Vector3f(x0, y0, z1), new Vector3f(x0, y1, z1), new Vector3f(x0, y1, z0), new Vector3f(-1, 0, 0)},
                {new Vector3f(x1, y0, z0), new Vector3f(x1, y1, z0), new Vector3f(x1, y1, z1), new Vector3f(x1, y0, z1), new Vector3f(1, 0, 0)},
        };
        for (int f = 0; f < faces.length; f++) {
            Vector3f[] q = faces[f];
            int col = f == 0 ? top : f == 1 ? bottom : side;
            Vector3f n = q[4], nn = new Vector3f(n).negate();
            for (int i = 0; i < 4; i++) put(vc, pose, q[i], col, u, v, light, n);
            for (int i = 3; i >= 0; i--) put(vc, pose, q[i], col, u, v, light, nn);
        }
    }

    /** Flat glowing disc around {@code normal}: {@code inner} colour at the centre fading to {@code outer} at the rim. */
    public static void disc(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 c, Vector3f normal, float r, int inner, int outer, int segs) {
        Vector3f n = new Vector3f(normal).normalize();
        Vector3f e1 = Math.abs(n.y) < 0.9f ? new Vector3f(0, 1, 0).cross(n).normalize() : new Vector3f(1, 0, 0).cross(n).normalize();
        Vector3f e2 = new Vector3f(n).cross(e1).normalize();
        Vector3f pc = rel(c, cam);
        for (int i = 0; i < segs; i++) {
            double a0 = Math.PI * 2 * i / segs, a1 = Math.PI * 2 * (i + 1) / segs;
            Vector3f p0 = new Vector3f(pc).add(new Vector3f(e1).mul((float) Math.cos(a0) * r)).add(new Vector3f(e2).mul((float) Math.sin(a0) * r));
            Vector3f p1 = new Vector3f(pc).add(new Vector3f(e1).mul((float) Math.cos(a1) * r)).add(new Vector3f(e2).mul((float) Math.sin(a1) * r));
            quad2(vc, pose, pc, p0, p1, p1, inner, outer, outer, outer);
        }
    }

    private static void put(VertexConsumer vc, PoseStack.Pose pose, Vector3f p, int color, float u, float v, int light, Vector3f n) {
        vc.addVertex(pose, p.x, p.y, p.z).setColor(color).setUv(u, v).setOverlay(NO_OVERLAY).setLight(light).setNormal(pose, n.x, n.y, n.z);
    }

    /** Camera right/up vectors for billboards. */
    public record Basis(Vector3f right, Vector3f up) {
        public static Basis of(Quaternionf cameraOrientation) {
            return new Basis(cameraOrientation.transform(new Vector3f(1, 0, 0)), cameraOrientation.transform(new Vector3f(0, 1, 0)));
        }

        public Vector3f offset(float x, float y) {
            return new Vector3f(right).mul(x).add(new Vector3f(up).mul(y));
        }

        public Vector3f normal() {
            return new Vector3f(right).cross(up).normalize();
        }
    }
}

package com.rainbowgun.client.finale;

import com.rainbowgun.Round;
import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Random;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.finale.FinaleScene.*;

final class RainbowBeam {
    private RainbowBeam() {}

    /**
     * The rainbow: seven straight columns of light, one per colour, ~4 blocks wide each and side by side,
     * coming down together out of the big tear in the clouds. Each has full colour, a whiter core and a
     * bright star at its tip. They slow down under the title, then dive: bending in, they close together
     * onto the target. After the impact they dissolve into light from the bottom up.
     */
    static void draw(Fx.Ctx ctx, float t) {
        Vec3 cam = ctx.cam();
        boolean after = impactAge >= 0;
        float tau = after ? t - impactAge : 0;
        double topY = ground.y + CLOUD_Y + 3;
        double tipY = after ? ground.y + 0.3 : head(t).y;
        double bottomY = after ? Mth.lerp(ease(tau / 16f), tipY, topY) : tipY;
        if (topY - bottomY < 0.15) return;
        Vec3 toCam = cam.subtract(ground).multiply(1, 0, 1);
        if (toCam.lengthSqr() < 1e-6) toCam = new Vec3(1, 0, 0);
        Vec3 n = toCam.normalize();
        Vec3 right = new Vec3(0, 1, 0).cross(n).normalize();
        // how far they have closed in: 0 = parallel, 1 = one bundle on the target
        float close = after ? 1 : ease(clamp01((t - 54) / (IMPACT - 54f)));
        double len = topY - bottomY;
        int segs = 40;
        double[] y = new double[segs + 1], squeeze = new double[segs + 1], cap = new double[segs + 1];
        float[] flow = new float[segs + 1];
        for (int j = 0; j <= segs; j++) {
            double s = j / (double) segs;
            y[j] = topY - len * s;
            // the bend: the top stays wide, the lower part closes onto the target
            double k = Mth.clamp((s - 0.25) / 0.75, 0, 1);
            k = k * k * (3 - 2 * k);
            squeeze[j] = 1 - close * 0.86 * k;
            // a short rounded end
            cap[j] = after ? 1 : Math.sqrt(clamp01((float) ((y[j] - bottomY) / 1.6)));
            // light running down the columns
            float wave = (float) Math.pow(Math.max(0, Math.sin((topY - y[j]) * 0.35 - t * 0.6)), 10) * 0.3f;
            flow[j] = wave + clamp01((float) (1 - (y[j] - bottomY) / 3)) * 0.35f;
        }
        final double W = 4.0;
        // centre of column i at row j, and its half width
        ctx.draw(FxDraw.OPAQUE, (pose, vc) -> {
            for (Round r : Round.values()) {
                int i = r.ordinal();
                for (int j = 0; j < segs; j++) {
                    if (cap[j] < 0.01 && cap[j + 1] < 0.01) continue;
                    // three strips per column: edge, white core, edge
                    double[] us = {-1, -0.22, 0.22, 1};
                    for (int q = 0; q < 3; q++) {
                        Vec3 a = colPoint(i, us[q], j, y, squeeze, cap, W, right);
                        Vec3 d = colPoint(i, us[q + 1], j, y, squeeze, cap, W, right);
                        Vec3 b = colPoint(i, us[q], j + 1, y, squeeze, cap, W, right);
                        Vec3 c = colPoint(i, us[q + 1], j + 1, y, squeeze, cap, W, right);
                        float core0 = q == 1 ? 0.5f : 0.08f, core1 = q == 1 ? 0.5f : 0.08f;
                        int ct0 = colTone(r.color, q == 0 ? 0.02f : core0, flow[j]), ct1 = colTone(r.color, q == 2 ? 0.02f : core1, flow[j]);
                        int cb0 = colTone(r.color, q == 0 ? 0.02f : core0, flow[j + 1]), cb1 = colTone(r.color, q == 2 ? 0.02f : core1, flow[j + 1]);
                        FxDraw.colorQuad(vc, pose, cam, a, b, c, d, ct0, cb0, cb1, ct1, FxDraw.FULL_BRIGHT, n);
                    }
                }
            }
        });
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            // a coloured halo outside the outer columns
            for (int j = 0; j < segs; j++) {
                for (int sgn = -1; sgn <= 1; sgn += 2) {
                    int i = sgn < 0 ? 0 : 6;
                    int col = Round.of(i).color;
                    Vec3 a = colPoint(i, sgn, j, y, squeeze, cap, W, right), b = colPoint(i, sgn, j + 1, y, squeeze, cap, W, right);
                    Vec3 out = right.scale(sgn * 2.4);
                    FxDraw.glowQuad(vc, pose, cam, a, b, b.add(out.scale(squeeze[j + 1])), a.add(out.scale(squeeze[j])),
                            FxDraw.argb(0.4f, col), FxDraw.argb(0.4f, col), FxDraw.argb(0, col), FxDraw.argb(0, col));
                }
            }
            // a bright star at the tip of each column
            float gk = after ? 1 - clamp01(tau / 14f) : 1;
            if (gk > 0) {
                for (Round r : Round.values()) {
                    Vec3 tip = colPoint(r.ordinal(), 0, segs, y, squeeze, cap, W, right).add(n.scale(0.3)).add(0, 0.4, 0);
                    FxDraw.dot(vc, pose, cam, tip, 2.2f, FxDraw.argb(0.35f * gk, r.color), ctx.basis());
                    FxDraw.dot(vc, pose, cam, tip, 0.9f, FxDraw.argb(0.95f * gk, 0xFFFFFF), ctx.basis());
                    FxDraw.star(vc, pose, cam, tip, 2.4f, t * 0.05f, FxDraw.argb(0.9f * gk, 0xFFFFFF), ctx.basis());
                }
            }
            if (!after && t > 54) {
                Random sr = new Random((long) (t * 2));
                for (int k = 0; k < 30; k++) {
                    double a = sr.nextDouble() * Math.PI * 2, rr = 3 + sr.nextDouble() * 5;
                    double yy = tipY + sr.nextDouble() * 12;
                    Vec3 p = new Vec3(ground.x + Math.cos(a) * rr, yy, ground.z + Math.sin(a) * rr);
                    FxDraw.line(vc, pose, cam, p, p.add(0, 3, 0), 0.07f, FxDraw.argb(0.3f + 0.6f * close, Round.of(k % 7).color), FxDraw.argb(0, 0xFFFFFF));
                }
            }
        });
    }

    /** A point of column {@code i} at row {@code j}; {@code u} runs -1..1 across the column. */
    private static Vec3 colPoint(int i, double u, int j, double[] y, double[] squeeze, double[] cap, double w, Vec3 right) {
        double centre = (i - 3) * w * squeeze[j];
        double half = w * 0.5 * squeeze[j] * cap[j];
        return new Vec3(ground.x, y[j], ground.z).add(right.scale(centre + u * half));
    }

    private static int colTone(int rgb, float white, float flow) {
        return 0xFF000000 | FxDraw.lerpRgb(FxDraw.lerpRgb(rgb, 0xFFFFFF, 0.12f), 0xFFFFFF, Math.min(0.9f, white + flow));
    }
}

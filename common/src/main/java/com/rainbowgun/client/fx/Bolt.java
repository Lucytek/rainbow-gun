package com.rainbowgun.client.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.rainbowgun.client.fx.Easing.*;

/** Yellow: the lightning strike, then the electricity crawling over the stunned target. */
public final class Bolt extends Fx {
    private final Vec3 ground;
    private final int duration;
    private final long seed = (long) (Math.random() * 1e9);

    public Bolt(int entityId, Vec3 ground, int duration) {
        super(entityId);
        this.ground = ground;
        this.duration = duration;
    }

    @Override
    public boolean tick(ClientLevel level) {
        return age < duration;
    }

    private static void jag(List<Vec3> out, Vec3 a, Vec3 b, double disp, int depth, Random r) {
        if (depth == 0) {
            out.add(b);
            return;
        }
        Vec3 mid = a.add(b).scale(0.5).add((r.nextDouble() - 0.5) * disp, (r.nextDouble() - 0.5) * disp * 0.3, (r.nextDouble() - 0.5) * disp);
        jag(out, a, mid, disp / 2, depth - 1, r);
        jag(out, mid, b, disp / 2, depth - 1, r);
    }

    @Override
    public void submit(Ctx ctx) {
        float t = time(ctx);
        Entity e = entity(ctx.level());
        Vec3 hitPos = e != null ? e.getPosition(ctx.partial()) : ground;
        float h = e != null ? e.getBbHeight() : 1.8f, w = e != null ? e.getBbWidth() : 0.6f;
        boolean visible = t < 1.6f || (t > 2.6f && t < 4.4f) || (t > 5.2f && t < 6f);
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            if (visible) {
                Random r = new Random(seed + (int) t / 2);
                Vec3 top = hitPos.add((r.nextDouble() - 0.5) * 6, 24, (r.nextDouble() - 0.5) * 6);
                List<Vec3> pts = new ArrayList<>();
                pts.add(top);
                jag(pts, top, hitPos.add(0, h * 0.6, 0), 7, 6, r);
                int n = pts.size();
                float[] wCore = new float[n], wGlow = new float[n], wHalo = new float[n];
                int[] cCore = new int[n], cGlow = new int[n], cHalo = new int[n];
                for (int i = 0; i < n; i++) {
                    wCore[i] = 0.14f; wGlow[i] = 0.9f; wHalo[i] = 2.6f;
                    cCore[i] = 0xFFFFFFFF; cGlow[i] = FxDraw.argb(0.65f, 0xFFE45A); cHalo[i] = FxDraw.argb(0.14f, 0xFFF3A0);
                }
                FxDraw.path(vc, pose, ctx.cam(), pts, wHalo, cHalo);
                FxDraw.path(vc, pose, ctx.cam(), pts, wGlow, cGlow);
                FxDraw.path(vc, pose, ctx.cam(), pts, wCore, cCore);
                for (int b = 0; b < 4; b++) {
                    Vec3 s = pts.get(4 + r.nextInt(Math.max(1, n - 12)));
                    List<Vec3> br = new ArrayList<>();
                    br.add(s);
                    jag(br, s, s.add((r.nextDouble() - 0.5) * 6, -3 - r.nextDouble() * 4, (r.nextDouble() - 0.5) * 6), 2.5, 4, r);
                    float[] bw = new float[br.size()];
                    int[] bc = new int[br.size()];
                    for (int i = 0; i < br.size(); i++) {
                        bw[i] = 0.35f * (1 - (float) i / br.size());
                        bc[i] = FxDraw.argb(0.8f * (1 - (float) i / br.size()), 0xFFF6C0);
                    }
                    FxDraw.path(vc, pose, ctx.cam(), br, bw, bc);
                }
            }
            if (t < 8) {
                float k = t / 8;
                FxDraw.dot(vc, pose, ctx.cam(), hitPos.add(0, h * 0.5, 0), 3.5f * (1 - k * 0.5f), FxDraw.argb((1 - k) * 0.7f, 0xFFF3A0), ctx.basis());
                FxDraw.ring(vc, pose, ctx.cam(), hitPos.add(0, 0.05, 0), new Vector3f(0, 1, 0), 0.5f + 4 * easeOut(k), 0.3f, FxDraw.argb(1 - k, 0xFFE45A), 36);
            }
            // electricity crawling over the body
            Random arc = new Random(seed * 31 + (int) t);
            float fade = clamp01((duration - t) / 12f);
            for (int i = 0; i < 3; i++) {
                Vec3 a = hitPos.add((arc.nextDouble() - 0.5) * w * 1.1, arc.nextDouble() * h, (arc.nextDouble() - 0.5) * w * 1.1);
                Vec3 b = hitPos.add((arc.nextDouble() - 0.5) * w * 1.1, arc.nextDouble() * h, (arc.nextDouble() - 0.5) * w * 1.1);
                List<Vec3> pts = new ArrayList<>();
                pts.add(a);
                jag(pts, a, b, 0.4, 3, arc);
                float[] wd = new float[pts.size()];
                int[] col = new int[pts.size()];
                for (int k = 0; k < pts.size(); k++) {
                    wd[k] = 0.09f;
                    col[k] = FxDraw.argb(fade, k % 2 == 0 ? 0xFFFFFF : 0xFFE45A);
                }
                FxDraw.path(vc, pose, ctx.cam(), pts, wd, col);
            }
            for (int i = 0; i < 4; i++) {
                double a = t * 0.3 + i * Math.PI / 2;
                double r = w * 0.6 + 0.25;
                Vec3 p = hitPos.add(Math.cos(a) * r, h + 0.3 + 0.08 * Math.sin(t * 0.5 + i), Math.sin(a) * r);
                FxDraw.star(vc, pose, ctx.cam(), p, 0.17f, t * 0.2f + i, FxDraw.argb(fade, 0xFFE45A), ctx.basis());
            }
        });
    }
}

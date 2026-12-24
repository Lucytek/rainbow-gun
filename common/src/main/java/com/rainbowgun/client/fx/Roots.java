package com.rainbowgun.client.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.rainbowgun.client.fx.Easing.*;

/** Green: roots coiling around the target. */
public final class Roots extends Fx {
    private final int duration;
    private final List<List<Vec3>> roots = new ArrayList<>();
    private final List<Chip> chips = new ArrayList<>();
    private final Vec3 base;
    private int endAge = -1;

    public Roots(int entityId, Vec3 pos, int duration) {
        super(entityId);
        this.base = pos;
        this.duration = duration;
        Minecraft mc = Minecraft.getInstance();
        Entity e = mc.level != null ? mc.level.getEntity(entityId) : null;
        float w = e != null ? e.getBbWidth() : 0.6f, h = e != null ? e.getBbHeight() : 1.8f;
        Random r = new Random();
        int n = 8;
        for (int k = 0; k < n; k++) {
            double a = k * Math.PI * 2 / n + r.nextGaussian() * 0.15;
            double r0 = w * 0.5 + 0.35 + r.nextDouble() * 0.2;
            double rb = w * 0.5 + 0.06;
            List<Vec3> ctrl = new ArrayList<>();
            ctrl.add(pos.add(Math.cos(a) * (r0 + 0.2), -0.3, Math.sin(a) * (r0 + 0.2)));
            ctrl.add(pos.add(Math.cos(a) * r0, 0.05, Math.sin(a) * r0));
            ctrl.add(pos.add(Math.cos(a) * (r0 * 0.6 + rb * 0.4), 0.45, Math.sin(a) * (r0 * 0.6 + rb * 0.4)));
            double top = h * (0.5 + r.nextDouble() * 0.35);
            double ang = a + 0.5;
            for (double y = 0.25; y <= top; y += h * 0.12) {
                ang += 0.75 * (k % 2 == 0 ? 1 : -1);
                double rr = rb + 0.04 * Math.sin(y * 9);
                ctrl.add(pos.add(Math.cos(ang) * rr, y, Math.sin(ang) * rr));
            }
            roots.add(catmull(ctrl, 5));
        }
    }

    private static List<Vec3> catmull(List<Vec3> c, int sub) {
        List<Vec3> out = new ArrayList<>();
        for (int i = 0; i + 1 < c.size(); i++) {
            Vec3 p0 = c.get(Math.max(0, i - 1)), p1 = c.get(i), p2 = c.get(i + 1), p3 = c.get(Math.min(c.size() - 1, i + 2));
            for (int s = 0; s < sub; s++) {
                double t = (double) s / sub, t2 = t * t, t3 = t2 * t;
                out.add(p1.scale(2).add(p2.subtract(p0).scale(t)).add(p0.scale(2).subtract(p1.scale(5)).add(p2.scale(4)).subtract(p3).scale(t2))
                        .add(p0.scale(-1).add(p1.scale(3)).subtract(p2.scale(3)).add(p3).scale(t3)).scale(0.5));
            }
        }
        out.add(c.get(c.size() - 1));
        return out;
    }

    @Override
    public void end(ClientLevel level) {
        if (endAge >= 0) return;
        endAge = age;
        Random r = new Random();
        for (List<Vec3> root : roots) {
            for (int i = 4; i < root.size(); i += 4) {
                Chip c = new Chip();
                c.pos = root.get(i);
                c.vel = root.get(i).subtract(base).multiply(1, 0, 1).normalize().scale(0.08 + r.nextDouble() * 0.1).add(0, 0.12 + r.nextDouble() * 0.12, 0);
                c.size = 0.05f + r.nextFloat() * 0.06f;
                c.spin = (r.nextFloat() - 0.5f) * 0.8f;
                c.life = 26 + r.nextInt(10);
                c.u0 = r.nextFloat() * 0.6f;
                c.v0 = r.nextFloat() * 0.6f;
                chips.add(c);
            }
        }
    }

    @Override
    public boolean tick(ClientLevel level) {
        if (endAge < 0 && (age >= duration || entity(level) == null)) end(level);
        for (Chip c : chips) c.step(0.035, base.y);
        chips.removeIf(c -> c.life <= 0);
        return endAge < 0 || age - endAge < 14 || !chips.isEmpty();
    }

    @Override
    public void submit(Ctx ctx) {
        float t = time(ctx);
        int light = FxDraw.light(ctx.level(), base.add(0, 1, 0), 7);
        float shrink = endAge < 0 ? 1 : 1 - easeIn((t - endAge) / 8f);
        if (shrink > 0) {
            ctx.draw(FxDraw.BARK, (pose, vc) -> {
                for (int k = 0; k < roots.size(); k++) {
                    List<Vec3> root = roots.get(k);
                    float g = easeOut((t - k * 1.1f) / 14f);
                    int count = Math.max(2, (int) Math.ceil(root.size() * g));
                    if (g <= 0) continue;
                    List<Vec3> pts = new ArrayList<>(root.subList(0, Math.min(root.size(), count)));
                    float[] rad = new float[pts.size()];
                    for (int i = 0; i < pts.size(); i++) {
                        float along = (float) i / (root.size() - 1);
                        rad[i] = (0.09f - 0.065f * along) * shrink * (i == pts.size() - 1 ? 0.4f : 1);
                    }
                    FxDraw.tube(vc, pose, ctx.cam(), pts, rad, 7, 0xFFFFFFFF, light, 0.6f);
                }
            });
            ctx.draw(FxDraw.LEAF, (pose, vc) -> {
                for (int k = 0; k < roots.size(); k++) {
                    List<Vec3> root = roots.get(k);
                    float g = easeOut((t - k * 1.1f - 6) / 14f);
                    for (int i = 8; i < root.size() * g; i += 6) {
                        Vec3 p = root.get(i);
                        FxDraw.sprite(vc, pose, ctx.cam(), p.add(0, 0.05, 0), 0.13f * shrink, i * 1.3f + k, 0xFFFFFFFF, light, ctx.basis());
                    }
                }
            });
        }
        if (t < 12) {
            ctx.draw(FxDraw.SMOKE, (pose, vc) -> {
                for (int k = 0; k < roots.size(); k++) {
                    Vec3 p = roots.get(k).get(5);
                    float a = 0.6f * (1 - t / 12);
                    FxDraw.sprite(vc, pose, ctx.cam(), p.add(0, t * 0.02, 0), 0.25f + t * 0.03f, k, FxDraw.argb(a, 0x5A4630), light, ctx.basis());
                }
            });
        }
        if (!chips.isEmpty()) {
            ctx.draw(FxDraw.BARK, (pose, vc) -> {
                for (Chip c : chips) {
                    float s = c.size * Math.min(1, c.life / 8f);
                    FxDraw.box(vc, pose, ctx.cam(), c.pos, c.rot(), s, s * 0.7f, s * 1.6f, c.u0, c.v0, c.u0 + 0.3f, c.v0 + 0.3f, 0xFFFFFFFF, light);
                }
            });
        }
    }
}

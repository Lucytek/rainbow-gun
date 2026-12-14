package com.rainbowgun.client.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The effects each round leaves on its target, all drawn by hand. */
public final class StatusFx {
    private StatusFx() {}

    static float clamp01(float x) {
        return x < 0 ? 0 : x > 1 ? 1 : x;
    }

    static float easeOut(float x) {
        x = clamp01(x);
        return 1 - (1 - x) * (1 - x) * (1 - x);
    }

    static float easeIn(float x) {
        x = clamp01(x);
        return x * x * x;
    }

    static float elasticOut(float x) {
        x = clamp01(x);
        if (x == 0 || x == 1) return x;
        return (float) (Math.pow(2, -10 * x) * Math.sin((x * 10 - 0.75) * (2 * Math.PI / 3)) + 1);
    }

    static int light(ClientLevel level, Vec3 p, int minBlock) {
        int l = LightCoordsUtil.getLightCoords(level, BlockPos.containing(p));
        return LightCoordsUtil.pack(Math.max(minBlock, LightCoordsUtil.block(l)), LightCoordsUtil.sky(l));
    }

    /** A small chip of geometry flying away with gravity (bark, ice). */
    static final class Chip {
        Vec3 pos, vel;
        float size, rx, ry, spin;
        int life;
        float u0, v0;

        void step(double gravity, double floor) {
            vel = vel.add(0, -gravity, 0).scale(0.96);
            pos = pos.add(vel);
            if (pos.y < floor) {
                pos = new Vec3(pos.x, floor, pos.z);
                vel = new Vec3(vel.x * 0.5, -vel.y * 0.3, vel.z * 0.5);
            }
            rx += spin;
            ry += spin * 0.7f;
            life--;
        }

        Quaternionf rot() {
            return new Quaternionf().rotateX(rx).rotateY(ry);
        }
    }

    // ================================================================== RED: fire aura

    public static final class FireAura extends Fx {
        private final int duration;

        public FireAura(int entityId, int duration) {
            super(entityId);
            this.duration = duration;
        }

        @Override
        public boolean tick(ClientLevel level) {
            Entity e = entity(level);
            return e != null && e.isAlive() && age < duration;
        }

        @Override
        public void submit(Ctx ctx) {
            Entity e = entity(ctx.level());
            if (e == null) return;
            float t = time(ctx);
            Vec3 base = e.getPosition(ctx.partial());
            float h = e.getBbHeight(), w = e.getBbWidth();
            float fade = Math.min(1, t / 4) * Math.min(1, (duration - t) / 15f);
            if (fade <= 0) return;
            ctx.draw(FxDraw.ADD, (pose, vc) -> {
                for (int k = 0; k < 3; k++) {
                    List<Vec3> pts = new ArrayList<>();
                    int n = 14;
                    float[] wd = new float[n + 1];
                    int[] col = new int[n + 1];
                    for (int i = 0; i <= n; i++) {
                        float y = (float) i / n;
                        double a = k * Math.PI * 2 / 3 + y * 3.2 - t * 0.38;
                        double r = w * 0.58 * (1 - 0.45 * y) + 0.06;
                        pts.add(base.add(Math.cos(a) * r, y * h * 1.1, Math.sin(a) * r));
                        float flick = 0.75f + 0.25f * (float) Math.sin(t * 2.1 + i + k * 2);
                        wd[i] = (0.42f - 0.34f * y) * flick;
                        col[i] = FxDraw.argb(fade * (1 - y * 0.6f) * 0.85f, FxDraw.lerpRgb(0xFF3B30, 0xFFD60A, y));
                    }
                    FxDraw.path(vc, pose, ctx.cam(), pts, wd, col);
                }
                for (int i = 0; i < 16; i++) {
                    float ph = (t * 0.045f + i / 16f) % 1f;
                    double a = i * 2.4 + ph * 4;
                    double r = w * 0.45 + 0.1 * Math.sin(i);
                    Vec3 p = base.add(Math.cos(a) * r, ph * h * 1.5, Math.sin(a) * r);
                    FxDraw.dot(vc, pose, ctx.cam(), p, 0.06f, FxDraw.argb(fade * (1 - ph), i % 2 == 0 ? 0xFFB020 : 0xFF5A1A), ctx.basis());
                }
                FxDraw.dot(vc, pose, ctx.cam(), base.add(0, h * 0.45, 0), w * 0.9f + 0.3f, FxDraw.argb(fade * 0.18f, 0xFF6A1A), ctx.basis());
            });
        }
    }

    // ================================================================== ORANGE: concussive blast

    public static final class Blast extends Fx {
        private static final int LIFE = 36;
        private final Vec3 c;
        private final Vec3[] dirs = new Vec3[40];
        private final long seed = (long) (Math.random() * 1e9);

        public Blast(Vec3 center) {
            super(-1);
            this.c = center;
            Random r = new Random(seed);
            for (int i = 0; i < dirs.length; i++) dirs[i] = new Vec3(r.nextGaussian(), Math.abs(r.nextGaussian()) * 0.8 + 0.1, r.nextGaussian()).normalize();
        }

        @Override
        public boolean tick(ClientLevel level) {
            return age < LIFE;
        }

        @Override
        public void submit(Ctx ctx) {
            float t = time(ctx);
            ctx.draw(FxDraw.SMOKE, (pose, vc) -> {
                for (int i = 0; i < 12; i++) {
                    Vec3 d = dirs[i];
                    float k = easeOut(t / 22);
                    Vec3 p = c.add(d.scale(0.4 + 1.3 * k)).add(0, t * 0.025, 0);
                    float a = 0.7f * clamp01(1 - t / LIFE) * clamp01(t / 2);
                    FxDraw.sprite(vc, pose, ctx.cam(), p, 0.5f + 0.06f * t, i + t * 0.05f, FxDraw.argb(a, i % 3 == 0 ? 0x5A4436 : 0x3A302B), FxDraw.FULL_BRIGHT, ctx.basis());
                }
            });
            ctx.draw(FxDraw.ADD, (pose, vc) -> {
                if (t < 12) {
                    float k = easeOut(t / 10);
                    float a = clamp01(1 - (t - 3) / 9);
                    FxDraw.dot(vc, pose, ctx.cam(), c, 0.5f + 2.6f * k, FxDraw.argb(a * 0.8f, 0xFF7A1A), ctx.basis());
                    FxDraw.dot(vc, pose, ctx.cam(), c, 0.3f + 1.4f * k, FxDraw.argb(a, 0xFFE0A0), ctx.basis());
                }
                if (t < 16) {
                    float k = easeOut(t / 14);
                    FxDraw.ring(vc, pose, ctx.cam(), c.add(0, -0.55, 0), new Vector3f(0, 1, 0), 0.4f + 4.8f * k, 0.35f, FxDraw.argb((1 - k) * 0.9f, 0xFFB060), 40);
                    FxDraw.ring(vc, pose, ctx.cam(), c, new Vector3f(ctx.basis().normal()), 0.3f + 3.2f * k, 0.18f, FxDraw.argb((1 - k) * 0.6f, 0xFFFFFF), 32);
                }
                for (int i = 0; i < dirs.length; i++) {
                    float life = 14 + (i % 7) * 2;
                    if (t > life) continue;
                    Vec3 d = dirs[i];
                    double dist = 3.4 * (1 - Math.exp(-t * 0.22));
                    Vec3 p = c.add(d.scale(dist)).add(0, -0.012 * t * t, 0);
                    Vec3 tail = c.add(d.scale(dist * 0.78)).add(0, -0.012 * t * t * 0.8, 0);
                    float a = 1 - t / life;
                    FxDraw.line(vc, pose, ctx.cam(), tail, p, 0.07f, FxDraw.argb(0, 0xFF8A1F), FxDraw.argb(a, 0xFFE6B0));
                }
            });
        }
    }

    // ================================================================== YELLOW: lightning + stun

    public static final class Bolt extends Fx {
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

    // ================================================================== GREEN: roots

    public static final class Roots extends Fx {
        private final int duration;
        private final List<List<Vec3>> roots = new ArrayList<>();
        private final List<Chip> chips = new ArrayList<>();
        private final Vec3 base;
        private int endAge = -1;

        public Roots(int entityId, Vec3 pos, int duration) {
            super(entityId);
            this.base = pos;
            this.duration = duration;
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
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
            int light = light(ctx.level(), base.add(0, 1, 0), 7);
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

    // ================================================================== BLUE: ice

    public static final class Ice extends Fx {
        private final int duration;
        private final float w, h;
        private final float yaw;
        private final List<float[]> shards = new ArrayList<>();
        private final List<Chip> chips = new ArrayList<>();
        private int endAge = -1;
        private Vec3 lastPos = Vec3.ZERO;

        public Ice(int entityId, int duration) {
            super(entityId);
            this.duration = duration;
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            Entity e = mc.level != null ? mc.level.getEntity(entityId) : null;
            this.w = e != null ? e.getBbWidth() : 0.6f;
            this.h = e != null ? e.getBbHeight() : 1.8f;
            if (e != null) lastPos = e.position();
            Random r = new Random();
            this.yaw = r.nextFloat() * 6.28f;
            for (int i = 0; i < 14; i++) {
                double a = r.nextDouble() * Math.PI * 2;
                // frost climbs from the feet: most crystals low, a few on the chest
                float y = i < 10 ? 0.03f + r.nextFloat() * 0.4f : 0.45f + r.nextFloat() * 0.35f;
                float out = i < 10 ? 0.6f + r.nextFloat() * 0.8f : 0.2f + r.nextFloat() * 0.4f;
                // {angle, height (0..1), length, radius, tilt up, delay}
                shards.add(new float[]{(float) a, y, (0.2f + r.nextFloat() * 0.35f) * Math.max(0.7f, w), 0.05f + r.nextFloat() * 0.06f, out, r.nextFloat() * 5});
            }
        }

        private Vec3 pos(Ctx ctx) {
            Entity e = entity(ctx.level());
            if (e != null) lastPos = e.getPosition(ctx.partial());
            return lastPos;
        }

        @Override
        public void end(ClientLevel level) {
            if (endAge >= 0) return;
            endAge = age;
            Random r = new Random();
            Vec3 c = lastPos.add(0, h * 0.55, 0);
            for (int i = 0; i < 42; i++) {
                Chip ch = new Chip();
                ch.pos = c.add((r.nextDouble() - 0.5) * w * 1.3, (r.nextDouble() - 0.5) * h, (r.nextDouble() - 0.5) * w * 1.3);
                ch.vel = ch.pos.subtract(c).normalize().scale(0.12 + r.nextDouble() * 0.2).add(0, 0.12 + r.nextDouble() * 0.15, 0);
                ch.size = 0.05f + r.nextFloat() * 0.11f;
                ch.spin = (r.nextFloat() - 0.5f) * 0.9f;
                ch.life = 28 + r.nextInt(14);
                ch.u0 = r.nextFloat() * 0.7f;
                ch.v0 = r.nextFloat() * 0.7f;
                chips.add(ch);
            }
        }

        @Override
        public boolean tick(ClientLevel level) {
            Entity e = entity(level);
            if (e != null) lastPos = e.position();
            if (endAge < 0 && (age >= duration + 10 || e == null || !e.isAlive())) end(level);
            for (Chip c : chips) c.step(0.04, lastPos.y);
            chips.removeIf(c -> c.life <= 0);
            return endAge < 0 || !chips.isEmpty() || age - endAge < 10;
        }

        @Override
        public void submit(Ctx ctx) {
            float t = time(ctx);
            Vec3 p = pos(ctx);
            int light = light(ctx.level(), p.add(0, h + 0.5, 0), 12);
            if (endAge < 0) {
                float s = elasticOut(t / 10f);
                float melt = clamp01((duration - t) / 20f);
                Quaternionf rot = new Quaternionf().rotateY(yaw);
                Vec3 c = p.add(0, h * 0.54, 0);
                // a crust of ice around the legs only: slowed, not frozen
                float crustH = h * 0.24f * s * (0.4f + 0.6f * melt);
                Vec3 legs = p.add(0, crustH, 0);
                ctx.draw(FxDraw.ICE, (pose, vc) -> {
                    FxDraw.box(vc, pose, ctx.cam(), legs, rot, w * 0.62f * s, crustH, w * 0.62f * s, 0, 0, 1, 0.5f, 0xC8FFFFFF, light);
                    for (float[] sh : shards) {
                        float g = easeOut((t - sh[5]) / 8f) * (0.3f + 0.7f * melt);
                        if (g <= 0) continue;
                        double a = sh[0];
                        Vec3 at = p.add(Math.cos(a) * w * 0.6, sh[1] * h, Math.sin(a) * w * 0.6);
                        Vector3f dir = new Vector3f((float) Math.cos(a), sh[4], (float) Math.sin(a));
                        FxDraw.crystal(vc, pose, ctx.cam(), at, dir, sh[2] * g, sh[3], 0xF0FFFFFF, light);
                    }
                });
                ctx.draw(FxDraw.ADD, (pose, vc) -> {
                    Random tw = new Random(entityId * 7L + (long) (t / 3));
                    for (int i = 0; i < 6; i++) {
                        Vec3 sp = c.add((tw.nextDouble() - 0.5) * w * 1.4, (tw.nextDouble() - 0.5) * h * 1.1, (tw.nextDouble() - 0.5) * w * 1.4);
                        float k = (t % 3) / 3;
                        FxDraw.star(vc, pose, ctx.cam(), sp, 0.18f * (float) Math.sin(k * Math.PI), i, FxDraw.argb(0.9f, 0xEFFBFF), ctx.basis());
                    }
                    if (t < 8) FxDraw.dot(vc, pose, ctx.cam(), c, (w + h) * 0.8f, FxDraw.argb(0.4f * (1 - t / 8), 0x9FE3FF), ctx.basis());
                    // cold breath around it and a frost patch where it walks
                    FxDraw.ring(vc, pose, ctx.cam(), p.add(0, 0.03, 0), new Vector3f(0, 1, 0), w * 0.9f + 0.2f, 0.25f, FxDraw.argb(0.45f * melt, 0xBFEFFF), 28);
                    for (int i = 0; i < 5; i++) {
                        float ph = (t * 0.04f + i / 5f) % 1f;
                        double a = i * 1.7 + t * 0.05;
                        Vec3 m = p.add(Math.cos(a) * w * 0.7, h * (0.2 + ph * 0.9), Math.sin(a) * w * 0.7);
                        FxDraw.dot(vc, pose, ctx.cam(), m, 0.09f, FxDraw.argb(0.6f * (1 - ph) * melt, 0xDFF6FF), ctx.basis());
                    }
                });
            } else {
                float k = (t - endAge) / 10f;
                if (k < 1) ctx.draw(FxDraw.ADD, (pose, vc) -> {
                    Vec3 c = p.add(0, h * 0.55, 0);
                    FxDraw.dot(vc, pose, ctx.cam(), c, (w + h) * (0.6f + k), FxDraw.argb((1 - k) * 0.8f, 0xDFF6FF), ctx.basis());
                    FxDraw.ring(vc, pose, ctx.cam(), c, new Vector3f(ctx.basis().normal()), 0.4f + 2.4f * easeOut(k), 0.15f, FxDraw.argb(1 - k, 0xFFFFFF), 32);
                });
            }
            if (!chips.isEmpty()) {
                ctx.draw(FxDraw.ICE, (pose, vc) -> {
                    for (Chip c : chips) {
                        float s = c.size * Math.min(1, c.life / 8f);
                        FxDraw.box(vc, pose, ctx.cam(), c.pos, c.rot(), s, s * 1.3f, s * 0.8f, c.u0, c.v0, c.u0 + 0.3f, c.v0 + 0.3f, 0xF0FFFFFF, light);
                    }
                });
            }
        }
    }

    // ================================================================== INDIGO: gravity field

    public static final class Lift extends Fx {
        private final Vec3 ground;
        private final int duration;
        private int endAge = -1;

        public Lift(int entityId, Vec3 ground, int duration) {
            super(entityId);
            this.ground = ground;
            this.duration = duration;
        }

        @Override
        public void end(ClientLevel level) {
            if (endAge < 0) endAge = age;
        }

        @Override
        public boolean tick(ClientLevel level) {
            if (endAge < 0 && (age >= duration || entity(level) == null)) endAge = age;
            return endAge < 0 || age - endAge < 12;
        }

        @Override
        public void submit(Ctx ctx) {
            Entity e = entity(ctx.level());
            if (e == null) return;
            float t = time(ctx);
            float fade = Math.min(1, t / 8) * (endAge < 0 ? 1 : clamp01(1 - (t - endAge) / 12f));
            Vec3 feet = e.getPosition(ctx.partial());
            float w = e.getBbWidth(), h = e.getBbHeight();
            Vec3 g = new Vec3(feet.x, ground.y + 0.02, feet.z);
            ctx.draw(FxDraw.ADD, (pose, vc) -> {
                double span = Math.max(0.2, feet.y - g.y);
                FxDraw.column(vc, pose, ctx.cam(), g, feet.add(0, h * 0.5, 0), w * 0.65f, FxDraw.argb(0.22f * fade, 0x5856D6), FxDraw.argb(0, 0x5856D6), 16);
                FxDraw.column(vc, pose, ctx.cam(), g, feet, 0.12f, FxDraw.argb(0.5f * fade, 0xB0AEFF), FxDraw.argb(0.1f * fade, 0xB0AEFF), 8);
                for (int i = 0; i < 3; i++) {
                    float ph = (t * 0.035f + i / 3f) % 1f;
                    FxDraw.ring(vc, pose, ctx.cam(), g.add(0, ph * span, 0), new Vector3f(0, 1, 0), w * 0.8f + 0.35f * (1 - ph), 0.09f,
                            FxDraw.argb(fade * (1 - ph), 0x8F8BFF), 32);
                }
                for (int i = 0; i < 2; i++) {
                    double a = t * 0.07 + i * Math.PI;
                    Vector3f n = new Vector3f((float) Math.cos(a) * 0.6f, 1, (float) Math.sin(a) * 0.6f);
                    FxDraw.ring(vc, pose, ctx.cam(), feet.add(0, h * 0.5, 0), n, w * 0.75f + 0.3f, 0.06f, FxDraw.argb(0.8f * fade, i == 0 ? 0x5856D6 : 0xBF5AF2), 36);
                }
                for (int i = 0; i < 18; i++) {
                    float ph = (t * 0.03f + i / 18f) % 1f;
                    double a = i * 2.1 + ph * 6;
                    Vec3 p = g.add(Math.cos(a) * w * 0.7, ph * (span + h), Math.sin(a) * w * 0.7);
                    FxDraw.dot(vc, pose, ctx.cam(), p, 0.05f, FxDraw.argb(fade * (1 - ph), 0xCFCBFF), ctx.basis());
                }
            });
        }
    }

    // ================================================================== VIOLET: void implosion

    public static final class VoidBurst extends Fx {
        private static final int LIFE = 28;
        private final Vec3 c;

        public VoidBurst(Vec3 c) {
            super(-1);
            this.c = c;
        }

        @Override
        public boolean tick(ClientLevel level) {
            return age < LIFE;
        }

        @Override
        public void submit(Ctx ctx) {
            float t = time(ctx);
            if (t < 13) {
                float k = easeIn(t / 12);
                float r = 2.4f * (1 - k) + 0.05f;
                ctx.draw(FxDraw.SMOKE, (pose, vc) -> {
                    FxDraw.sprite(vc, pose, ctx.cam(), c, r, t * 0.2f, FxDraw.argb(0.9f, 0x0C0214), FxDraw.FULL_BRIGHT, ctx.basis());
                    FxDraw.sprite(vc, pose, ctx.cam(), c, r * 0.7f, -t * 0.3f, FxDraw.argb(0.95f, 0x05000A), FxDraw.FULL_BRIGHT, ctx.basis());
                });
                ctx.draw(FxDraw.ADD, (pose, vc) -> {
                    FxDraw.ring(vc, pose, ctx.cam(), c, new Vector3f(ctx.basis().normal()), r * 0.85f, 0.14f, FxDraw.argb(0.9f, 0xBF5AF2), 40);
                    Random rr = new Random(99);
                    for (int i = 0; i < 26; i++) {
                        Vec3 d = new Vec3(rr.nextGaussian(), rr.nextGaussian(), rr.nextGaussian()).normalize();
                        double out = 3.2 * (1 - k), in = out * 0.55;
                        FxDraw.line(vc, pose, ctx.cam(), c.add(d.scale(out)), c.add(d.scale(in)), 0.06f, FxDraw.argb(0, 0xE3A6FF), FxDraw.argb(0.9f, 0xE3A6FF));
                    }
                });
            } else {
                float k = (t - 13) / (LIFE - 13);
                ctx.draw(FxDraw.ADD, (pose, vc) -> {
                    FxDraw.dot(vc, pose, ctx.cam(), c, 0.4f + 1.4f * (1 - k), FxDraw.argb(1 - k, 0xF2D0FF), ctx.basis());
                    FxDraw.ring(vc, pose, ctx.cam(), c, new Vector3f(ctx.basis().normal()), 0.2f + 2.8f * easeOut(k), 0.2f, FxDraw.argb(1 - k, 0xBF5AF2), 40);
                    FxDraw.ring(vc, pose, ctx.cam(), c, new Vector3f(0, 1, 0), 0.2f + 3.6f * easeOut(k), 0.12f, FxDraw.argb((1 - k) * 0.7f, 0x8A3FD1), 40);
                });
            }
        }
    }
}

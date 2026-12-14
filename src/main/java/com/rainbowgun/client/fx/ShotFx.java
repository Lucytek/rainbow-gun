package com.rainbowgun.client.fx;

import com.rainbowgun.Round;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The tracer of one round: a hot streak that races to the target and leaves a trail in the
 * style of its power (flame, ash, lightning, vines, frost, gravity rings, void), then an
 * impact flash. Everything here is drawn by hand; no vanilla particles.
 */
public final class ShotFx extends Fx {
    private static final int LIFE = 16;
    private static final float TRAVEL = 2f;

    private final Vec3 from, to, dir, e1, e2;
    private final double len;
    private final Round round;
    private final boolean hit;
    private final long seed;
    private final List<Bit> bits = new ArrayList<>();
    private final Random rnd;

    /** A small hand-made particle owned by this effect. */
    private static final class Bit {
        Vec3 pos, vel;
        int life, max;
        float size, spin;
        int color;
        boolean dark;
    }

    public ShotFx(int shooterId, Vec3 muzzle, Vec3 impact, Round round, boolean hit) {
        super(-1);
        Minecraft mc = Minecraft.getInstance();
        Vec3 start = muzzle;
        // our own shot starts at the first-person muzzle on screen
        if (mc.player != null && mc.player.getId() == shooterId && mc.options.getCameraType().isFirstPerson()) {
            Vec3 look = mc.player.getViewVector(1f);
            Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
            Vec3 up = right.cross(look).normalize();
            start = mc.player.getEyePosition(1f).add(look.scale(1.15)).add(right.scale(0.36)).add(up.scale(-0.26));
        }
        this.from = start;
        this.to = impact;
        Vec3 d = impact.subtract(start);
        this.len = Math.max(0.01, d.length());
        this.dir = d.scale(1 / len);
        Vec3 a = Math.abs(dir.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        this.e1 = dir.cross(a).normalize();
        this.e2 = dir.cross(e1).normalize();
        this.round = round;
        this.hit = hit;
        this.seed = (long) (Math.random() * Long.MAX_VALUE);
        this.rnd = new Random(seed);
        spawnBits();
    }

    private Vec3 at(double s) {
        return from.add(dir.scale(s));
    }

    private void spawnBits() {
        int n = (int) Math.min(90, len * 3);
        for (int i = 0; i < n; i++) {
            Bit b = new Bit();
            double s = rnd.nextDouble() * len;
            b.pos = at(s).add(e1.scale((rnd.nextDouble() - 0.5) * 0.15)).add(e2.scale((rnd.nextDouble() - 0.5) * 0.15));
            b.max = b.life = 10 + rnd.nextInt(14);
            b.spin = rnd.nextFloat() * 6;
            switch (round) {
                case RED -> {
                    b.vel = new Vec3((rnd.nextDouble() - 0.5) * 0.04, 0.03 + rnd.nextDouble() * 0.05, (rnd.nextDouble() - 0.5) * 0.04);
                    b.size = 0.04f + rnd.nextFloat() * 0.05f;
                    b.color = rnd.nextBoolean() ? 0xFFB020 : 0xFF5A1A;
                }
                case ORANGE -> {
                    b.vel = new Vec3((rnd.nextDouble() - 0.5) * 0.03, -0.01 - rnd.nextDouble() * 0.02, (rnd.nextDouble() - 0.5) * 0.03);
                    b.size = 0.03f + rnd.nextFloat() * 0.04f;
                    b.dark = rnd.nextFloat() < 0.7f;
                    b.color = b.dark ? 0x2A2422 : 0xFF8A1F;
                }
                case BLUE -> {
                    b.vel = e1.scale((rnd.nextDouble() - 0.5) * 0.06).add(e2.scale((rnd.nextDouble() - 0.5) * 0.06));
                    b.size = 0.05f + rnd.nextFloat() * 0.06f;
                    b.color = rnd.nextBoolean() ? 0xDFF6FF : 0x7FD8FF;
                }
                default -> {
                    b.vel = e1.scale((rnd.nextDouble() - 0.5) * 0.05).add(e2.scale((rnd.nextDouble() - 0.5) * 0.05));
                    b.size = 0.03f + rnd.nextFloat() * 0.04f;
                    b.color = round.color;
                }
            }
            bits.add(b);
        }
    }

    @Override
    public boolean tick(ClientLevel level) {
        for (Bit b : bits) {
            b.pos = b.pos.add(b.vel);
            if (round == Round.ORANGE) b.vel = b.vel.add(Math.sin(age * 0.5 + b.spin) * 0.004, 0, 0);
            b.life--;
        }
        bits.removeIf(b -> b.life <= 0);
        return age < LIFE || !bits.isEmpty();
    }

    @Override
    public void submit(Ctx ctx) {
        float t = time(ctx);
        float travel = Math.min(1, t / TRAVEL);
        float fade = t < TRAVEL ? 1 : Math.max(0, 1 - (t - TRAVEL) / (LIFE - TRAVEL));
        double head = len * travel;
        int c = round.color;

        if (fade > 0) {
            ctx.draw(FxDraw.ADD, (pose, vc) -> {
                // trail, brighter toward the head
                int seg = Math.max(2, (int) Math.min(48, head / 0.5));
                List<Vec3> pts = new ArrayList<>();
                float[] wGlow = new float[seg + 1], wCore = new float[seg + 1];
                int[] cGlow = new int[seg + 1], cCore = new int[seg + 1];
                Random jag = new Random(seed + age * 31L);
                for (int i = 0; i <= seg; i++) {
                    double s = head * i / seg;
                    float k = (float) i / seg;
                    Vec3 p = at(s);
                    if (round == Round.YELLOW && i > 0 && i < seg) {
                        p = p.add(e1.scale((jag.nextDouble() - 0.5) * 0.45)).add(e2.scale((jag.nextDouble() - 0.5) * 0.45));
                    }
                    if (round == Round.RED) p = p.add(0, Math.sin(s * 5 + t * 1.7) * 0.03, 0);
                    pts.add(p);
                    float headBoost = t < TRAVEL ? 0.35f + 0.65f * k : 1;
                    wGlow[i] = styleWidth(s, t) * (0.6f + 0.4f * headBoost);
                    wCore[i] = 0.045f + 0.03f * headBoost;
                    cGlow[i] = FxDraw.argb(0.55f * fade * headBoost, glowColor(s, t));
                    cCore[i] = FxDraw.argb(fade * headBoost, FxDraw.lerpRgb(0xFFFFFF, c, 0.25f));
                }
                FxDraw.path(vc, pose, ctx.cam(), pts, wGlow, cGlow);
                FxDraw.path(vc, pose, ctx.cam(), pts, wCore, cCore);
                if (round == Round.YELLOW) branches(vc, pose, ctx, jag, head, fade);
                if (round == Round.GREEN) helix(vc, pose, ctx, head, t, fade);
                if (round == Round.INDIGO) rings(vc, pose, ctx, head, t, fade);
                if (round == Round.VIOLET) orbit(vc, pose, ctx, head, t, fade);
                if (round == Round.RED) flames(vc, pose, ctx, head, t, fade);
                if (round == Round.BLUE) shards(vc, pose, ctx, head, t, fade);
                // the bullet itself while it flies
                if (t < TRAVEL) {
                    Vec3 h = at(head);
                    FxDraw.dot(vc, pose, ctx.cam(), h, 0.32f, FxDraw.argb(1, FxDraw.lerpRgb(0xFFFFFF, c, 0.3f)), ctx.basis());
                    FxDraw.line(vc, pose, ctx.cam(), at(Math.max(0, head - 2.2)), h, 0.16f, FxDraw.argb(0, c), FxDraw.argb(1, 0xFFFFFF));
                }
                // impact flash
                if (t >= TRAVEL - 0.5f && t < TRAVEL + 8) {
                    float k = (t - (TRAVEL - 0.5f)) / 8.5f;
                    float r = (hit ? 1.1f : 0.7f) * (0.4f + k);
                    FxDraw.dot(vc, pose, ctx.cam(), to, r, FxDraw.argb((1 - k) * 0.9f, c), ctx.basis());
                    FxDraw.dot(vc, pose, ctx.cam(), to, r * 0.45f, FxDraw.argb(1 - k, 0xFFFFFF), ctx.basis());
                    Random sp = new Random(seed ^ 77);
                    for (int i = 0; i < 12; i++) {
                        Vec3 d = new Vec3(sp.nextGaussian(), sp.nextGaussian(), sp.nextGaussian()).normalize().subtract(dir.scale(0.6)).normalize();
                        double l0 = 0.15 + k * 1.2, l1 = l0 + 0.35 * (1 - k);
                        FxDraw.line(vc, pose, ctx.cam(), to.add(d.scale(l0)), to.add(d.scale(l1)), 0.05f, FxDraw.argb(1 - k, 0xFFFFFF), FxDraw.argb(0, c));
                    }
                }
            });
        }
        // style particles
        if (!bits.isEmpty()) {
            boolean darkPass = round == Round.ORANGE;
            ctx.draw(FxDraw.ADD, (pose, vc) -> {
                for (Bit b : bits) {
                    if (b.dark) continue;
                    float a = (float) b.life / b.max;
                    if (round == Round.BLUE) FxDraw.star(vc, pose, ctx.cam(), b.pos, b.size * 2.2f, b.spin + t * 0.2f, FxDraw.argb(a, b.color), ctx.basis());
                    else FxDraw.dot(vc, pose, ctx.cam(), b.pos, b.size * (1.2f + 0.4f * (float) Math.sin(t + b.spin)), FxDraw.argb(a, b.color), ctx.basis());
                }
            });
            if (darkPass) {
                ctx.draw(FxDraw.SMOKE, (pose, vc) -> {
                    for (Bit b : bits) {
                        if (!b.dark) continue;
                        float a = (float) b.life / b.max;
                        FxDraw.sprite(vc, pose, ctx.cam(), b.pos, b.size, b.spin + t * 0.3f, FxDraw.argb(a * 0.9f, b.color), FxDraw.FULL_BRIGHT, ctx.basis());
                    }
                });
            }
        }
        // ash smoke along the orange trail, the dark void core of the violet one
        if (fade > 0 && (round == Round.ORANGE || round == Round.VIOLET)) {
            ctx.draw(round == Round.ORANGE ? FxDraw.SMOKE : FxDraw.BAND, (pose, vc) -> {
                if (round == Round.ORANGE) {
                    for (double s = 0.6; s < head; s += 0.7) {
                        float grow = Math.min(1, t / 10f);
                        FxDraw.sprite(vc, pose, ctx.cam(), at(s).add(0, grow * 0.25, 0), 0.25f + grow * 0.55f, (float) s * 1.7f,
                                FxDraw.argb(0.55f * fade, 0x6E5A4E), FxDraw.FULL_BRIGHT, ctx.basis());
                    }
                } else {
                    List<Vec3> pts = new ArrayList<>();
                    int seg = Math.max(2, (int) Math.min(32, head / 0.6));
                    float[] w = new float[seg + 1];
                    int[] col = new int[seg + 1];
                    for (int i = 0; i <= seg; i++) {
                        pts.add(at(head * i / seg));
                        w[i] = 0.34f * (0.5f + 0.5f * (float) Math.sin(i * 0.9 + t));
                        col[i] = FxDraw.argb(0.85f * fade, 0x12031C);
                    }
                    FxDraw.ribbon(vc, pose, ctx.cam(), pts, w, col, FxDraw.FULL_BRIGHT);
                }
            });
        }
    }

    private float styleWidth(double s, float t) {
        return switch (round) {
            case RED -> 0.32f + 0.08f * (float) Math.sin(s * 7 + t * 2.3);
            case ORANGE -> 0.38f + t * 0.02f;
            case YELLOW -> 0.36f;
            case GREEN -> 0.22f;
            case BLUE -> 0.26f;
            case INDIGO -> 0.3f;
            case VIOLET -> 0.42f;
        };
    }

    private int glowColor(double s, float t) {
        return switch (round) {
            case RED -> FxDraw.lerpRgb(0xFF3B30, 0xFFB020, 0.5f + 0.5f * (float) Math.sin(s * 3 + t * 2));
            case ORANGE -> FxDraw.lerpRgb(0xFF8A1F, 0x8A5A3A, Math.min(1, t / 8f));
            case YELLOW -> 0xFFE45A;
            case BLUE -> 0x6FD0FF;
            default -> round.color;
        };
    }

    private void branches(com.mojang.blaze3d.vertex.VertexConsumer vc, com.mojang.blaze3d.vertex.PoseStack.Pose pose, Ctx ctx, Random jag, double head, float fade) {
        for (int b = 0; b < 4; b++) {
            double s = jag.nextDouble() * head;
            Vec3 p = at(s);
            Vec3 d = e1.scale(jag.nextGaussian()).add(e2.scale(jag.nextGaussian())).normalize().add(dir.scale(0.6)).normalize();
            for (int k = 0; k < 3; k++) {
                Vec3 q = p.add(d.scale(0.35 + jag.nextDouble() * 0.3)).add(e1.scale((jag.nextDouble() - 0.5) * 0.2));
                FxDraw.line(vc, pose, ctx.cam(), p, q, 0.1f, FxDraw.argb(fade * 0.9f, 0xFFF6B0), FxDraw.argb(fade * 0.5f, 0xFFD60A));
                p = q;
            }
        }
    }

    private void helix(com.mojang.blaze3d.vertex.VertexConsumer vc, com.mojang.blaze3d.vertex.PoseStack.Pose pose, Ctx ctx, double head, float t, float fade) {
        for (int strand = 0; strand < 2; strand++) {
            List<Vec3> pts = new ArrayList<>();
            int n = Math.max(2, (int) (head / 0.15));
            float[] w = new float[n + 1];
            int[] col = new int[n + 1];
            for (int i = 0; i <= n; i++) {
                double s = head * i / n;
                double a = s * 4 + t * 0.4 + strand * Math.PI;
                double r = 0.16 + 0.04 * Math.sin(s * 2);
                pts.add(at(s).add(e1.scale(Math.cos(a) * r)).add(e2.scale(Math.sin(a) * r)));
                w[i] = 0.09f;
                col[i] = FxDraw.argb(fade * 0.9f, strand == 0 ? 0x34C759 : 0x9BE36B);
            }
            FxDraw.path(vc, pose, ctx.cam(), pts, w, col);
        }
        for (double s = 0.7; s < head; s += 0.9) {
            double a = s * 4 + t * 0.4;
            Vec3 p = at(s).add(e1.scale(Math.cos(a) * 0.2)).add(e2.scale(Math.sin(a) * 0.2));
            FxDraw.star(vc, pose, ctx.cam(), p, 0.13f, (float) s, FxDraw.argb(fade, 0xC8FF9A), ctx.basis());
        }
    }

    private void rings(com.mojang.blaze3d.vertex.VertexConsumer vc, com.mojang.blaze3d.vertex.PoseStack.Pose pose, Ctx ctx, double head, float t, float fade) {
        org.joml.Vector3f n = new org.joml.Vector3f((float) dir.x, (float) dir.y, (float) dir.z);
        for (double s = 1.0; s < head; s += 1.6) {
            float k = Mth.clamp((t - (float) (s / len) * TRAVEL) / 10f, 0, 1);
            FxDraw.ring(vc, pose, ctx.cam(), at(s), n, 0.12f + k * 0.65f, 0.07f, FxDraw.argb(fade * (1 - k * 0.6f), 0x8F8BFF), 20);
        }
    }

    private void orbit(com.mojang.blaze3d.vertex.VertexConsumer vc, com.mojang.blaze3d.vertex.PoseStack.Pose pose, Ctx ctx, double head, float t, float fade) {
        for (double s = 0.3; s < head; s += 0.35) {
            double a = s * 3 - t * 0.9;
            Vec3 p = at(s).add(e1.scale(Math.cos(a) * 0.28)).add(e2.scale(Math.sin(a) * 0.28));
            FxDraw.dot(vc, pose, ctx.cam(), p, 0.07f, FxDraw.argb(fade, 0xE3A6FF), ctx.basis());
        }
    }

    private void flames(com.mojang.blaze3d.vertex.VertexConsumer vc, com.mojang.blaze3d.vertex.PoseStack.Pose pose, Ctx ctx, double head, float t, float fade) {
        Random r = new Random(seed + 5);
        for (double s = 0.4; s < head; s += 0.45) {
            float flick = 0.7f + 0.3f * (float) Math.sin(t * 3 + s * 5);
            Vec3 p = at(s).add(0, 0.06 + r.nextDouble() * 0.08 + t * 0.01, 0);
            FxDraw.dot(vc, pose, ctx.cam(), p, 0.16f * flick, FxDraw.argb(fade * 0.8f, r.nextBoolean() ? 0xFF8A1F : 0xFFD60A), ctx.basis());
        }
    }

    private void shards(com.mojang.blaze3d.vertex.VertexConsumer vc, com.mojang.blaze3d.vertex.PoseStack.Pose pose, Ctx ctx, double head, float t, float fade) {
        Random r = new Random(seed + 9);
        for (double s = 0.5; s < head; s += 0.55) {
            Vec3 d = e1.scale(r.nextGaussian()).add(e2.scale(r.nextGaussian())).normalize();
            float grow = Mth.clamp((t - (float) (s / len) * TRAVEL) / 3f, 0, 1);
            double l = (0.12 + r.nextDouble() * 0.2) * grow;
            Vec3 p = at(s);
            FxDraw.line(vc, pose, ctx.cam(), p, p.add(d.scale(l)), 0.08f, FxDraw.argb(fade, 0xEFFBFF), FxDraw.argb(fade * 0.6f, 0x6FD0FF));
            FxDraw.line(vc, pose, ctx.cam(), p, p.subtract(d.scale(l * 0.7)), 0.06f, FxDraw.argb(fade, 0xEFFBFF), FxDraw.argb(fade * 0.5f, 0x6FD0FF));
        }
    }
}

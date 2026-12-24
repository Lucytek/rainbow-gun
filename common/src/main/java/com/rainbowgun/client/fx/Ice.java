package com.rainbowgun.client.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.rainbowgun.client.fx.Easing.*;

/** Blue: ice on the target's legs. */
public final class Ice extends Fx {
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
        Minecraft mc = Minecraft.getInstance();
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
        int light = FxDraw.light(ctx.level(), p.add(0, h + 0.5, 0), 12);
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

package com.rainbowgun.client.mini;

import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import static com.rainbowgun.client.mini.MiniScene.*;

/** The loose bits of the mini finales: sparks, motes, chunks of the body, smoke and ice shards. */
final class MiniParticles {
    static final List<Spark> SPARKS = new ArrayList<>();
    static final List<Spark> MOTES = new ArrayList<>();
    static final List<IceShard> ICE = new ArrayList<>();
    static final List<Piece> PIECES = new ArrayList<>();
    static final List<Puff> SMOKE = new ArrayList<>();

    private MiniParticles() {}

    static final class Spark {
        Vec3 pos, vel;
        int life, max, color;
        float width, drag = 0.9f, grav, streak = 1.5f;
        boolean bit;
        float u0, v0;
    }

    /** A chunk of the target's own body (its texture on a little cube): charred, frozen, smoking... */
    static final class Piece {
        Vec3 pos, vel;
        float size, u0, v0, du, rx, ry, sx, sy, grav = 0.04f;
        int tint, life, max;
        boolean smoke;
    }

    /** Smoke or ash. */
    static final class Puff {
        Vec3 pos, vel;
        float size, grow;
        int life, max, color;
    }

    static final class IceShard {
        Vec3 pos, vel;
        Vector3f dir;
        float len, r, spin;
        int life, max;
    }

    static void clear() {
        PIECES.clear();
        SMOKE.clear();
        SPARKS.clear();
        MOTES.clear();
        ICE.clear();
    }

    static boolean isEmpty() {
        return SPARKS.isEmpty() && ICE.isEmpty() && MOTES.isEmpty() && PIECES.isEmpty() && SMOKE.isEmpty();
    }

    static Spark spark(Vec3 pos, Vec3 vel, int life, int color, float width) {
        Spark s = new Spark();
        s.pos = pos;
        s.vel = vel;
        s.max = s.life = life;
        s.color = color;
        s.width = width;
        SPARKS.add(s);
        return s;
    }

    static Piece piece(Vec3 pos, Vec3 vel, float size, int tint, int life, boolean smoke) {
        Piece p = new Piece();
        p.pos = pos;
        p.vel = vel;
        p.size = size;
        p.du = 0.1f + RNG.nextFloat() * 0.1f;
        p.u0 = RNG.nextFloat() * (1 - p.du);
        p.v0 = RNG.nextFloat() * (1 - p.du) * 0.7f;
        p.rx = RNG.nextFloat() * 6;
        p.ry = RNG.nextFloat() * 6;
        p.sx = (RNG.nextFloat() - 0.5f) * 0.6f;
        p.sy = (RNG.nextFloat() - 0.5f) * 0.6f;
        p.tint = tint;
        p.max = p.life = life;
        p.smoke = smoke;
        PIECES.add(p);
        return p;
    }

    static void puff(Vec3 pos, Vec3 vel, float size, float grow, int life, int color) {
        Puff p = new Puff();
        p.pos = pos;
        p.vel = vel;
        p.size = size;
        p.grow = grow;
        p.max = p.life = life;
        p.color = color;
        SMOKE.add(p);
    }

    static void tick() {
        for (Spark s : SPARKS) {
            s.vel = s.vel.scale(s.drag).add(0, -s.grav, 0);
            s.pos = s.pos.add(s.vel);
            s.life--;
        }
        SPARKS.removeIf(s -> s.life <= 0);
        for (IceShard s : ICE) {
            s.vel = s.vel.scale(0.96).add(0, -0.035, 0);
            s.pos = s.pos.add(s.vel);
            if (s.pos.y < ground.y + 0.05) {
                s.pos = new Vec3(s.pos.x, ground.y + 0.05, s.pos.z);
                s.vel = s.vel.multiply(0.5, -0.3, 0.5);
            }
            s.dir.rotateAxis(s.spin, 0.3f, 1, 0.2f).normalize();
            s.life--;
        }
        ICE.removeIf(s -> s.life <= 0);
        for (Piece p : PIECES) {
            p.vel = p.vel.scale(0.98).add(0, -p.grav, 0);
            p.pos = p.pos.add(p.vel);
            double floor = ground.y + p.size;
            if (p.pos.y < floor && p.grav > 0) {
                p.pos = new Vec3(p.pos.x, floor, p.pos.z);
                p.vel = new Vec3(p.vel.x * 0.45, Math.abs(p.vel.y) > 0.12 ? -p.vel.y * 0.3 : 0, p.vel.z * 0.45);
                p.sx *= 0.5f;
                p.sy *= 0.5f;
            }
            p.rx += p.sx;
            p.ry += p.sy;
            if (p.smoke && (age + p.max) % 4 == 0) puff(p.pos, new Vec3(0, 0.03, 0), 0.14f, 0.025f, 14 + RNG.nextInt(8), 0x8A8682);
            p.life--;
        }
        PIECES.removeIf(p -> p.life <= 0);
        for (Puff p : SMOKE) {
            p.vel = p.vel.scale(0.96);
            p.pos = p.pos.add(p.vel);
            p.size += p.grow;
            p.life--;
        }
        SMOKE.removeIf(p -> p.life <= 0);
    }

    static void draw(Fx.Ctx ctx) {
        Vec3 cam = ctx.cam();
        float pt = ctx.partial();
        if (!PIECES.isEmpty()) {
            int light = FxDraw.light(ctx.level(), ground.add(0, 1, 0), 8);
            ctx.draw(pieceType, (pose, vc) -> {
                for (Piece p : PIECES) {
                    float k = Math.min(1, p.life / 10f);
                    float s = p.size * k;
                    org.joml.Quaternionf q = new org.joml.Quaternionf().rotateXYZ(p.rx, p.ry, 0);
                    FxDraw.box(vc, pose, cam, p.pos.add(p.vel.scale(pt)), q, s, s, s, p.u0, p.v0, p.u0 + p.du, p.v0 + p.du, p.tint, light);
                }
            });
        }
        if (!SMOKE.isEmpty()) {
            int light = FxDraw.light(ctx.level(), ground.add(0, 1, 0), 8);
            ctx.draw(FxDraw.SMOKE, (pose, vc) -> {
                for (Puff p : SMOKE) {
                    float a = Math.min(1, p.life / (p.max * 0.6f)) * 0.75f;
                    FxDraw.sprite(vc, pose, cam, p.pos.add(p.vel.scale(pt)), p.size, p.life * 0.05f, FxDraw.argb(a, p.color), light, ctx.basis());
                }
            });
        }
        if (SPARKS.isEmpty()) return;
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            for (Spark s : SPARKS) {
                float a = Math.min(1, s.life / (s.max * 0.5f));
                Vec3 p = s.pos.add(s.vel.scale(pt));
                if (s.bit) FxDraw.dot(vc, pose, cam, p, s.width, FxDraw.argb(a * (s.width > 1 ? 0.12f : 0.9f), s.color), ctx.basis());
                else FxDraw.line(vc, pose, cam, p, p.subtract(s.vel.scale(s.streak)), s.width, FxDraw.argb(a * 0.85f, FxDraw.lerpRgb(0xFFFFFF, s.color, 0.9f)), FxDraw.argb(0, s.color));
            }
        });
    }
}

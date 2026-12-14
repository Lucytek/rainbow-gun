package com.rainbowgun.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rainbowgun.PrismEffects;
import com.rainbowgun.Round;
import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.client.fx.FxManager;
import com.rainbowgun.net.MiniFinalePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Client side of the one-colour mini finales (7 hits of the same colour on the same target). About three
 * seconds: the camera takes a short shot, the colour's power finishes the target (it is destroyed at
 * {@link PrismEffects#miniImpact}), and the title "&lt;COLOUR&gt; COMPLETO" shows.
 * <ul>
 * <li>red: a fire phoenix dives out of the sky onto the target and explodes</li>
 * <li>orange: the target shoots up like a rocket and bursts as a firework</li>
 * <li>yellow: lifted inside a crackling electric sphere, electrocuted, the sphere overloads</li>
 * <li>green: the ground opens, roots wrap the target and drag it under</li>
 * <li>blue: frozen inside an ice crystal that shatters</li>
 * <li>indigo: spirals around a point of light and is crushed into it</li>
 * <li>violet: a crack opens in the air; the target crumbles into it</li>
 * </ul>
 */
public final class MiniCinematic {
    private static final int END = PrismEffects.MINI_END;
    private static final int[] FIRE = {0xFFB030, 0xFF8A1F, 0xFF6A14, 0xFF4A12, 0xD8261A};

    private static boolean active, director;
    private static int age, targetId, hit, gone;
    private static RenderType pieceType = FxDraw.SOFT;
    private static final List<Piece> PIECES = new ArrayList<>();
    private static final List<Puff> SMOKE = new ArrayList<>();
    private static final List<float[]> CRACKS = new ArrayList<>();
    private static @Nullable LivingEntityRenderState pushed;
    private static Round round = Round.RED;
    private static Vec3 center = Vec3.ZERO, ground = Vec3.ZERO, side = new Vec3(1, 0, 0), perp = new Vec3(0, 0, 1);
    private static Vec3 lastCenter = Vec3.ZERO, burst = Vec3.ZERO;
    private static float height = 1.8f, width = 0.6f, shake, flash;
    private static long seed;
    private static @Nullable EntityType<?> hiddenType;
    private static final List<Spark> SPARKS = new ArrayList<>();
    private static final List<Spark> MOTES = new ArrayList<>();
    private static final List<IceShard> ICE = new ArrayList<>();
    private static final List<Vec3> TRAIL = new ArrayList<>();
    private static final Random RNG = new Random();

    private MiniCinematic() {}

    private static final class Spark {
        Vec3 pos, vel;
        int life, max, color;
        float width, drag = 0.9f, grav, streak = 1.5f;
        boolean bit;
        float u0, v0;
    }

    /** A chunk of the target's own body (its texture on a little cube): charred, frozen, smoking... */
    private static final class Piece {
        Vec3 pos, vel;
        float size, u0, v0, du, rx, ry, sx, sy, grav = 0.04f;
        int tint, life, max;
        boolean smoke;
    }

    /** Smoke or ash. */
    private static final class Puff {
        Vec3 pos, vel;
        float size, grow;
        int life, max, color;
    }

    private static final class IceShard {
        Vec3 pos, vel;
        Vector3f dir;
        float len, r, spin;
        int life, max;
    }

    // ---------------------------------------------------------------- lifecycle

    public static void start(MiniFinalePayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        active = true;
        age = 0;
        targetId = p.entityId();
        round = Round.of(p.round());
        hit = PrismEffects.miniImpact(round);
        gone = PrismEffects.miniGone(round);
        director = p.shooterId() == mc.player.getId();
        center = p.center();
        height = p.height();
        ground = center.subtract(0, height / 2, 0);
        lastCenter = center;
        Entity e = mc.level.getEntity(p.entityId());
        width = e != null ? e.getBbWidth() : 0.6f;
        hiddenType = e != null ? e.getType() : null;
        pieceType = FxDraw.SOFT;
        if (e != null) {
            Identifier tex = FinaleCinematic.textureOf(e);
            if (tex != null) pieceType = RenderTypes.entityCutout(tex);
        }
        PIECES.clear();
        SMOKE.clear();
        CRACKS.clear();
        pushed = null;
        Vec3 toPlayer = mc.player.position().subtract(ground).multiply(1, 0, 1);
        if (toPlayer.lengthSqr() < 1e-4) toPlayer = mc.player.getViewVector(1).scale(-1).multiply(1, 0, 1);
        side = toPlayer.normalize();
        perp = new Vec3(-side.z, 0, side.x);
        seed = RNG.nextLong();
        // glowing cracks for the charred body: random lines over its four sides (face, u, v, u, v ...)
        Random cr = new Random(seed + 3);
        for (int i = 0; i < 14; i++) {
            float[] c = new float[11];
            c[0] = cr.nextInt(4);
            float u = cr.nextFloat(), v = cr.nextFloat();
            for (int k = 0; k < 5; k++) {
                c[1 + k * 2] = Mth.clamp(u, 0.05f, 0.95f);
                c[2 + k * 2] = Mth.clamp(v, 0.02f, 0.98f);
                u += (cr.nextFloat() - 0.5f) * 0.3f;
                v += (cr.nextFloat() - 0.5f) * 0.22f;
            }
            CRACKS.add(c);
        }
        SPARKS.clear();
        MOTES.clear();
        ICE.clear();
        TRAIL.clear();
        shake = 0;
        flash = 0;
        FxManager.removeAll(p.entityId());
    }

    public static boolean active() {
        return active;
    }

    public static int age() {
        return age;
    }

    public static Round round() {
        return round;
    }

    public static boolean directing() {
        return active && director && age < END;
    }

    public static float shake() {
        return active ? shake : 0;
    }

    public static float flashAlpha() {
        return active ? flash : 0;
    }

    public static float letterbox() {
        if (!active || !director) return 0;
        float t = time();
        return Math.min(ease(t / 10f), 1 - ease((t - (END - 12)) / 12f));
    }

    /** The target is destroyed at the strike: hide whatever is left of it (dying body, armour). */
    public static boolean hides(EntityRenderState state) {
        if (!active || age < gone || age > gone + 60 || hiddenType == null || state.entityType != hiddenType) return false;
        double dx = state.x - lastCenter.x, dz = state.z - lastCenter.z;
        double gx = state.x - ground.x, gz = state.z - ground.z;
        return (dx * dx + dz * dz < 4 || gx * gx + gz * gz < 4) && Math.abs(state.y - ground.y) < PrismEffects.ROCKET_HEIGHT + 6;
    }

    private static float time() {
        Minecraft mc = Minecraft.getInstance();
        return age + (mc.isPaused() ? 0 : mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    private static @Nullable Entity target(ClientLevel level) {
        Entity e = level.getEntity(targetId);
        return e != null && e.isAlive() ? e : null;
    }

    /** Centre of the target this frame (it is moved by the server), or where it was last seen. */
    private static Vec3 targetCenter(ClientLevel level, float partial) {
        Entity e = age < hit ? target(level) : null;
        if (e == null) return lastCenter;
        return e.getPosition(partial).add(0, e.getBbHeight() / 2, 0);
    }

    // ---------------------------------------------------------------- tick

    public static void tick() {
        if (!active) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            active = false;
            return;
        }
        age++;
        shake *= 0.86f;
        flash *= 0.78f;
        if (flash < 0.01f) flash = 0;
        Entity e = age <= hit ? target(level) : null;
        if (e != null) lastCenter = e.position().add(0, e.getBbHeight() / 2, 0);

        switch (round) {
            case RED -> tickPhoenix(level);
            case ORANGE -> tickRocket(level, e);
            case YELLOW -> tickSphere();
            case GREEN -> tickRoots();
            case BLUE -> tickCrystal(level);
            case INDIGO -> tickOrbit();
            case VIOLET -> tickCrack(level, e);
        }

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
        if (age > END && SPARKS.isEmpty() && ICE.isEmpty() && MOTES.isEmpty() && PIECES.isEmpty() && SMOKE.isEmpty()) active = false;
    }

    private static Spark spark(Vec3 pos, Vec3 vel, int life, int color, float width) {
        Spark s = new Spark();
        s.pos = pos;
        s.vel = vel;
        s.max = s.life = life;
        s.color = color;
        s.width = width;
        SPARKS.add(s);
        return s;
    }

    private static Piece piece(Vec3 pos, Vec3 vel, float size, int tint, int life, boolean smoke) {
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

    private static void puff(Vec3 pos, Vec3 vel, float size, float grow, int life, int color) {
        Puff p = new Puff();
        p.pos = pos;
        p.vel = vel;
        p.size = size;
        p.grow = grow;
        p.max = p.life = life;
        p.color = color;
        SMOKE.add(p);
    }

    /** A random point on the surface of the body box, up to {@code top} of its height. */
    private static Vec3 onBody(Entity e, float top) {
        AABB b = e.getBoundingBox();
        double y = b.minY + RNG.nextDouble() * (b.maxY - b.minY) * top;
        return switch (RNG.nextInt(4)) {
            case 0 -> new Vec3(b.minX, y, Mth.lerp(RNG.nextDouble(), b.minZ, b.maxZ));
            case 1 -> new Vec3(b.maxX, y, Mth.lerp(RNG.nextDouble(), b.minZ, b.maxZ));
            case 2 -> new Vec3(Mth.lerp(RNG.nextDouble(), b.minX, b.maxX), y, b.minZ);
            default -> new Vec3(Mth.lerp(RNG.nextDouble(), b.minX, b.maxX), y, b.maxZ);
        };
    }

    private static Vec3 randomDir() {
        return new Vec3(RNG.nextGaussian(), RNG.nextGaussian(), RNG.nextGaussian()).normalize();
    }

    private static int fire() {
        return FIRE[RNG.nextInt(FIRE.length)];
    }

    // ---------------------------------------------------------------- red: phoenix

    private static Vec3 phoenixAt(float t) {
        double u = Math.pow(Mth.clamp(t / hit, 0, 1), 1.7);
        Vec3 p0 = ground.add(perp.scale(16)).add(side.scale(-7)).add(0, 22, 0);
        Vec3 p1 = ground.add(perp.scale(5)).add(side.scale(-2)).add(0, 17, 0);
        Vec3 p2 = center;
        double a = (1 - u) * (1 - u), b = 2 * (1 - u) * u, c = u * u;
        return p0.scale(a).add(p1.scale(b)).add(p2.scale(c));
    }

    private static void tickPhoenix(ClientLevel level) {
        if (age <= hit) {
            Vec3 p = phoenixAt(age);
            TRAIL.add(p);
            if (TRAIL.size() > 18) TRAIL.remove(0);
            for (int i = 0; i < 6; i++) {
                Spark s = spark(p.add(randomDir().scale(1.4 * RNG.nextDouble())), randomDir().scale(0.05).add(0, 0.03, 0), 10 + RNG.nextInt(12), fire(), 0.12f);
                s.grav = -0.004f;
            }
        }
        // charred: embers smoke off it, then it crumbles from the top into ash
        Entity body = age < gone ? target(level) : null;
        if (body != null && age > hit) {
            if (age % 2 == 0) puff(onBody(body, crumble(age)), new Vec3(RNG.nextGaussian() * 0.01, 0.04, RNG.nextGaussian() * 0.01), 0.25f, 0.03f, 24, 0x3A3632);
            if (age > hit + 10) for (int i = 0; i < 3; i++) {
                Vec3 at = onBody(body, crumble(age)).add(0, 0, 0);
                Vec3 out = at.subtract(body.position()).multiply(1, 0, 1).normalize();
                piece(at, out.scale(0.04 + RNG.nextDouble() * 0.06).add(0, 0.02, 0), 0.05f + RNG.nextFloat() * 0.06f, 0xFF2A2420, 30 + RNG.nextInt(15), false);
                if (RNG.nextBoolean()) puff(at, new Vec3(RNG.nextGaussian() * 0.01, -0.02, RNG.nextGaussian() * 0.01), 0.12f, 0.015f, 20, 0x2E2C2A);
            }
        }
        if (age == gone) {
            for (int i = 0; i < 18; i++) {
                Vec3 at = ground.add((RNG.nextDouble() - 0.5) * width, 0.15, (RNG.nextDouble() - 0.5) * width);
                piece(at, new Vec3(RNG.nextGaussian() * 0.06, 0.05 + RNG.nextDouble() * 0.06, RNG.nextGaussian() * 0.06), 0.05f + RNG.nextFloat() * 0.07f, 0xFF2A2420, 26 + RNG.nextInt(14), false);
            }
            for (int i = 0; i < 10; i++) puff(ground.add(RNG.nextGaussian() * 0.4, 0.3, RNG.nextGaussian() * 0.4), new Vec3(RNG.nextGaussian() * 0.03, 0.03, RNG.nextGaussian() * 0.03), 0.4f, 0.04f, 30, 0x3A3632);
        }
        if (age == hit) {
            flash = 0.45f;
            shake = 0.9f;
            burst = center;
            for (int i = 0; i < 300; i++) {
                Spark s = spark(center, randomDir().scale(0.3 + RNG.nextDouble() * 0.9), 16 + RNG.nextInt(20), fire(), 0.1f + RNG.nextFloat() * 0.12f);
                s.drag = 0.86f;
                s.grav = -0.006f;
            }
            for (int i = 0; i < 70; i++) {
                Spark s = spark(center.add(randomDir().scale(RNG.nextDouble() * 2)), new Vec3(RNG.nextGaussian() * 0.04, 0.04 + RNG.nextDouble() * 0.06, RNG.nextGaussian() * 0.04),
                        30 + RNG.nextInt(30), FIRE[1 + RNG.nextInt(3)], 0.08f);
                s.drag = 0.97f;
                s.grav = -0.001f;
                s.streak = 0.6f;
            }
        }
    }

    /** How much of the charred body is still standing (1 = all, crumbling to nothing by the end). */
    private static float crumble(float t) {
        return 1 - 0.95f * ease((t - hit - 10) / (gone - hit - 10f));
    }

    /** Glowing ember cracks over the charred body. */
    private static void drawEmbers(Fx.Ctx ctx, float t) {
        Entity e = t < gone ? target(ctx.level()) : null;
        if (e == null || t < hit) return;
        Vec3 cam = ctx.cam();
        Vec3 feet = e.getPosition(ctx.partial());
        float hw = e.getBbWidth() / 2 + 0.02f, h = e.getBbHeight() * crumble(t);
        float glow = 0.55f + 0.35f * (float) Math.sin(t * 0.9) * (float) Math.sin(t * 0.37 + 1);
        float fade = 1 - clamp01((t - (gone - 6)) / 6f);
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            for (float[] c : CRACKS) {
                int face = (int) c[0];
                Vec3 prev = null;
                for (int k = 0; k < 5; k++) {
                    double u = (c[1 + k * 2] - 0.5) * 2 * hw, y = c[2 + k * 2] * h;
                    Vec3 p = switch (face) {
                        case 0 -> feet.add(hw, y, u);
                        case 1 -> feet.add(-hw, y, u);
                        case 2 -> feet.add(u, y, hw);
                        default -> feet.add(u, y, -hw);
                    };
                    if (prev != null) {
                        FxDraw.line(vc, pose, cam, prev, p, 0.2f, FxDraw.argb(0.35f * glow * fade, 0xE84A12), FxDraw.argb(0.35f * glow * fade, 0xE84A12));
                        FxDraw.line(vc, pose, cam, prev, p, 0.06f, FxDraw.argb(glow * fade, 0xFF9A30), FxDraw.argb(glow * fade, 0xFF9A30));
                    }
                    prev = p;
                }
            }
        });
    }

    private static void drawPhoenix(Fx.Ctx ctx, float t) {
        drawEmbers(ctx, t);
        Vec3 cam = ctx.cam();
        if (t < hit) {
            Vec3 p = phoenixAt(t);
            Vec3 dir = phoenixAt(t + 0.5f).subtract(phoenixAt(t - 0.5f));
            dir = dir.lengthSqr() < 1e-6 ? new Vec3(0, -1, 0) : dir.normalize();
            Vec3 right = dir.cross(new Vec3(0, 1, 0));
            right = right.lengthSqr() < 1e-4 ? perp : right.normalize();
            Vec3 up = right.cross(dir).normalize();
            double u = Math.pow(Mth.clamp(t / hit, 0, 1), 1.7);
            float fold = smooth((float) (u - 0.55) / 0.35f);
            float appear = easeOut(t / 5f);
            float S = 3.4f * appear;
            double flap = Math.sin(t * 0.75) * 0.75 * (1 - fold);
            Vec3 shoulder = p.subtract(dir.scale(0.5));
            Vec3 fp = p, fdir = dir, fr = right, fu = up;
            ctx.draw(FxDraw.ADD, (pose, vc) -> {
                // halo
                FxDraw.dot(vc, pose, cam, fp, 4.5f * appear, FxDraw.argb(0.16f, 0xE84A18), ctx.basis());
                // wings: feathers swept back, flapping while it glides, folded for the dive
                for (int s = -1; s <= 1; s += 2) {
                    Vec3 wd = fr.scale(s * Math.cos(flap)).add(fu.scale(Math.sin(flap) + 0.15));
                    wd = wd.scale(1 - fold * 0.75).add(fdir.scale(-fold * 0.9)).normalize();
                    Vec3 prevTip = null;
                    for (int k = 0; k <= 6; k++) {
                        float kk = k / 6f;
                        Vec3 root = shoulder.add(wd.scale(S * 0.55 * kk)).subtract(fdir.scale(0.15 * k));
                        Vec3 tip = shoulder.add(wd.scale(S * (1 - kk * 0.35))).subtract(fdir.scale(0.4 + kk * 2.2));
                        int inner = FxDraw.lerpRgb(0xFFA030, 0xFF5A14, kk);
                        int outer = FxDraw.lerpRgb(0xE8401A, 0xB01810, kk);
                        FxDraw.line(vc, pose, cam, root, tip, 0.55f - kk * 0.15f, FxDraw.argb(0.6f, inner), FxDraw.argb(0.35f, outer));
                        if (prevTip != null)
                            FxDraw.glowQuad(vc, pose, cam, shoulder, prevTip, tip, tip,
                                    FxDraw.argb(0.3f, 0xFF7A20), FxDraw.argb(0.14f, 0xE83A14), FxDraw.argb(0.14f, 0xE83A14), FxDraw.argb(0.14f, 0xE83A14));
                        prevTip = tip;
                    }
                }
                // body and head
                FxDraw.line(vc, pose, cam, fp.add(fdir.scale(0.4)), fp.subtract(fdir.scale(2.4)), 1.1f * appear, FxDraw.argb(0.75f, 0xFFB040), FxDraw.argb(0.45f, 0xE84A18));
                FxDraw.dot(vc, pose, cam, fp.add(fdir.scale(0.55)), 0.45f * appear, FxDraw.argb(0.9f, 0xFFE0A0), ctx.basis());
                FxDraw.dot(vc, pose, cam, fp, 1.6f * appear, FxDraw.argb(0.45f, 0xFF7A20), ctx.basis());
                // tail: three flame ribbons along its path
                List<Vec3> pts = new ArrayList<>(TRAIL);
                pts.add(fp.subtract(fdir.scale(1.6)));
                java.util.Collections.reverse(pts);
                for (int r = -1; r <= 1; r++) {
                    List<Vec3> tail = new ArrayList<>();
                    float[] w = new float[pts.size()];
                    int[] c = new int[pts.size()];
                    for (int i = 0; i < pts.size(); i++) {
                        float k = i / (float) Math.max(1, pts.size() - 1);
                        double wave = Math.sin(t * 0.5 + i * 0.7 + r * 2) * 0.5 * k;
                        tail.add(pts.get(i).add(fr.scale(r * 0.6 * k + wave)).add(fu.scale(-0.4 * k * Math.abs(r))));
                        w[i] = (r == 0 ? 1.4f : 0.9f) * (1 - k) * appear;
                        c[i] = FxDraw.argb(0.6f * (1 - k), FxDraw.lerpRgb(0xFF9A28, 0xC81E14, k));
                    }
                    FxDraw.path(vc, pose, cam, tail, w, c);
                }
            });
        } else {
            float tau = t - hit;
            ctx.draw(FxDraw.ADD, (pose, vc) -> {
                // the fireball, swelling and burning out
                float k = easeOut(tau / 8f), fade = 1 - clamp01(tau / 16f);
                if (fade > 0) {
                    FxDraw.dot(vc, pose, ctx.cam(), burst, 5.5f * k, FxDraw.argb(0.45f * fade, 0xC81E14), ctx.basis());
                    FxDraw.dot(vc, pose, ctx.cam(), burst, 4f * k, FxDraw.argb(0.45f * fade, 0xFF5A14), ctx.basis());
                    FxDraw.dot(vc, pose, ctx.cam(), burst, 2.2f * k, FxDraw.argb(0.5f * fade, 0xFFB040), ctx.basis());
                }
                // a ring of fire runs over the ground
                float rk = easeOut(tau / 14f), rf = 1 - clamp01(tau / 18f);
                if (rf > 0) FxDraw.ring(vc, pose, ctx.cam(), ground.add(0, 0.12, 0), new Vector3f(0, 1, 0), 0.5f + 7 * rk, 0.6f, FxDraw.argb(0.8f * rf, 0xFF6A1A), 64);
            });
        }
    }

    // ---------------------------------------------------------------- orange: firework

    private static void tickRocket(ClientLevel level, @Nullable Entity e) {
        Vec3 feet = e != null ? e.position() : lastCenter.subtract(0, height / 2, 0);
        if (age < 8) {
            for (int i = 0; i < 8; i++) {
                Spark s = spark(feet.add(RNG.nextGaussian() * 0.15, 0.1, RNG.nextGaussian() * 0.15),
                        new Vec3(RNG.nextGaussian() * 0.08, 0.15 + RNG.nextDouble() * 0.2, RNG.nextGaussian() * 0.08), 6 + RNG.nextInt(6), RNG.nextBoolean() ? 0xFFF4C0 : 0xFFC040, 0.06f);
                s.grav = 0.03f;
            }
        } else if (age < hit) {
            TRAIL.add(feet);
            for (int i = 0; i < 12; i++) {
                Spark s = spark(feet.add(RNG.nextGaussian() * 0.15, 0, RNG.nextGaussian() * 0.15),
                        new Vec3(RNG.nextGaussian() * 0.06, -0.4 - RNG.nextDouble() * 0.4, RNG.nextGaussian() * 0.06), 8 + RNG.nextInt(8), RNG.nextBoolean() ? 0xFF8A1F : 0xFFC040, 0.1f);
                s.drag = 0.88f;
            }
        }
        if (age == hit) {
            burst = lastCenter;
            flash = 0.3f;
            shake = 0.6f;
            for (int i = 0; i < 340; i++) {
                Spark s = spark(burst, randomDir().scale(0.85 + RNG.nextDouble() * 0.15), 26 + RNG.nextInt(10), i % 3 == 0 ? 0xFFB030 : 0xFF7A14, 0.12f);
                s.drag = 0.9f;
                s.grav = 0.012f;
                s.streak = 2.2f;
            }
            for (int i = 0; i < 140; i++) {
                Spark s = spark(burst, randomDir().scale(0.45 + RNG.nextDouble() * 0.1), 20 + RNG.nextInt(8), 0xFFD060, 0.09f);
                s.drag = 0.9f;
                s.grav = 0.01f;
            }
            // what is left of it rains down, smoking, and lies there
            for (int i = 0; i < 26; i++) {
                Piece p = piece(burst.add(randomDir().scale(0.3)), randomDir().scale(0.15 + RNG.nextDouble() * 0.25).add(0, 0.12, 0), 0.08f + RNG.nextFloat() * 0.1f, 0xFF9A8878, END + 20, true);
                p.grav = 0.03f;
            }
        }
        // crackle: little white stars winking inside the falling sphere
        if (age > hit + 10 && age < hit + 30) {
            for (int i = 0; i < 6; i++) {
                Spark s = spark(burst.add(randomDir().scale(2 + RNG.nextDouble() * 5)).add(0, -(age - hit) * 0.08, 0), Vec3.ZERO, 3 + RNG.nextInt(3), RNG.nextBoolean() ? 0xFFE0A0 : 0xFF9A30, 0.4f);
                s.bit = true;
            }
        }
    }

    private static void drawRocket(Fx.Ctx ctx, float t) {
        Vec3 cam = ctx.cam();
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            if (t >= 8 && !TRAIL.isEmpty()) {
                // the smoke trail, a pale line from the ground to the rocket, fading after the burst
                float fade = t < hit ? 1 : 1 - clamp01((t - hit) / 24f);
                Vec3 top = t < hit ? targetCenter(ctx.level(), ctx.partial()).subtract(0, height / 2, 0) : TRAIL.getLast();
                if (fade > 0) FxDraw.line(vc, pose, cam, ground.add(0, 0.2, 0), top, 0.6f, FxDraw.argb(0.12f * fade, 0xFFE0C0), FxDraw.argb(0.3f * fade, 0xFFE0C0));
                if (t < hit) {
                    FxDraw.dot(vc, pose, cam, top, 1.3f, FxDraw.argb(0.9f, 0xFFD060), ctx.basis());
                    FxDraw.dot(vc, pose, cam, top, 0.5f, FxDraw.argb(1, 0xFFFFFF), ctx.basis());
                }
            } else if (t < 8) {
                FxDraw.dot(vc, pose, cam, ground.add(0, 0.2, 0), 0.6f + 0.2f * (float) Math.sin(t * 3), FxDraw.argb(0.9f, 0xFFE070), ctx.basis());
            }
            if (t >= hit) {
                float tau = t - hit, f = 1 - clamp01(tau / 7f);
                if (f > 0) {
                    FxDraw.dot(vc, pose, cam, burst, 7 * easeOut(tau / 4f), FxDraw.argb(0.4f * f, 0xFF6A14), ctx.basis());
                    FxDraw.dot(vc, pose, cam, burst, 2.5f, FxDraw.argb(0.6f * f, 0xFFB040), ctx.basis());
                }
            }
        });
    }

    // ---------------------------------------------------------------- yellow: electric sphere

    private static float sphereRadius(float t) {
        float r = Math.max(width, height) * 0.62f + 0.55f;
        r *= easeOut(t / 10f);
        if (t > hit - 6) r *= 1 - 0.25f * ease((t - (hit - 6)) / 6f);
        return r;
    }

    private static void tickSphere() {
        if (age < hit) {
            float r = sphereRadius(age);
            for (int i = 0; i < 4; i++) {
                Vec3 d = randomDir();
                Spark s = spark(lastCenter.add(d.scale(r)), d.cross(randomDir()).scale(0.08), 4 + RNG.nextInt(4), RNG.nextBoolean() ? 0xFFFFFF : 0xFFE860, 0.06f);
                s.drag = 0.8f;
            }
            if (age > 12 && age % 4 == 0) shake = Math.max(shake, 0.12f);
        }
        if (age == hit) {
            for (int i = 0; i < 30; i++)
                piece(lastCenter.add(randomDir().scale(RNG.nextDouble() * 0.5)), randomDir().scale(0.2 + RNG.nextDouble() * 0.4).add(0, 0.12, 0), 0.07f + RNG.nextFloat() * 0.08f, 0xFF2E2622, 40 + RNG.nextInt(20), true);
        }
        if (age == hit) {
            burst = lastCenter;
            flash = 0.55f;
            shake = 0.8f;
            for (int i = 0; i < 240; i++) {
                Spark s = spark(burst, randomDir().scale(0.4 + RNG.nextDouble() * 0.7), 12 + RNG.nextInt(16), i % 3 == 0 ? 0xFFFFFF : 0xFFD60A, 0.08f);
                s.drag = 0.88f;
                s.grav = 0.02f;
            }
        }
    }

    /** A jagged lightning path from a to b. */
    private static void bolt(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 a, Vec3 b, Random r, int segs, double jag, float w, float alpha) {
        Vec3 prev = a;
        Vec3 d = b.subtract(a);
        for (int i = 1; i <= segs; i++) {
            Vec3 p = a.add(d.scale(i / (double) segs));
            if (i < segs) p = p.add(new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).scale(jag));
            FxDraw.line(vc, pose, cam, prev, p, w * 3, FxDraw.argb(0.35f * alpha, 0xFFD60A), FxDraw.argb(0.35f * alpha, 0xFFD60A));
            FxDraw.line(vc, pose, cam, prev, p, w, FxDraw.argb(alpha, 0xFFFFF0), FxDraw.argb(alpha, 0xFFFFF0));
            prev = p;
        }
    }

    /** X-ray: the body flashes black with its skeleton glowing through. */
    private static boolean xray(float t) {
        if (round != Round.YELLOW || t < 22 || t >= hit) return false;
        return t > hit - 8 ? ((int) t) % 2 == 0 : ((int) (t / 2)) % 2 == 0;
    }

    private static void drawSkeleton(Fx.Ctx ctx, float t) {
        if (!xray(t)) return;
        Entity e = target(ctx.level());
        if (!(e instanceof net.minecraft.world.entity.LivingEntity le)) return;
        Vec3 cam = ctx.cam();
        Vec3 feet = e.getPosition(ctx.partial());
        float w = e.getBbWidth(), h = e.getBbHeight();
        double yaw = Math.toRadians(Mth.rotLerp(ctx.partial(), le.yBodyRotO, le.yBodyRot));
        Vec3 right = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
        // drawn just in front of the body, toward the camera, so the dark body does not hide it
        Vec3 front = cam.subtract(feet.add(0, h / 2, 0)).multiply(1, 0, 1).normalize().scale(w * 0.55);
        java.util.function.BiFunction<Double, Double, Vec3> at = (x, y) -> feet.add(front).add(right.scale(x * w)).add(0, y * h, 0);
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            double[][] bones = {
                    {-0.22, 0.98, 0.22, 0.98}, {0.22, 0.98, 0.22, 0.8}, {0.22, 0.8, -0.22, 0.8}, {-0.22, 0.8, -0.22, 0.98},
                    {0, 0.8, 0, 0.45},
                    {-0.34, 0.72, 0, 0.69}, {0, 0.69, 0.34, 0.72}, {-0.32, 0.65, 0, 0.62}, {0, 0.62, 0.32, 0.65}, {-0.28, 0.58, 0, 0.55}, {0, 0.55, 0.28, 0.58},
                    {-0.28, 0.45, 0.28, 0.45},
                    {-0.18, 0.45, -0.2, 0.02}, {0.18, 0.45, 0.2, 0.02},
                    {-0.42, 0.76, -0.55, 0.4}, {0.42, 0.76, 0.55, 0.4}, {-0.42, 0.76, 0.42, 0.76}};
            for (double[] b : bones) {
                Vec3 a = at.apply(b[0], b[1]), c = at.apply(b[2], b[3]);
                FxDraw.line(vc, pose, cam, a, c, 0.3f, FxDraw.argb(0.4f, 0xFFD60A), FxDraw.argb(0.4f, 0xFFD60A));
                FxDraw.line(vc, pose, cam, a, c, 0.09f, FxDraw.argb(1, 0xFFFFF4), FxDraw.argb(1, 0xFFFFF4));
            }
            FxDraw.dot(vc, pose, cam, at.apply(-0.09, 0.9), 0.07f, FxDraw.argb(1, 0x000000), ctx.basis());
        });
    }

    private static void drawSphere(Fx.Ctx ctx, float t) {
        drawSkeleton(ctx, t);
        Vec3 cam = ctx.cam();
        Vec3 c = t < hit ? targetCenter(ctx.level(), ctx.partial()) : burst;
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            if (t < hit) {
                float r = sphereRadius(t);
                float power = 0.5f + 0.5f * clamp01(t / hit);
                FxDraw.dot(vc, pose, cam, c, r * 1.25f, FxDraw.argb(0.2f * power, 0xFFE860), ctx.basis());
                for (int i = 0; i < 5; i++) {
                    double a = i * 1.3 + t * 0.06 * (i + 1), b = i * 0.7 + t * 0.045 * (i + 2);
                    Vector3f n = new Vector3f((float) (Math.sin(a) * Math.cos(b)), (float) Math.cos(a), (float) (Math.sin(a) * Math.sin(b)));
                    FxDraw.ring(vc, pose, cam, c, n, r, 0.07f, FxDraw.argb(0.55f * power, 0xFFF3A0), 48);
                }
                // arcs crawling over the sphere and striking the target inside, new every two ticks
                Random rr = new Random(seed + (long) (t / 2));
                for (int i = 0; i < 7; i++) {
                    Vec3 d0 = new Vec3(rr.nextGaussian(), rr.nextGaussian(), rr.nextGaussian()).normalize();
                    Vec3 d1 = d0.add(new Vec3(rr.nextGaussian(), rr.nextGaussian(), rr.nextGaussian()).scale(0.8)).normalize();
                    Vec3 prev = c.add(d0.scale(r));
                    for (int k = 1; k <= 6; k++) {
                        Vec3 d = d0.scale(1 - k / 6.0).add(d1.scale(k / 6.0)).normalize();
                        Vec3 p = c.add(d.scale(r * (1 + rr.nextGaussian() * 0.05)));
                        FxDraw.line(vc, pose, cam, prev, p, 0.1f, FxDraw.argb(power, 0xFFFFF0), FxDraw.argb(power, 0xFFFFF0));
                        FxDraw.line(vc, pose, cam, prev, p, 0.35f, FxDraw.argb(0.3f * power, 0xFFD60A), FxDraw.argb(0.3f * power, 0xFFD60A));
                        prev = p;
                    }
                }
                if (t > 8) for (int i = 0; i < 3; i++) {
                    Vec3 d = new Vec3(rr.nextGaussian(), rr.nextGaussian(), rr.nextGaussian()).normalize();
                    bolt(vc, pose, cam, c.add(d.scale(r)), c.add(d.scale(0.2)), rr, 5, 0.18, 0.08f, power);
                }
                if (t > 10 && ((int) t) % 3 != 0) {
                    double a = rr.nextDouble() * Math.PI * 2;
                    Vec3 g = new Vec3(c.x + Math.cos(a) * (1.5 + rr.nextDouble() * 1.5), ground.y + 0.05, c.z + Math.sin(a) * (1.5 + rr.nextDouble() * 1.5));
                    bolt(vc, pose, cam, c.add(0, -r, 0), g, rr, 6, 0.25, 0.09f, 0.8f);
                }
            } else {
                // overload: bolts lash out in every direction, and the shell flies apart
                float tau = t - hit, f = 1 - clamp01(tau / 9f);
                if (f > 0) {
                    Random rr = new Random(seed + 99 + (long) (tau / 2));
                    for (int i = 0; i < 10; i++) {
                        Vec3 d = new Vec3(rr.nextGaussian(), rr.nextGaussian() * 0.6, rr.nextGaussian()).normalize();
                        bolt(vc, pose, cam, c, c.add(d.scale(5 + rr.nextDouble() * 3)), rr, 8, 0.35, 0.1f, f);
                    }
                    FxDraw.dot(vc, pose, cam, c, 3 + 4 * easeOut(tau / 5f), FxDraw.argb(0.35f * f, 0xFFD60A), ctx.basis());
                    for (int i = 0; i < 3; i++)
                        FxDraw.ring(vc, pose, cam, c, new Vector3f((float) Math.sin(i * 2.1), 1, (float) Math.cos(i * 2.1)), 1 + 6 * easeOut(tau / 8f), 0.25f, FxDraw.argb(0.7f * f, 0xFFF3A0), 48);
                }
            }
        });
    }

    // ---------------------------------------------------------------- green: dragged under

    private static float sink(float t) {
        return t < 14 ? 0 : (float) ((height + 0.6) * Math.pow(Math.min(1, (t - 14) / (hit - 14f)), 1.4));
    }

    private static float holeRadius(float t) {
        float r = (width * 0.6f + 0.95f) * easeOut(t / 8f);
        if (t > hit + 4) r *= 1 - ease((t - hit - 4) / 12f);
        return r;
    }

    private static void tickRoots() {
        if (age < hit) {
            float r = holeRadius(age);
            for (int i = 0; i < 2; i++) {
                double a = RNG.nextDouble() * Math.PI * 2;
                Spark s = spark(ground.add(Math.cos(a) * r, 0.1, Math.sin(a) * r), new Vec3(Math.cos(a) * 0.02, 0.05 + RNG.nextDouble() * 0.05, Math.sin(a) * 0.02), 10 + RNG.nextInt(8), 0x34C759, 0.07f);
                s.grav = 0.006f;
            }
        }
        if (age == hit) {
            shake = 0.5f;
            for (int i = 0; i < 60; i++) {
                double a = RNG.nextDouble() * Math.PI * 2;
                Spark s = spark(ground.add(Math.cos(a) * 0.5, 0.1, Math.sin(a) * 0.5), new Vec3(Math.cos(a) * 0.12, 0.1 + RNG.nextDouble() * 0.2, Math.sin(a) * 0.12), 14 + RNG.nextInt(10), RNG.nextBoolean() ? 0x34C759 : 0xB8F0A0, 0.08f);
                s.grav = 0.02f;
            }
        }
    }

    private static void drawRoots(Fx.Ctx ctx, float t) {
        Vec3 cam = ctx.cam();
        float hr = holeRadius(t);
        Random jr = new Random(seed);
        double[] jag = new double[28];
        for (int k = 0; k < jag.length; k++) jag[k] = 1 + (jr.nextDouble() - 0.5) * 0.35;
        int light = light(ctx.level(), ground.add(0, 1, 0), 6);
        if (hr > 0.02f) {
            ctx.draw(FxDraw.OPAQUE, (pose, vc) -> {
                // the dark hole torn in the ground, with a ragged earthen lip and cracks running out
                Vec3 up = new Vec3(0, 1, 0);
                Vec3 mid = ground.add(0, 0.035, 0), lipMid = ground.add(0, 0.025, 0);
                int n = jag.length;
                for (int k = 0; k < n; k++) {
                    double a0 = Math.PI * 2 * k / n, a1 = Math.PI * 2 * (k + 1) / n;
                    double r0 = hr * jag[k], r1 = hr * jag[(k + 1) % n];
                    Vec3 p0 = mid.add(Math.cos(a0) * r0, 0, Math.sin(a0) * r0), p1 = mid.add(Math.cos(a1) * r1, 0, Math.sin(a1) * r1);
                    FxDraw.colorQuad(vc, pose, cam, mid, p0, p1, p1, 0xFF050302, 0xFF140C06, 0xFF140C06, 0xFF140C06, FxDraw.FULL_BRIGHT, up);
                    Vec3 q0 = lipMid.add(Math.cos(a0) * r0 * 1.22, 0, Math.sin(a0) * r0 * 1.22), q1 = lipMid.add(Math.cos(a1) * r1 * 1.22, 0, Math.sin(a1) * r1 * 1.22);
                    Vec3 i0 = lipMid.add(Math.cos(a0) * r0 * 0.9, 0, Math.sin(a0) * r0 * 0.9), i1 = lipMid.add(Math.cos(a1) * r1 * 0.9, 0, Math.sin(a1) * r1 * 0.9);
                    FxDraw.colorQuad(vc, pose, cam, i0, q0, q1, i1, 0xFF3A2612, 0xFF5A3E20, 0xFF5A3E20, 0xFF3A2612, light, up);
                }
                for (int k = 0; k < 7; k++) {
                    double a = Math.PI * 2 * k / 7 + jag[k];
                    float len = (float) (hr * (1.25 + 0.5 * jag[k + 7]));
                    Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a)), w = new Vec3(-d.z, 0, d.x).scale(0.05);
                    Vec3 a0 = lipMid.add(d.scale(hr * 1.1)), a1 = lipMid.add(d.scale(len));
                    FxDraw.colorQuad(vc, pose, cam, a0.add(w), a0.subtract(w), a1, a1, 0xFF1A120A, 0xFF1A120A, 0xFF1A120A, 0xFF1A120A, light, up);
                }
            });
        }
        // roots: out of the hole, coiling up around the target, then dragging it down with them
        if (t < hit + 8) {
            float down = sink(t) + (t > hit ? (t - hit) * 0.25f : 0);
            float bodyR = width * 0.55f + 0.14f;
            List<List<Vec3>> roots = new ArrayList<>();
            List<float[]> radii = new ArrayList<>();
            Random rr = new Random(seed + 5);
            for (int i = 0; i < 9; i++) {
                double a0 = Math.PI * 2 * i / 9 + rr.nextDouble() * 0.4;
                double spin = (i % 2 == 0 ? 1 : -1) * (1.6 + rr.nextDouble());
                float reach = (float) (0.55 + rr.nextDouble() * 0.45);
                float g = easeOut((t - 3 - i * 0.5f) / 10f);
                if (g <= 0) continue;
                int n = 16;
                List<Vec3> pts = new ArrayList<>();
                float[] rad = new float[n + 1];
                for (int k = 0; k <= n; k++) {
                    float s = k / (float) n * g;
                    double rad0 = Mth.lerp(smooth(s * 3), Math.max(hr, 0.3) * 0.75, bodyR);
                    double a = a0 + s * spin * Math.PI;
                    pts.add(ground.add(Math.cos(a) * rad0, s * height * reach * 1.05 - down - 0.2, Math.sin(a) * rad0));
                    rad[k] = 0.17f - 0.11f * (k / (float) n);
                }
                roots.add(pts);
                radii.add(rad);
            }
            ctx.draw(FxDraw.BARK, (pose, vc) -> {
                for (int i = 0; i < roots.size(); i++) FxDraw.tube(vc, pose, cam, roots.get(i), radii.get(i), 7, 0xFFFFFFFF, light, 0.6f);
            });
            ctx.draw(FxDraw.LEAF, (pose, vc) -> {
                for (List<Vec3> pts : roots)
                    for (int k = 4; k < pts.size(); k += 5)
                        FxDraw.sprite(vc, pose, cam, pts.get(k).add(0.08, 0.05, 0), 0.16f, k * 0.9f, 0xFFFFFFFF, light, ctx.basis());
            });
        }
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            float glow = t < hit ? clamp01(t / 10f) : 1 - clamp01((t - hit) / 14f);
            if (glow > 0 && hr > 0.05f) FxDraw.disc(vc, pose, cam, ground.add(0, 0.06, 0), new Vector3f(0, 1, 0), hr * 1.6f, FxDraw.argb(0.25f * glow, 0x34C759), FxDraw.argb(0, 0x34C759), 32);
        });
    }

    // ---------------------------------------------------------------- blue: ice crystal

    /** Tilt of the frozen statue (degrees) as it topples sideways after the crystal breaks. */
    private static float topple(float t) {
        return 88 * (float) Math.pow(clamp01((t - hit - 2) / (gone - hit - 2f)), 2.2);
    }

    private static org.joml.Quaternionf toppleRot(float t) {
        Vector3f axis = new Vector3f(0, 1, 0).cross(new Vector3f((float) perp.x, 0, (float) perp.z)).normalize();
        return new org.joml.Quaternionf().rotateAxis((float) Math.toRadians(topple(t)), axis);
    }

    private static void tickCrystal(ClientLevel level) {
        if (age == gone) {
            flash = 0.15f;
            shake = 0.7f;
            Vec3 lying = ground.add(perp.scale(width / 2)).add(0, width / 2, 0);
            for (int i = 0; i < 34; i++) {
                Vec3 at = lying.add(perp.scale(RNG.nextDouble() * height)).add(RNG.nextGaussian() * 0.2, RNG.nextGaussian() * 0.15, RNG.nextGaussian() * 0.2);
                Vec3 out = at.subtract(lying).multiply(1, 0, 1).normalize();
                piece(at, out.scale(0.08 + RNG.nextDouble() * 0.15).add(randomDir().scale(0.08)).add(0, 0.15 + RNG.nextDouble() * 0.15, 0), 0.08f + RNG.nextFloat() * 0.1f, 0xFFB4DCFF, 30 + RNG.nextInt(20), false);
            }
            for (int i = 0; i < 50; i++) {
                IceShard s = new IceShard();
                s.pos = lying.add(perp.scale(RNG.nextDouble() * height));
                s.vel = randomDir().scale(0.15 + RNG.nextDouble() * 0.2).add(0, 0.2, 0);
                s.dir = new Vector3f((float) RNG.nextGaussian(), (float) RNG.nextGaussian(), (float) RNG.nextGaussian()).normalize();
                s.len = 0.18f + RNG.nextFloat() * 0.35f;
                s.r = 0.04f + RNG.nextFloat() * 0.07f;
                s.spin = (RNG.nextFloat() - 0.5f) * 0.6f;
                s.max = s.life = 22 + RNG.nextInt(16);
                ICE.add(s);
            }
            for (int i = 0; i < 80; i++) {
                Spark s = spark(lying.add(perp.scale(RNG.nextDouble() * height)), randomDir().scale(0.2 + RNG.nextDouble() * 0.3), 8 + RNG.nextInt(10), RNG.nextBoolean() ? 0xFFFFFF : 0x9AD8FF, 0.06f);
                s.drag = 0.86f;
                s.grav = 0.015f;
            }
        }
        if (age > hit - 10 && age < hit) shake = Math.max(shake, 0.08f + 0.02f * (age - hit + 10));
        if (age == hit) {
            flash = 0.3f;
            shake = 0.7f;
            float r = width * 0.75f + 0.35f;
            for (int i = 0; i < 150; i++) {
                IceShard s = new IceShard();
                double a = RNG.nextDouble() * Math.PI * 2, rad = RNG.nextDouble() * r;
                s.pos = ground.add(Math.cos(a) * rad, RNG.nextDouble() * height * 1.3, Math.sin(a) * rad);
                Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
                s.vel = out.scale(0.2 + RNG.nextDouble() * 0.45).add(0, 0.12 + RNG.nextDouble() * 0.3, 0);
                s.dir = new Vector3f((float) RNG.nextGaussian(), (float) RNG.nextGaussian(), (float) RNG.nextGaussian()).normalize();
                s.len = 0.22f + RNG.nextFloat() * 0.5f;
                s.r = 0.05f + RNG.nextFloat() * 0.09f;
                s.spin = (RNG.nextFloat() - 0.5f) * 0.6f;
                s.max = s.life = 26 + RNG.nextInt(18);
                ICE.add(s);
            }
            for (int i = 0; i < 170; i++) {
                Spark s = spark(center.add(randomDir().scale(RNG.nextDouble() * r)), randomDir().scale(0.3 + RNG.nextDouble() * 0.5), 10 + RNG.nextInt(14), RNG.nextBoolean() ? 0xFFFFFF : 0x9AD8FF, 0.07f);
                s.drag = 0.86f;
                s.grav = 0.015f;
            }
            for (int i = 0; i < 18; i++) {
                Spark s = spark(center.add(randomDir().scale(1.5)), randomDir().scale(0.03), 22 + RNG.nextInt(10), 0xA8E4FF, 1.3f);
                s.bit = true;
                s.drag = 0.95f;
            }
        }
    }

    private static void drawCrystal(Fx.Ctx ctx, float t) {
        Vec3 cam = ctx.cam();
        int light = light(ctx.level(), ground.add(0, height + 0.5, 0), 12);
        float r = width * 0.75f + 0.35f;
        if (t < hit) {
            Random rr = new Random(seed);
            ctx.draw(FxDraw.ICE, (pose, vc) -> {
                float g = easeOut(t / 10f);
                FxDraw.crystal(vc, pose, cam, ground.add(0, -0.3, 0), new Vector3f(0, 1, 0), (height * 1.35f + 0.6f) * g, r * g, 0xB4FFFFFF, light);
                for (int k = 0; k < 8; k++) {
                    double a = Math.PI * 2 * k / 8 + rr.nextDouble() * 0.5;
                    float gk = easeOut((t - 2 - k) / 8f);
                    if (gk <= 0) continue;
                    Vector3f dir = new Vector3f((float) Math.cos(a) * 0.6f, 1, (float) Math.sin(a) * 0.6f);
                    float len = (float) (0.5 + rr.nextDouble() * 0.7) * height * gk;
                    FxDraw.crystal(vc, pose, cam, ground.add(Math.cos(a) * r * 0.85, -0.1, Math.sin(a) * r * 0.85), dir, len, (0.22f + rr.nextFloat() * 0.18f) * gk, 0xD0FFFFFF, light);
                }
            });
            ctx.draw(FxDraw.ADD, (pose, vc) -> {
                FxDraw.disc(vc, pose, cam, ground.add(0, 0.05, 0), new Vector3f(0, 1, 0), 2.8f * easeOut(t / 10f), FxDraw.argb(0.35f, 0xA8E4FF), FxDraw.argb(0, 0xA8E4FF), 32);
                Random gr = new Random(seed + (long) (t / 3));
                for (int i = 0; i < 4; i++) {
                    Vec3 p = ground.add((gr.nextDouble() - 0.5) * r * 1.6, gr.nextDouble() * height * 1.2, (gr.nextDouble() - 0.5) * r * 1.6);
                    FxDraw.star(vc, pose, cam, p, 0.35f, (float) (t * 0.1), FxDraw.argb(0.8f, 0xFFFFFF), ctx.basis());
                }
                // cracks spreading over the crystal just before it breaks
                float ck = clamp01((t - (hit - 10)) / 10f);
                if (ck > 0) {
                    Random cr = new Random(seed + 7);
                    for (int i = 0; i < 9; i++) {
                        double a = cr.nextDouble() * Math.PI * 2;
                        Vec3 p = ground.add(Math.cos(a) * r * 0.95, 0.3 + cr.nextDouble() * height, Math.sin(a) * r * 0.95);
                        int segs = Math.max(1, (int) (6 * ck));
                        for (int k = 0; k < segs; k++) {
                            a += (cr.nextDouble() - 0.5) * 0.5;
                            Vec3 q = new Vec3(ground.x + Math.cos(a) * r * 0.95, p.y + (cr.nextDouble() - 0.4) * 0.35, ground.z + Math.sin(a) * r * 0.95);
                            FxDraw.line(vc, pose, cam, p, q, 0.06f, FxDraw.argb(0.9f, 0xFFFFFF), FxDraw.argb(0.9f, 0xE0F4FF));
                            p = q;
                        }
                    }
                }
            });
        }
        // the frozen statue: a frosted crust around the body, toppling with it
        Entity statue = t >= hit && t < gone ? target(ctx.level()) : null;
        if (statue != null) {
            Vec3 feet = statue.getPosition(ctx.partial());
            float hw = statue.getBbWidth() / 2 + 0.1f, hh = statue.getBbHeight() / 2 + 0.08f;
            org.joml.Quaternionf q = toppleRot(t);
            Vector3f off = q.transform(new Vector3f(-(float) perp.x * statue.getBbWidth() / 2, statue.getBbHeight() / 2, -(float) perp.z * statue.getBbWidth() / 2));
            Vec3 mid = feet.add(perp.scale(statue.getBbWidth() / 2)).add(off.x, off.y, off.z);
            ctx.draw(FxDraw.ICE, (pose, vc) -> FxDraw.box(vc, pose, cam, mid, q, hw, hh, hw, 0, 0, 1, 1, 0x9CE0F4FF, light));
        }
        if (!ICE.isEmpty()) {
            float pt = ctx.partial();
            ctx.draw(FxDraw.ICE, (pose, vc) -> {
                for (IceShard s : ICE) {
                    float k = Math.min(1, s.life / 8f);
                    FxDraw.crystal(vc, pose, cam, s.pos.add(s.vel.scale(pt)), s.dir, s.len * k, s.r * k, 0xE0FFFFFF, light);
                }
            });
        }
    }

    // ---------------------------------------------------------------- indigo: orbit and implosion

    private static Vec3 orbitPoint() {
        return ground.add(0, PrismEffects.orbitHeight(height), 0);
    }

    private static void tickOrbit() {
        Vec3 l = orbitPoint();
        if (age <= hit) {
            TRAIL.add(lastCenter);
            if (TRAIL.size() > 14) TRAIL.remove(0);
            float f = age / (float) hit;
            for (int i = 0; i < 2 + (int) (3 * f); i++) {
                Vec3 d = randomDir().multiply(1, 0.4, 1).normalize();
                Spark m = new Spark();
                m.pos = l.add(d.scale(4.5 + RNG.nextDouble() * 2.5));
                m.vel = d.cross(new Vec3(0, 1, 0)).scale(0.18);
                m.max = m.life = 40;
                m.color = RNG.nextInt(3) == 0 ? 0xB8B0FF : RNG.nextBoolean() ? 0x5856D6 : 0x7C74FF;
                m.width = 0.07f;
                MOTES.add(m);
            }
        }
        for (Spark m : MOTES) {
            Vec3 to = l.subtract(m.pos);
            double d = to.length();
            m.vel = m.vel.scale(0.94).add(to.scale(0.035 / Math.max(0.5, d) * 2)).add(to.cross(new Vec3(0, 1, 0)).normalize().scale(0.012));
            m.pos = m.pos.add(m.vel);
            m.life--;
            if (d < 0.3) m.life = 0;
        }
        MOTES.removeIf(m -> m.life <= 0);
        if (age > hit - 8 && age < hit) shake = Math.max(shake, 0.1f);
        if (age == hit) {
            flash = 0.5f;
            shake = 0.9f;
            burst = l;
            for (int i = 0; i < 220; i++) {
                Vec3 d = randomDir();
                Spark s = spark(l, d.multiply(1, 0.35, 1).scale(0.6 + RNG.nextDouble() * 0.7), 12 + RNG.nextInt(16), RNG.nextInt(3) == 0 ? 0xB8B0FF : 0x5856D6, 0.09f);
                s.drag = 0.87f;
            }
        }
    }

    private static void drawOrbit(Fx.Ctx ctx, float t) {
        Vec3 cam = ctx.cam();
        Vec3 l = orbitPoint();
        float f = clamp01(t / hit);
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            if (t < hit + 10) {
                float core = t < hit ? easeOut(t / 6f) * (0.6f + 0.5f * f) : 1 - clamp01((t - hit) / 10f);
                FxDraw.dot(vc, pose, cam, l, 3.2f * core, FxDraw.argb(0.35f, 0x5856D6), ctx.basis());
                FxDraw.dot(vc, pose, cam, l, 1.2f * core, FxDraw.argb(0.6f, 0x7C74FF), ctx.basis());
                FxDraw.dot(vc, pose, cam, l, 0.4f * core, FxDraw.argb(0.9f, 0xE0DCFF), ctx.basis());
                FxDraw.star(vc, pose, cam, l, 2.2f * core, t * 0.08f, FxDraw.argb(0.55f, 0x9A8CFF), ctx.basis());
            }
            if (t < hit) {
                // the pull: rings closing in on the point, faster and faster
                for (int i = 0; i < 3; i++) {
                    float ph = (float) ((t * (0.05 + 0.08 * f) + i / 3.0) % 1.0);
                    float rad = 4.5f * (1 - ph);
                    Vector3f n = new Vector3f((float) Math.sin(i * 1.7), 2.2f, (float) Math.cos(i * 1.7));
                    FxDraw.ring(vc, pose, cam, l, n, rad, 0.12f, FxDraw.argb(0.5f * ph, 0x7C74FF), 48);
                }
                if (TRAIL.size() > 1) {
                    List<Vec3> pts = new ArrayList<>(TRAIL);
                    pts.add(targetCenter(ctx.level(), ctx.partial()));
                    float[] w = new float[pts.size()];
                    int[] c = new int[pts.size()];
                    for (int i = 0; i < pts.size(); i++) {
                        float k = i / (float) (pts.size() - 1);
                        w[i] = 0.9f * k;
                        c[i] = FxDraw.argb(0.5f * k, FxDraw.lerpRgb(0x5856D6, 0xBF5AF2, k));
                    }
                    FxDraw.path(vc, pose, cam, pts, w, c);
                }
                for (Spark m : MOTES) {
                    float a = Math.min(1, m.life / 8f);
                    FxDraw.line(vc, pose, cam, m.pos, m.pos.subtract(m.vel.scale(1.2)), m.width, FxDraw.argb(0.7f * a, m.color), FxDraw.argb(0, m.color));
                }
            } else {
                float tau = t - hit, rf = 1 - clamp01(tau / 12f);
                if (rf > 0) {
                    FxDraw.ring(vc, pose, cam, l, new Vector3f(0, 1, 0), 0.3f + 9 * easeOut(tau / 12f), 0.5f, FxDraw.argb(0.8f * rf, 0xB8B0FF), 64);
                    FxDraw.ring(vc, pose, cam, l, new Vector3f(0.2f, 1, 0.1f), 0.2f + 6 * easeOut(tau / 10f), 0.3f, FxDraw.argb(0.6f * rf, 0x5856D6), 64);
                }
            }
        });
    }

    // ---------------------------------------------------------------- violet: crack in the air

    private static Vec3 crackCenter() {
        return center.subtract(side.scale(Math.max(1.9, width * 0.5 + 1.4))).add(0, 0.25, 0);
    }

    private static float crackLength() {
        return Math.max(2.6f, height * 1.2f);
    }

    private static float crackOpen(float t) {
        float w = 0.55f * easeOut(t / 10f) * (1 + 0.12f * (float) Math.sin(t * 0.8));
        if (t > hit) w *= 1 + 0.5f * (1 - clamp01((t - hit) / 4f));
        if (t > hit + 3) w *= 1 - ease((t - hit - 3) / 10f);
        return w;
    }

    private static void tickCrack(ClientLevel level, @Nullable Entity e) {
        Vec3 k = crackCenter();
        if (age >= 10 && age < hit && e != null) {
            AABB box = e.getBoundingBox();
            float f = (age - 10) / (float) (hit - 10);
            for (int i = 0; i < 6 + (int) (18 * f); i++) {
                Spark m = new Spark();
                m.pos = new Vec3(Mth.lerp(RNG.nextDouble(), box.minX, box.maxX), Mth.lerp(RNG.nextDouble(), box.minY, box.maxY), Mth.lerp(RNG.nextDouble(), box.minZ, box.maxZ));
                m.vel = randomDir().scale(0.03);
                m.max = m.life = 40;
                m.color = RNG.nextInt(3) == 0 ? 0xE0A8FF : 0xBF5AF2;
                m.width = 0.05f + RNG.nextFloat() * 0.06f;
                m.bit = RNG.nextInt(3) != 0;
                m.u0 = RNG.nextFloat() * 0.85f;
                m.v0 = RNG.nextFloat() * 0.6f;
                MOTES.add(m);
            }
        }
        float len = crackLength();
        for (Spark m : MOTES) {
            Vec3 aim = k.add(0, Mth.clamp(m.pos.y - k.y, -len * 0.35, len * 0.35), 0);
            Vec3 to = aim.subtract(m.pos);
            double d = to.length();
            double swirl = 0.015 * Math.min(1, d / 1.5);
            m.vel = m.vel.scale(0.9).add(to.normalize().scale(0.07)).add(to.cross(new Vec3(0, 1, 0)).normalize().scale(swirl));
            m.pos = m.pos.add(m.vel);
            m.life--;
            if (d < 0.55 || age > hit + 12) m.life = 0;
        }
        MOTES.removeIf(m -> m.life <= 0);
        if (age == hit) {
            shake = 0.5f;
            flash = 0.2f;
            for (int i = 0; i < 90; i++) {
                Spark m = new Spark();
                m.pos = lastCenter.add(randomDir().scale(RNG.nextDouble() * width));
                m.vel = randomDir().scale(0.1);
                m.max = m.life = 30;
                m.color = RNG.nextBoolean() ? 0xBF5AF2 : 0xE0A8FF;
                m.width = 0.06f;
                m.bit = RNG.nextBoolean();
                m.u0 = RNG.nextFloat() * 0.85f;
                m.v0 = RNG.nextFloat() * 0.6f;
                MOTES.add(m);
            }
        }
        if (age == hit + 13) {
            for (int i = 0; i < 40; i++) {
                Spark s = spark(k.add(0, (RNG.nextDouble() - 0.5) * len, 0), perp.scale(RNG.nextGaussian() * 0.15).add(side.scale(RNG.nextGaussian() * 0.1)), 8 + RNG.nextInt(8), 0xE0A8FF, 0.06f);
                s.drag = 0.85f;
            }
        }
    }

    private static void drawCrack(Fx.Ctx ctx, float t) {
        Vec3 cam = ctx.cam();
        Vec3 k = crackCenter();
        float len = crackLength();
        float w = crackOpen(t);
        int n = 12;
        Random jr = new Random(seed);
        Vec3[] spine = new Vec3[n + 1];
        float[] env = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float s = i / (float) n;
            spine[i] = k.add(0, (s - 0.5) * len, 0).add(perp.scale((jr.nextDouble() - 0.5) * 0.45 + (s - 0.5) * 0.3));
            env[i] = (float) Math.pow(Math.sin(Math.PI * s), 0.7) * (0.75f + 0.5f * jr.nextFloat());
        }
        if (w > 0.005f) {
            ctx.draw(FxDraw.OPAQUE, (pose, vc) -> {
                for (int i = 0; i < n; i++) {
                    Vec3 l0 = spine[i].subtract(perp.scale(w * env[i])), r0 = spine[i].add(perp.scale(w * env[i]));
                    Vec3 l1 = spine[i + 1].subtract(perp.scale(w * env[i + 1])), r1 = spine[i + 1].add(perp.scale(w * env[i + 1]));
                    FxDraw.colorQuad(vc, pose, cam, l0, l1, r1, r0, 0xFF0A0012, 0xFF0A0012, 0xFF0A0012, 0xFF0A0012, FxDraw.FULL_BRIGHT, side);
                }
            });
        }
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            if (w > 0.005f) {
                for (int s = -1; s <= 1; s += 2) {
                    List<Vec3> edge = new ArrayList<>();
                    float[] wd = new float[n + 1], glow = new float[n + 1];
                    int[] c = new int[n + 1], cg = new int[n + 1];
                    for (int i = 0; i <= n; i++) {
                        edge.add(spine[i].add(perp.scale(s * w * env[i])).add(side.scale(0.02)));
                        wd[i] = 0.16f;
                        glow[i] = 0.9f;
                        c[i] = FxDraw.argb(1, 0xF0D0FF);
                        cg[i] = FxDraw.argb(0.4f, 0xBF5AF2);
                    }
                    FxDraw.path(vc, pose, cam, edge, glow, cg);
                    FxDraw.path(vc, pose, cam, edge, wd, c);
                }
                FxDraw.dot(vc, pose, cam, k, len * 0.6f, FxDraw.argb(0.18f, 0xBF5AF2), ctx.basis());
            }
            if (t >= hit + 12 && t < hit + 18) {
                float f = 1 - (t - hit - 12) / 6f;
                FxDraw.line(vc, pose, cam, spine[0], spine[n], 0.25f, FxDraw.argb(f, 0xFFFFFF), FxDraw.argb(f, 0xFFFFFF));
                FxDraw.ring(vc, pose, cam, k, new Vector3f((float) side.x, 0, (float) side.z), 0.3f + 2.5f * (1 - f), 0.15f, FxDraw.argb(0.8f * f, 0xE0A8FF), 40);
            }
            // wisps streaming off the body into the crack
            if (t >= 10 && t < hit) {
                Vec3 from = targetCenter(ctx.level(), ctx.partial());
                for (int i = 0; i < 3; i++) {
                    List<Vec3> pts = new ArrayList<>();
                    float[] wd = new float[9];
                    int[] c = new int[9];
                    for (int j = 0; j <= 8; j++) {
                        float s = j / 8f;
                        Vec3 p = from.add(k.subtract(from).scale(s)).add(perp.scale(Math.sin(s * Math.PI) * (i - 1) * 0.9)).add(0, Math.sin(s * 6 + t * 0.4 + i) * 0.2, 0);
                        pts.add(p);
                        wd[j] = 0.35f * (1 - s * 0.6f);
                        c[j] = FxDraw.argb(0.25f * (float) Math.sin(s * Math.PI), 0xBF5AF2);
                    }
                    FxDraw.path(vc, pose, cam, pts, wd, c);
                }
            }
            for (Spark m : MOTES) {
                float a = Math.min(1, m.life / 6f);
                FxDraw.dot(vc, pose, cam, m.pos, m.width * 2.6f, FxDraw.argb(0.7f * a, m.color), ctx.basis());
            }
        });
        // the crumbs of the body: little cubes of its own skin, sucked toward the crack
        int light = light(ctx.level(), center, 10);
        ctx.draw(pieceType, (pose, vc) -> {
            for (Spark m : MOTES) if (m.bit) {
                float s = m.width * 1.1f * Math.min(1, m.life / 6f);
                org.joml.Quaternionf q = new org.joml.Quaternionf().rotateXYZ(m.life * 0.3f, m.life * 0.2f, 0);
                FxDraw.box(vc, pose, cam, m.pos, q, s, s, s, m.u0, m.v0, m.u0 + 0.1f, m.v0 + 0.1f, 0xFFD8B8F0, light);
            }
        });
    }

    // ---------------------------------------------------------------- drawing

    public static void submit(Fx.Ctx ctx) {
        if (!active) return;
        float t = time();
        switch (round) {
            case RED -> drawPhoenix(ctx, t);
            case ORANGE -> drawRocket(ctx, t);
            case YELLOW -> drawSphere(ctx, t);
            case GREEN -> drawRoots(ctx, t);
            case BLUE -> drawCrystal(ctx, t);
            case INDIGO -> drawOrbit(ctx, t);
            case VIOLET -> drawCrack(ctx, t);
        }
        Vec3 cam = ctx.cam();
        float pt = ctx.partial();
        if (!PIECES.isEmpty()) {
            int light = light(ctx.level(), ground.add(0, 1, 0), 8);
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
            int light = light(ctx.level(), ground.add(0, 1, 0), 8);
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

    // ---------------------------------------------------------------- the body (render event)

    private static boolean isTarget(LivingEntityRenderState st) {
        if (!active || age >= gone || hiddenType == null || st.entityType != hiddenType) return false;
        ClientLevel level = Minecraft.getInstance().level;
        Entity e = level != null ? target(level) : null;
        if (e == null) return false;
        Vec3 p = e.getPosition(st.partialTick);
        return Math.abs(st.x - p.x) < 0.3 && Math.abs(st.z - p.z) < 0.3 && Math.abs(st.y - p.y) < 0.5;
    }

    /** Before the target is drawn: blacken it, squash it, stretch it, topple it... (pops in {@link #postRender}). */
    public static void preRender(LivingEntityRenderState st, PoseStack ps) {
        if (!isTarget(st)) return;
        float t = time();
        st.hasRedOverlay = false;
        float h = st.boundingBoxHeight, w = st.boundingBoxWidth;
        ps.pushPose();
        pushed = st;
        switch (round) {
            case RED -> {
                if (t >= hit) {
                    st.lightCoords = LightCoordsUtil.pack(0, 0);
                    float c = crumble(t);
                    ps.scale(1 + 0.25f * (1 - c), c, 1 + 0.25f * (1 - c));
                }
            }
            case YELLOW -> {
                if (xray(t)) st.lightCoords = LightCoordsUtil.pack(0, 0);
                if (t > 22) ps.translate((RNG.nextFloat() - 0.5f) * 0.06f, 0, (RNG.nextFloat() - 0.5f) * 0.06f);
            }
            case GREEN -> {
                float sq = ease((t - 12) / 10f);
                float crunch = (float) Math.sin(t * 2.3) * 0.06f * sq;
                ps.scale(1 + 0.15f * sq + crunch, 1 - 0.42f * sq - crunch, 1 + 0.15f * sq + crunch);
                ps.mulPose(com.mojang.math.Axis.ZP.rotationDegrees((float) Math.sin(t * 1.7) * 7 * sq));
                ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees((float) Math.cos(t * 1.3) * 5 * sq));
            }
            case BLUE -> {
                if (t >= hit) {
                    Vec3 pivot = perp.scale(w / 2);
                    ps.translate(pivot.x, 0, pivot.z);
                    ps.mulPose(toppleRot(t));
                    ps.translate(-pivot.x, 0, -pivot.z);
                }
            }
            case INDIGO -> {
                float k = ease((t - 18) / (hit - 18f));
                if (k > 0) {
                    Vec3 to = orbitPoint().subtract(st.x, st.y + h / 2, st.z);
                    org.joml.Quaternionf q = new org.joml.Quaternionf().rotationTo(0, 1, 0, (float) to.x, (float) to.y, (float) to.z);
                    org.joml.Quaternionf turn = new org.joml.Quaternionf().slerp(q, Math.min(1, k * 2));
                    // the tail stays put, the head is pulled into the point: a long thin thread
                    float reach = (float) to.length() + h * 0.2f;
                    float stretch = Mth.clamp(1 + k * (reach + h / 2 - h) / h, 1, 3.2f);
                    ps.translate(0, h / 2, 0);
                    ps.mulPose(turn);
                    ps.translate(0, -h / 2, 0);
                    ps.scale(1 - 0.8f * k, stretch, 1 - 0.8f * k);
                }
            }
            default -> {}
        }
    }

    public static void postRender(LivingEntityRenderState st, PoseStack ps) {
        if (pushed == st) {
            ps.popPose();
            pushed = null;
        }
    }

    // ---------------------------------------------------------------- title

    /** "&lt;COLOUR&gt; COMPLETO" in the round's colour, low in the frame, from just before the strike. */
    public static void drawTitle(GuiGraphicsExtractor g, Font font) {
        if (!active) return;
        float t = time();
        float in0 = hit - 3, out0 = END - 12;
        if (t < in0 || t > out0 + 8) return;
        String text = Component.translatable("title.rainbowgun.mono." + round.name().toLowerCase(Locale.ROOT)).getString().toUpperCase(Locale.ROOT);
        int w = g.guiWidth(), h = g.guiHeight();
        float out = clamp01((t - out0) / 8f);
        float scale = Mth.clamp(w / 170f, 1.8f, 3.5f);
        int cy = (int) (h * 0.72f);
        float bandA = clamp01((t - in0) / 5f) * (1 - out);
        int bandH = (int) (font.lineHeight * scale * 2.2f);
        for (int s = 0; s < 48; s++) {
            int x0 = w * s / 48, x1 = w * (s + 1) / 48;
            float e = 1 - Math.abs((s + 0.5f) / 24f - 1);
            int a = (int) (bandA * 140 * Math.pow(e, 0.7));
            if (a > 0) g.fillGradient(x0, cy - bandH / 2, x1, cy + bandH / 2, a / 3 << 24, a << 24);
        }
        int rgb = round.color;
        float spacing = 1.4f, total = -spacing;
        for (int i = 0; i < text.length(); i++) total += font.width(String.valueOf(text.charAt(i))) + spacing;
        float x = w / 2f - total * scale / 2f;
        for (int i = 0; i < text.length(); i++) {
            String cs = String.valueOf(text.charAt(i));
            float k = clamp01((t - in0 - i * 0.6f) / 5f);
            if (k > 0 && !cs.isBlank()) {
                float alpha = Math.min(1, k * 2) * (1 - out);
                float y = cy - font.lineHeight * scale / 2f - (1 - backOut(k)) * 18 - out * 10;
                Matrix3x2fStack pose = g.pose();
                pose.pushMatrix();
                pose.translate(x, y);
                pose.scale(scale, scale);
                int glow = ARGB.color((int) (alpha * 90), FxDraw.lerpRgb(rgb, 0xFFFFFF, 0.3f));
                g.text(font, cs, -1, 0, glow, false);
                g.text(font, cs, 1, 0, glow, false);
                g.text(font, cs, 0, -1, glow, false);
                g.text(font, cs, 0, 1, glow, false);
                g.text(font, cs, 0, 0, ARGB.color((int) (alpha * 255), FxDraw.lerpRgb(rgb, 0xFFFFFF, 0.15f + 0.3f * (1 - k))), true);
                pose.popMatrix();
            }
            x += (font.width(cs) + spacing) * scale;
        }
        float lk = ease(clamp01((t - in0 - 4) / 10f)) * (1 - out);
        int half = (int) (total * scale * 0.5f * lk);
        int ly = cy + (int) (font.lineHeight * scale * 0.72f);
        if (half > 2) g.fill(w / 2 - half, ly, w / 2 + half, ly + 2, ARGB.color((int) (230 * (1 - out)), rgb));
    }

    // ---------------------------------------------------------------- camera

    private static Vec3 rotY(Vec3 v, double a) {
        double c = Math.cos(a), s = Math.sin(a);
        return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
    }

    /** What the shot looks at, and from how far / how high. */
    private static Vec3[] framing(float t, ClientLevel level, float partial) {
        Vec3 c = t < hit ? targetCenter(level, partial) : lastCenter;
        double dist = 7.5, up = 1.6;
        Vec3 focus = c;
        switch (round) {
            case RED -> {
                Vec3 ph = t < hit ? phoenixAt(t) : center;
                focus = c.add(ph.subtract(c).scale(0.45 * (1 - clamp01((t - hit + 4) / 10f))));
                dist = 10;
                up = 1.0;
            }
            case ORANGE -> {
                focus = t < hit ? c : burst.add(0, -(t - hit) * 0.05, 0);
                dist = Mth.lerp(ease((t - 6) / 24f), 7.5, 14);
                up = 0.8;
            }
            case YELLOW -> dist = 7;
            case GREEN -> {
                focus = ground.add(0, Math.max(0.3, height * 0.45 - sink(t) * 0.5), 0);
                dist = 6.5;
                up = 3.4;
            }
            case BLUE -> dist = 6.5;
            case INDIGO -> {
                focus = orbitPoint();
                dist = 6.2;
                up = 1.6;
            }
            case VIOLET -> {
                focus = c.add(crackCenter()).scale(0.5);
                dist = 7.5;
            }
        }
        return new Vec3[]{focus, new Vec3(dist, up, 0)};
    }

    public static FinaleCinematic.@Nullable Shot camera(Vec3 playerEye, float playerYaw, float playerPitch) {
        if (!directing()) return null;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        Entity viewer = mc.player;
        if (level == null || viewer == null) return null;
        float t = time();
        float w = Math.min(ease(t / 10f), 1 - ease((t - (END - 14)) / 14f));
        if (w <= 0) return null;
        float partial = mc.isPaused() ? 0 : mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3[] fr = framing(t, level, partial);
        Vec3 focus = fr[0];
        Vec3 dir = rotY(side, Math.toRadians(35 + 18 * ease(t / (float) END)));
        Vec3 want = ground.add(dir.scale(fr[1].x)).add(0, fr[1].y, 0);
        Vec3 from = ground.add(0, 1.5, 0);
        HitResult hitR = level.clip(new ClipContext(from, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer));
        if (hitR.getType() != HitResult.Type.MISS) want = hitR.getLocation().add(from.subtract(want).normalize().scale(0.4));

        Random r = new Random((long) (t * 3));
        float s = shake * 0.4f;
        want = want.add((r.nextFloat() - 0.5) * s, (r.nextFloat() - 0.5) * s, (r.nextFloat() - 0.5) * s);
        Vec3 d = focus.subtract(want);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        pitch = Mth.clamp(pitch, -80, 80);
        yaw += (r.nextFloat() - 0.5f) * shake * 3;
        pitch += (r.nextFloat() - 0.5f) * shake * 3;

        // blend around the target, never straight through it
        double pa = Math.atan2(playerEye.z - ground.z, playerEye.x - ground.x);
        double pr = Math.max(Math.hypot(playerEye.x - ground.x, playerEye.z - ground.z), 2.5);
        double wa = Math.atan2(want.z - ground.z, want.x - ground.x);
        double wr = Math.hypot(want.x - ground.x, want.z - ground.z);
        double da = Mth.wrapDegrees(Math.toDegrees(wa - pa));
        double ba = pa + Math.toRadians(da) * w;
        double br = Mth.lerp(w, pr, wr);
        Vec3 pos = w >= 1 ? want : new Vec3(ground.x + Math.cos(ba) * br, Mth.lerp(w, playerEye.y, want.y), ground.z + Math.sin(ba) * br);
        return new FinaleCinematic.Shot(pos, playerYaw + Mth.wrapDegrees(yaw - playerYaw) * w, Mth.lerp(w, playerPitch, pitch), 0);
    }

    // ---------------------------------------------------------------- helpers

    private static int light(ClientLevel level, Vec3 p, int minBlock) {
        int l = LightCoordsUtil.getLightCoords(level, BlockPos.containing(p));
        return LightCoordsUtil.pack(Math.max(minBlock, LightCoordsUtil.block(l)), LightCoordsUtil.sky(l));
    }

    private static float ease(float k) {
        k = Mth.clamp(k, 0, 1);
        return k < 0.5f ? 4 * k * k * k : 1 - (float) Math.pow(-2 * k + 2, 3) / 2;
    }

    private static float easeOut(float k) {
        k = Mth.clamp(k, 0, 1);
        return 1 - (1 - k) * (1 - k) * (1 - k);
    }

    private static float smooth(float k) {
        k = Mth.clamp(k, 0, 1);
        return k * k * (3 - 2 * k);
    }

    private static float backOut(float k) {
        k = Mth.clamp(k, 0, 1) - 1;
        return 1 + k * k * (2.7f * k + 1.7f);
    }

    private static float clamp01(float k) {
        return Mth.clamp(k, 0, 1);
    }
}

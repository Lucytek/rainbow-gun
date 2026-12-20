package com.rainbowgun.client.finale;

import com.rainbowgun.Round;
import com.rainbowgun.client.EntitySkins;
import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.client.fx.FxManager;
import com.rainbowgun.effect.FinaleTimeline;
import com.rainbowgun.net.FinaleImpactPayload;
import com.rainbowgun.net.FinalePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Random;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.finale.FinaleScene.*;

/**
 * Client side of "Prisma completo". Timeline in ticks (impact at {@link FinaleTimeline#FINALE_IMPACT}):
 * <ul>
 * <li>0-12: storm clouds roll in over the whole sky, it goes dark, lightning flickers inside them</li>
 * <li>12-28: right above the target the clouds tear open; golden light pours through, a choir sings</li>
 * <li>16-30: a solid seven-band rainbow beam comes down out of the hole</li>
 * <li>30-54: it slows almost to a stop while the title shows</li>
 * <li>54-76: it dives onto the target</li>
 * <li>76: impact - flash, shards, the target shatters; a wave runs out over the ground: it shakes, clods of
 * earth jump, and real flowers grow behind it in a rainbow wheel; petals rain down; the clouds clear away</li>
 * </ul>
 * The camera stays low by the target, looking up.
 */
public final class FinaleCinematic {
    private FinaleCinematic() {}

    public static void start(FinalePayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        active = true;
        age = 0;
        impactAge = -1;
        targetId = p.entityId();
        director = p.shooterId() == mc.player.getId();
        center = p.center();
        groundY = center.y - p.height() / 2;
        ground = new Vec3(center.x, groundY, center.z);
        Vec3 toPlayer = mc.player.position().subtract(ground).multiply(1, 0, 1);
        if (toPlayer.lengthSqr() < 1e-4) toPlayer = mc.player.getViewVector(1).scale(-1).multiply(1, 0, 1);
        side = toPlayer.normalize();
        Random r = new Random();
        flashSeed = r.nextLong();

        // the storm: two layers of big blocky cloud puffs covering the sky all around
        PUFFS.clear();
        for (int layer = 0; layer < 2; layer++) {
            double step = layer == 0 ? 6.5 : 8.5, reach = layer == 0 ? 80 : 70;
            for (double gx = -reach; gx <= reach; gx += step)
                for (double gz = -reach; gz <= reach; gz += step) {
                    double x = gx + (r.nextDouble() - 0.5) * step * 0.8, z = gz + (r.nextDouble() - 0.5) * step * 0.8;
                    double d = Math.sqrt(x * x + z * z);
                    if (d > reach) continue;
                    Puff pf = new Puff();
                    pf.x = x;
                    pf.z = z;
                    pf.y = CLOUD_Y + (layer == 0 ? 0 : 3.2) + r.nextDouble() * 2;
                    pf.d0 = d;
                    pf.ang = Math.atan2(z, x);
                    pf.hx = (float) (step * (0.55 + r.nextDouble() * 0.35));
                    pf.hz = (float) (step * (0.55 + r.nextDouble() * 0.35));
                    pf.hy = 1.2f + r.nextFloat() * 1.6f;
                    pf.shade = 0.82f + r.nextFloat() * 0.3f;
                    pf.delay = (float) ((reach - d) / reach * 9 + r.nextDouble() * 2);
                    PUFFS.add(pf);
                }
        }
        RAYS.clear();
        for (int i = 0; i < 18; i++) {
            Ray ray = new Ray();
            ray.angle = Math.PI * 2 * i / 18 + r.nextDouble() * 0.3;
            ray.groundR = 3 + r.nextDouble() * 9;
            ray.phase = r.nextDouble() * 10;
            ray.width = 1.6f + r.nextFloat() * 2.6f;
            ray.alpha = 0.07f + r.nextFloat() * 0.07f;
            RAYS.add(ray);
        }
        SHARDS.clear();
        GLITTER.clear();
        PETALS.clear();
        PIECES.clear();
        SPROUTS.clear();
        DUST.clear();
        hiddenType = null;
        shake = 0;
    }

    public static void impact(FinaleImpactPayload p) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        if (!active) {
            active = true;
            age = IMPACT;
            center = p.center();
            groundY = center.y - 1;
            ground = new Vec3(center.x, groundY, center.z);
        }
        impactAge = age;
        shake = 1.2f;
        Vec3 c = p.center();
        Random r = new Random();
        Entity e = level.getEntity(p.entityId());
        float w = 0.6f, h = 1.8f;
        pieceType = FxDraw.SOFT;
        if (e != null) {
            w = e.getBbWidth();
            h = e.getBbHeight();
            hiddenType = e.getType();
            hiddenAt = e.position();
            Identifier tex = EntitySkins.textureOf(e);
            if (tex != null) pieceType = PIECE_TYPES.computeIfAbsent(tex, RenderTypes::entityCutout);
        } else {
            hiddenAt = ground;
        }
        FxManager.endAll(p.entityId());

        // coloured shards bursting out of the body like a star
        for (int i = 0; i < 900; i++) {
            Shard s = new Shard();
            Vec3 d = new Vec3(r.nextGaussian(), r.nextGaussian() * 0.8 + 0.35, r.nextGaussian()).normalize();
            s.pos = c.add(d.scale(0.2));
            s.vel = d.scale(0.35 + r.nextDouble() * r.nextDouble() * 1.6);
            s.max = s.life = 22 + r.nextInt(40);
            s.color = i % 9 == 0 ? 0xFFFFFF : Round.of(r.nextInt(7)).color;
            s.width = 0.05f + r.nextFloat() * 0.08f;
            SHARDS.add(s);
        }
        for (int i = 0; i < 160; i++) {
            Petal pt = new Petal();
            Vec3 d = new Vec3(r.nextGaussian(), Math.abs(r.nextGaussian()) + 0.6, r.nextGaussian()).normalize();
            pt.pos = c.add(d.scale(0.3));
            pt.vel = d.scale(0.25 + r.nextDouble() * 0.55);
            // they dissolve in flight in about a second
            pt.max = pt.life = 16 + r.nextInt(10);
            pt.color = Round.of(i % 7).color;
            pt.size = 0.08f + r.nextFloat() * 0.07f;
            pt.rot = r.nextFloat() * 6;
            pt.spin = (r.nextFloat() - 0.5f) * 0.4f;
            PETALS.add(pt);
        }
        // where the real flowers will grow (the server plants them as the wave passes)
        List<BlockPos> flowers = p.flowers();
        for (BlockPos b : flowers) {
            Sprout sp = new Sprout();
            sp.pos = new Vec3(b.getX() + 0.5, b.getY() + 0.05, b.getZ() + 0.5);
            double dx = sp.pos.x - hiddenAt.x, dz = sp.pos.z - hiddenAt.z;
            sp.tick = FinaleTimeline.flowerTick(Math.sqrt(dx * dx + dz * dz));
            int slice = Math.floorMod((int) Math.floor((Math.atan2(dz, dx) + Math.PI) / (Math.PI * 2) * 7), 7);
            sp.color = Round.of(slice).color;
            SPROUTS.add(sp);
        }
        // the target shatters; its pieces fly out to where flowers will grow
        int n = Math.min(32, Math.max(flowers.size(), 20));
        for (int i = 0; i < n; i++) {
            Piece pc = new Piece();
            pc.from = new Vec3(hiddenAt.x + (r.nextDouble() - 0.5) * w * 0.8, hiddenAt.y + r.nextDouble() * h, hiddenAt.z + (r.nextDouble() - 0.5) * w * 0.8);
            if (!SPROUTS.isEmpty()) {
                Sprout sp = SPROUTS.get(i * SPROUTS.size() / n);
                pc.to = sp.pos.add(0, 0.07, 0);
                pc.land = sp.tick;
                pc.color = sp.color;
            } else {
                double a = r.nextDouble() * Math.PI * 2, d = 2 + r.nextDouble() * 5;
                pc.to = new Vec3(hiddenAt.x + Math.cos(a) * d, groundY + 0.1, hiddenAt.z + Math.sin(a) * d);
                pc.land = FinaleTimeline.flowerTick(d);
                pc.color = Round.of(i % 7).color;
            }
            pc.land = Math.max(pc.land, 8);
            pc.size = (float) Math.max(0.08, Math.min(0.24, (w + h) * 0.07)) * (0.7f + r.nextFloat() * 0.6f);
            pc.du = 0.12f + r.nextFloat() * 0.1f;
            pc.dv = pc.du;
            pc.u0 = r.nextFloat() * (1 - pc.du);
            pc.v0 = r.nextFloat() * (1 - pc.dv) * 0.6f;
            pc.spinX = (r.nextFloat() - 0.5f) * 0.9f;
            pc.spinY = (r.nextFloat() - 0.5f) * 0.9f;
            PIECES.add(pc);
        }
    }

    public static void tick() {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            active = false;
            return;
        }
        age++;
        shake *= 0.9f;
        if (age > 56 && impactAge < 0) shake = Math.max(shake, Math.min(1, (age - 56) / (float) (IMPACT - 56)) * 0.35f);
        if (impactAge >= 0 && age - impactAge < 26) shake = Math.max(shake, 0.35f * (1 - (age - impactAge) / 26f));
        if (lightning(age) > 0.5f) shake = Math.max(shake, 0.12f);

        // a few sparkles shed by the descending beam
        if (age >= 16 && impactAge < 0) {
            Vec3 head = head(age);
            for (int i = 0; i < 3; i++) {
                Shard m = new Shard();
                m.pos = head.add(RNG.nextGaussian() * 2, RNG.nextDouble() * 3, RNG.nextGaussian() * 2);
                m.vel = new Vec3(RNG.nextGaussian() * 0.03, -0.03 - RNG.nextDouble() * 0.03, RNG.nextGaussian() * 0.03);
                m.max = m.life = 30 + RNG.nextInt(20);
                m.width = 0.08f + RNG.nextFloat() * 0.08f;
                m.color = RNG.nextInt(3) == 0 ? 0xFFFFFF : Round.of(RNG.nextInt(7)).color;
                GLITTER.add(m);
            }
        }
        for (Shard m : GLITTER) {
            m.vel = m.vel.scale(0.96);
            m.pos = m.pos.add(m.vel);
            m.life--;
        }
        GLITTER.removeIf(m -> m.life <= 0);
        for (Shard d : DUST) {
            d.vel = d.vel.scale(0.92);
            d.pos = d.pos.add(d.vel);
            d.width += 0.04f;
            d.life--;
        }
        DUST.removeIf(d -> d.life <= 0);
        for (Shard s : SHARDS) {
            s.vel = s.vel.scale(0.9).add(0, -0.01, 0);
            s.pos = s.pos.add(s.vel);
            double floor = surface(level, s.pos) + 0.02;
            if (s.pos.y < floor) {
                s.pos = new Vec3(s.pos.x, floor, s.pos.z);
                s.vel = s.vel.multiply(0.6, 0, 0.6);
            }
            s.life--;
        }
        SHARDS.removeIf(s -> s.life <= 0);
        for (Petal p : PETALS) {
            if (!p.landed) {
                p.vel = p.vel.scale(0.94).add(Math.sin(p.life * 0.2 + p.rot) * 0.004, -0.012, Math.cos(p.life * 0.17 + p.rot) * 0.004);
                p.pos = p.pos.add(p.vel);
                p.rot += p.spin;
                double floor = surface(level, p.pos) + 0.04;
                if (p.pos.y < floor) {
                    p.pos = new Vec3(p.pos.x, floor, p.pos.z);
                    p.vel = Vec3.ZERO;
                    p.landed = true;
                }
            }
            p.life--;
        }
        PETALS.removeIf(p -> p.life <= 0);
        if (age > Math.max(END, SKY_END) && SHARDS.isEmpty() && PETALS.isEmpty()) active = false;
    }

    /** Top of the ground under a point (blocks, not flowers or grass). */
    private static double surface(ClientLevel level, Vec3 p) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(p.x), Mth.floor(p.z));
        return Math.abs(y - groundY) < 6 ? y : groundY;
    }

    public static boolean active() {
        return active;
    }

    public static int age() {
        return age;
    }

    /** White flash right at the impact. */
    public static float flashAlpha() {
        if (!active || impactAge < 0) return 0;
        float t = time() - impactAge;
        return t < 0 || t > 14 ? 0 : (float) Math.pow(1 - t / 14f, 1.8) * 0.75f;
    }

    /** Cinema bars, 0 = hidden, 1 = fully in. Only for the shooter, whose camera is taken over. */
    public static float letterbox() {
        if (!active || !director) return 0;
        float t = time();
        return Math.min(ease(t / 14f), 1 - ease((t - (END - 16)) / 16f));
    }

    public static boolean directing() {
        return active && director && age < END;
    }

    public static float shake() {
        return shake;
    }

    /** The dying target is hidden: it shattered into pieces. */
    public static boolean hides(EntityRenderState state) {
        if (impactAge < 0 || hiddenType == null || age - impactAge > 200) return false;
        if (state.entityType != hiddenType) return false;
        double dx = state.x - hiddenAt.x, dz = state.z - hiddenAt.z, dy = state.y - hiddenAt.y;
        return dx * dx + dz * dz < 2.5 && Math.abs(dy) < 3;
    }

    public static void submit(Fx.Ctx ctx) {
        if (!active) return;
        float t = time();
        StormClouds.draw(ctx, t);
        if (t >= 16 && (impactAge < 0 || t - impactAge < 20)) RainbowBeam.draw(ctx, t);
        FinaleImpact.drawDrift(ctx);
        if (impactAge >= 0) FinaleImpact.drawImpact(ctx, t - impactAge);
    }
}

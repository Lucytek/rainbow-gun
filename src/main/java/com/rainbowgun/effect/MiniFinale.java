package com.rainbowgun.effect;

import com.rainbowgun.PrismMarks;
import com.rainbowgun.RainbowGun;
import com.rainbowgun.Round;
import com.rainbowgun.Scheduler;
import com.rainbowgun.net.MiniFinalePayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import static com.rainbowgun.effect.EffectKit.*;
import static com.rainbowgun.effect.FinaleTimeline.*;
import static com.rainbowgun.effect.TargetState.state;

/** Server side of the one-colour mini finales: moves the target along the scene, then kills it. */
final class MiniFinale {
    private static final Identifier SHRINK = RainbowGun.id("mini_finale_shrink");

    private MiniFinale() {}

    static void start(ServerLevel level, ServerPlayer shooter, LivingEntity t, Round round) {
        TargetState s = state(t);
        if (s.finale || !t.isAlive()) return;
        s.finale = true;
        s.floating = false;
        s.rootedUntil = 0;
        s.icedUntil = 0;
        t.setData(RainbowGun.MARKS, PrismMarks.EMPTY);
        t.syncData(RainbowGun.MARKS);
        if (t instanceof Mob mob) mob.setNoAi(true);

        Vec3 from = t.position();
        HitResult floor = level.clip(new ClipContext(from.add(0, 0.5, 0), from.add(0, -24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, t));
        Vec3 base = floor.getType() == HitResult.Type.MISS ? from : floor.getLocation();
        float h = t.getBbHeight();
        Vec3 c = base.add(0, h / 2, 0);
        int hit = miniImpact(round), gone = miniGone(round);
        t.setInvulnerable(true);
        MiniFinalePayload payload = new MiniFinalePayload(t.getId(), shooter.getId(), round.ordinal(), c, h);
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(c) < 160 * 160) PacketDistributor.sendToPlayer(p, payload);

        var shrink = t.getAttribute(Attributes.SCALE);
        Scheduler.every(k -> {
            if (k >= gone || !t.isAlive()) return false;
            float f = Math.min(1, k / (float) hit);
            Vec3 at = base;
            double scale = 0;
            switch (round) {
                case ORANGE -> {
                    // a beat on the ground while the fuse fizzes, then up like a rocket
                    double up = k < 8 ? 0 : ROCKET_HEIGHT * Math.pow((k - 8) / (double) (hit - 8), 1.6);
                    at = base.add(0, up, 0);
                }
                case YELLOW -> {
                    double up = 2.2 * Math.min(1, k / 14.0);
                    double j = k > 14 ? 0.06 : 0;
                    at = base.add((level.getRandom().nextDouble() - 0.5) * j, up, (level.getRandom().nextDouble() - 0.5) * j);
                }
                case GREEN -> {
                    double down = k < 14 ? 0 : (h + 0.6) * Math.pow((k - 14) / (double) (hit - 14), 1.4);
                    at = base.add(0, -down, 0);
                }
                case INDIGO -> {
                    // spirals in around a point of light above the ground, ever tighter and faster
                    double lift = Math.min(1, k / 10.0);
                    double r = 2.4 * (1 - Math.pow(f, 1.3)) * lift;
                    double a = 9 * f * f + f * 3;
                    at = base.add(Math.cos(a) * r, (orbitHeight(h) - h / 2) * lift, Math.sin(a) * r);
                }
                case VIOLET -> {
                    at = base.add(0, 0.3 * Math.min(1, k / 10.0), 0);
                    scale = k < 10 ? 0 : -0.9 * Math.pow((k - 10) / (double) (hit - 10), 1.2);
                }
                default -> {}
            }
            t.setNoGravity(true);
            t.setDeltaMovement(Vec3.ZERO);
            t.setPos(at.x, at.y, at.z);
            if (round == Round.INDIGO) t.setYRot(t.getYRot() + 25);
            if (shrink != null && scale != 0) shrink.addOrReplacePermanentModifier(new AttributeModifier(
                    SHRINK, scale, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            t.hurtMarked = true;
            return true;
        });

        MiniFinaleSounds.schedule(level, c, round, hit);

        Scheduler.later(gone, () -> {
            Vec3 at = t.isAlive() ? center(t) : c;
            t.setInvulnerable(false);
            t.setInvisible(true);
            if (shrink != null) shrink.removeModifier(SHRINK);
            // the loot lands where it can be picked up: on the ground under it (the rocket's rains down)
            if (round != Round.ORANGE) t.setPos(base.x, base.y, base.z);
            t.setNoGravity(false);
            if (t.isAlive()) {
                t.setLastHurtByPlayer(shooter, 100);
                t.invulnerableTime = 0;
                t.hurtServer(level, level.damageSources().indirectMagic(shooter, shooter), Float.MAX_VALUE);
                if (t.isAlive()) t.kill(level);
            }
            RainbowGun.LOGGER.debug("Mini finale {} at {}", round, at);
            Scheduler.later(60, () -> TargetState.forget(t));
        });
    }
}

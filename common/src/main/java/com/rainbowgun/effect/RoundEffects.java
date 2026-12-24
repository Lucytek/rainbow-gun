package com.rainbowgun.effect;

import com.rainbowgun.RainbowGun;
import com.rainbowgun.Scheduler;
import com.rainbowgun.net.FxPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.rainbowgun.effect.EffectKit.*;
import static com.rainbowgun.effect.TargetState.state;

/** What each of the seven rounds does to its target. */
final class RoundEffects {
    private static final int FIRE_TICKS = 70, ROOT_TICKS = 90, ICE_TICKS = 110, LIFT_TICKS = 60, BOLT_TICKS = 70;

    private RoundEffects() {}

    /** @param sparing the hit is part of a chain: the burn must not kill before the finale */
    static void fireRound(ServerLevel level, LivingEntity t, boolean sparing) {
        // our own burn (no vanilla fire overlay): 1 damage every 20 ticks while the aura is drawn
        for (int s = 20; s <= FIRE_TICKS; s += 20) {
            Scheduler.later(s, () -> {
                if (t.isAlive() && !state(t).finale) {
                    if (sparing) hurtSparing(level, t, level.damageSources().onFire(), 1f);
                    else hurt(level, t, level.damageSources().onFire(), 1f);
                }
            });
        }
        send(level, center(t), FxPayload.at(FxPayload.FIRE, t.getId(), center(t), FIRE_TICKS));
        play(level, t.position(), SoundEvents.FIRECHARGE_USE, 0.9f, 0.8f);
        play(level, t.position(), SoundEvents.BLAZE_SHOOT, 0.6f, 0.7f);
    }

    static void blast(ServerLevel level, ServerPlayer shooter, LivingEntity t) {
        Vec3 c = center(t);
        send(level, c, FxPayload.at(FxPayload.BLAST, t.getId(), c, 0));
        play(level, c, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 1.3f);
        TargetState s = state(t);
        if (s.floating || s.rootedUntil > level.getGameTime()) return;
        Vec3 push = t.position().subtract(shooter.position()).multiply(1, 0, 1).normalize().scale(0.55);
        t.push(push.x, 0.18, push.z);
        t.hurtMarked = true;
    }

    static void bolt(ServerLevel level, LivingEntity t) {
        send(level, center(t), FxPayload.at(FxPayload.BOLT, t.getId(), t.position(), BOLT_TICKS));
        play(level, t.position(), RainbowGun.FX_ZAP.get(), 1.4f, 1f);
        play(level, t.position(), SoundEvents.LIGHTNING_BOLT_THUNDER, 0.6f, 1.6f);
        // disoriented, not stopped: it forgets its target and staggers around in random directions
        if (t instanceof net.minecraft.world.entity.player.Player) t.addEffect(new MobEffectInstance(MobEffects.NAUSEA, BOLT_TICKS + 60, 0));
        var rnd = level.getRandom();
        Scheduler.every(k -> {
            TargetState s = state(t);
            if (k > BOLT_TICKS || !t.isAlive() || s.finale) return false;
            if (t instanceof net.minecraft.world.entity.Mob mob) {
                mob.setTarget(null);
                if (k % 14 == 0) {
                    double a = rnd.nextDouble() * Math.PI * 2;
                    mob.getNavigation().moveTo(t.getX() + Math.cos(a) * 5, t.getY(), t.getZ() + Math.sin(a) * 5, 1.15);
                }
            }
            if (k % 9 == 0 && s.rootedUntil < level.getGameTime() && !s.floating && t.onGround()) {
                double a = rnd.nextDouble() * Math.PI * 2;
                t.push(Math.cos(a) * 0.32, 0.08, Math.sin(a) * 0.32);
                t.setYRot(t.getYRot() + (rnd.nextFloat() - 0.5f) * 140);
                t.setYHeadRot(t.getYRot());
                t.hurtMarked = true;
            }
            return true;
        });
    }

    static void roots(ServerLevel level, LivingEntity t) {
        TargetState s = state(t);
        s.rootedUntil = level.getGameTime() + ROOT_TICKS;
        t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ROOT_TICKS, 7));
        t.setDeltaMovement(Vec3.ZERO);
        t.hurtMarked = true;
        send(level, center(t), FxPayload.at(FxPayload.ROOTS, t.getId(), t.position(), ROOT_TICKS));
        play(level, t.position(), SoundEvents.ROOTED_DIRT_PLACE, 1.2f, 0.7f);
        play(level, t.position(), SoundEvents.BIG_DRIPLEAF_PLACE, 1f, 0.6f);
        Scheduler.later(8, () -> play(level, t.position(), SoundEvents.HANGING_ROOTS_PLACE, 1f, 0.8f));
    }

    static void ice(ServerLevel level, LivingEntity t) {
        TargetState s = state(t);
        long until = level.getGameTime() + ICE_TICKS;
        s.icedUntil = until;
        // frost on the legs: it keeps moving, but slowly
        t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ICE_TICKS, 2));
        send(level, center(t), FxPayload.at(FxPayload.ICE, t.getId(), t.position(), ICE_TICKS));
        play(level, t.position(), SoundEvents.GLASS_PLACE, 1f, 0.6f);
        play(level, t.position(), SoundEvents.POWDER_SNOW_PLACE, 1f, 0.8f);
        play(level, t.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 1.6f);
        Scheduler.later(ICE_TICKS, () -> {
            if (s.icedUntil != until || !t.isAlive()) return;
            s.icedUntil = 0;
            send(level, center(t), FxPayload.at(FxPayload.ICE_SHATTER, t.getId(), center(t), 0));
            play(level, t.position(), SoundEvents.GLASS_BREAK, 1.2f, 0.9f);
        });
    }

    static void lift(ServerLevel level, LivingEntity t) {
        TargetState s = state(t);
        if (s.rootedUntil > level.getGameTime()) {
            s.rootedUntil = 0;
            t.removeEffect(MobEffects.SLOWNESS);
            send(level, center(t), FxPayload.at(FxPayload.ROOTS_BREAK, t.getId(), t.position(), 0));
            play(level, t.position(), SoundEvents.ROOTED_DIRT_BREAK, 1.2f, 0.8f);
        }
        if (s.floating) return;
        s.floating = true;
        double baseY = t.getY();
        t.setNoGravity(true);
        send(level, center(t), FxPayload.at(FxPayload.LIFT, t.getId(), t.position(), LIFT_TICKS));
        play(level, t.position(), SoundEvents.BEACON_ACTIVATE, 0.9f, 1.4f);
        play(level, t.position(), SoundEvents.ENDER_EYE_DEATH, 0.8f, 0.6f);
        Scheduler.every(k -> {
            if (s.finale) return false;
            if (!t.isAlive() || k > LIFT_TICKS || !s.floating) {
                t.setNoGravity(false);
                s.floating = false;
                if (t.isAlive()) send(level, center(t), FxPayload.at(FxPayload.LIFT_END, t.getId(), center(t), 0));
                return false;
            }
            double ease = 1 - Math.pow(1 - Math.min(1, k / 16.0), 3);
            double targetY = baseY + 1.3 * ease + (k > 16 ? Math.sin(k * 0.25) * 0.1 : 0);
            // a short float, drifting and spinning: not a sitting duck
            double drift = Math.sin(k * 0.11 + baseY) * 0.06;
            t.setDeltaMovement(drift, (targetY - t.getY()) * 0.6, Math.cos(k * 0.09) * 0.06);
            t.setYRot(t.getYRot() + 6);
            t.hurtMarked = true;
            return true;
        });
    }
}

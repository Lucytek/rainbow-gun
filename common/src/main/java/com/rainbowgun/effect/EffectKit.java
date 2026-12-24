package com.rainbowgun.effect;

import com.rainbowgun.platform.Platform;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Small helpers shared by the effects: send visuals to nearby players, play sounds. */
final class EffectKit {
    private static final double FX_RADIUS = 96;

    private EffectKit() {}

    static Vec3 center(LivingEntity t) {
        return t.getBoundingBox().getCenter();
    }

    static void send(ServerLevel level, Vec3 at, CustomPacketPayload payload) {
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(at) < FX_RADIUS * FX_RADIUS) Platform.INSTANCE.send(p, payload);
    }

    static void hurt(ServerLevel level, LivingEntity t, DamageSource source, float amount) {
        t.invulnerableTime = 0;
        t.hurtServer(level, source, amount);
    }

    /** Hurts without killing: the target keeps at least half a heart, so its finale can still play. */
    static void hurtSparing(ServerLevel level, LivingEntity t, DamageSource source, float amount) {
        // never quite zero: the hit must still be felt (red flash, sound)
        hurt(level, t, source, Math.max(0.001f, Math.min(amount, t.getHealth() - 1)));
    }

    static void play(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }
}

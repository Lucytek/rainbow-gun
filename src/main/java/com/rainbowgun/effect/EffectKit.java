package com.rainbowgun.effect;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Small helpers shared by the effects: send visuals to nearby players, play sounds. */
final class EffectKit {
    private static final double FX_RADIUS = 96;

    private EffectKit() {}

    static Vec3 center(LivingEntity t) {
        return t.getBoundingBox().getCenter();
    }

    static void send(ServerLevel level, Vec3 at, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, FX_RADIUS, payload);
    }

    static void play(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }
}

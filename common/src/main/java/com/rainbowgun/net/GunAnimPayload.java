package com.rainbowgun.net;

import com.rainbowgun.RainbowGun;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server -> clients: an entity holding the gun starts an animation.
 * {@code param}: FIRE = {@link #fireParam chamber + colour}, RELOAD = {@link #reloadParam chambers refilled + old
 * cylinder position}, INSPECT = cylinder position.
 */
public record GunAnimPayload(int entityId, int action, int param) implements CustomPacketPayload {
    public static final int FIRE = 0, RELOAD = 1, INSPECT = 2;

    public static int fireParam(int chamber, int colour) {
        return chamber | colour << 4;
    }

    public static int fireChamber(int param) {
        return param & 15;
    }

    public static int fireColour(int param) {
        return param >> 4 & 15;
    }

    /** {@code mask}: bit j set = chamber j gets a new round; {@code spentMask}: chambers that held a casing. */
    public static int reloadParam(int mask, int spentMask, int oldShots) {
        return mask | spentMask << 7 | oldShots << 14;
    }

    public static int reloadMask(int param) {
        return param & 127;
    }

    public static int reloadSpentMask(int param) {
        return param >> 7 & 127;
    }

    public static int reloadCount(int param) {
        return Integer.bitCount(param & 127);
    }

    public static int reloadOldShots(int param) {
        return param >> 14 & 15;
    }

    public static final Type<GunAnimPayload> TYPE = new Type<>(RainbowGun.id("gun_anim"));
    public static final StreamCodec<ByteBuf, GunAnimPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GunAnimPayload::entityId,
            ByteBufCodecs.VAR_INT, GunAnimPayload::action,
            ByteBufCodecs.VAR_INT, GunAnimPayload::param,
            GunAnimPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

package com.rainbowgun.net;

import com.rainbowgun.RainbowGun;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server -> client: start the "Prisma completo" cinematic around a target.
 * The shooter's client also gets the orbiting camera; everyone near sees the sky and the rainbow.
 */
public record FinalePayload(int entityId, int shooterId, Vec3 center, float height) implements CustomPacketPayload {
    public static final Type<FinalePayload> TYPE = new Type<>(RainbowGun.id("finale"));
    public static final StreamCodec<ByteBuf, FinalePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FinalePayload::entityId,
            ByteBufCodecs.VAR_INT, FinalePayload::shooterId,
            Vec3.STREAM_CODEC, FinalePayload::center,
            ByteBufCodecs.FLOAT, FinalePayload::height,
            FinalePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

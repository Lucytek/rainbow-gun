package com.rainbowgun.net;

import com.rainbowgun.RainbowGun;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server -> client: 7 hits in a row of one colour on the same target. The client plays that colour's
 * mini cinematic (see {@code client.mini.MiniCinematic}); the timeline is shared through
 * {@link com.rainbowgun.effect.FinaleTimeline#miniImpact}.
 */
public record MiniFinalePayload(int entityId, int shooterId, int round, Vec3 center, float height) implements CustomPacketPayload {
    public static final Type<MiniFinalePayload> TYPE = new Type<>(RainbowGun.id("mini_finale"));
    public static final StreamCodec<ByteBuf, MiniFinalePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MiniFinalePayload::entityId,
            ByteBufCodecs.VAR_INT, MiniFinalePayload::shooterId,
            ByteBufCodecs.VAR_INT, MiniFinalePayload::round,
            Vec3.STREAM_CODEC, MiniFinalePayload::center,
            ByteBufCodecs.FLOAT, MiniFinalePayload::height,
            MiniFinalePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

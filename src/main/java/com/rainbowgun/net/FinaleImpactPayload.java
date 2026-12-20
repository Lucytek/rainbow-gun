package com.rainbowgun.net;

import com.rainbowgun.RainbowGun;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Server -> client: the rainbow hit. The target shatters; each piece flies to one of
 * {@code flowers} and the server plants a flower there when it lands
 * (see {@link com.rainbowgun.effect.FinaleTimeline#flowerTick(double)}).
 */
public record FinaleImpactPayload(int entityId, Vec3 center, List<BlockPos> flowers) implements CustomPacketPayload {
    public static final Type<FinaleImpactPayload> TYPE = new Type<>(RainbowGun.id("finale_impact"));
    public static final StreamCodec<ByteBuf, FinaleImpactPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FinaleImpactPayload::entityId,
            Vec3.STREAM_CODEC, FinaleImpactPayload::center,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), FinaleImpactPayload::flowers,
            FinaleImpactPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

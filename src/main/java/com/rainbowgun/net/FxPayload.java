package com.rainbowgun.net;

import com.rainbowgun.RainbowGun;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server -> clients: start one of the hand-made visual effects. The client draws all of them
 * itself (no vanilla particles): tracers, blast, lightning, roots, ice, gravity field, void.
 */
public record FxPayload(int kind, int entityId, Vec3 a, Vec3 b, int data) implements CustomPacketPayload {
    /** a = muzzle, b = impact, data = round ordinal, entityId = shooter (or -1). */
    public static final int SHOT = 0;
    public static final int FIRE = 1, BLAST = 2, BOLT = 3, ROOTS = 4, ICE = 5, LIFT = 6, VOID = 7;
    /** Effect ended early or normally: roots snap, ice shatters, gravity field fades. */
    public static final int ROOTS_BREAK = 8, ICE_SHATTER = 9, LIFT_END = 10;

    public static final Type<FxPayload> TYPE = new Type<>(RainbowGun.id("fx"));
    public static final StreamCodec<ByteBuf, FxPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FxPayload::kind,
            ByteBufCodecs.VAR_INT, FxPayload::entityId,
            Vec3.STREAM_CODEC, FxPayload::a,
            Vec3.STREAM_CODEC, FxPayload::b,
            ByteBufCodecs.VAR_INT, FxPayload::data,
            FxPayload::new);

    public static FxPayload at(int kind, int entityId, Vec3 at, int data) {
        return new FxPayload(kind, entityId, at, at, data);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

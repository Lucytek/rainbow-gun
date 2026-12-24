package com.rainbowgun;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The coloured marks ("Prisma") a target has collected. Synced to clients so they can draw
 * the orbiting rings, exactly like the rings around the golem in the preview.
 *
 * @param mask     bit i set = round i has hit this entity
 * @param lastHit  game time of the last hit, marks expire after {@link #EXPIRE_TICKS}
 */
public record PrismMarks(int mask, long lastHit) {
    public static final PrismMarks EMPTY = new PrismMarks(0, 0);
    public static final int EXPIRE_TICKS = 20 * 30;

    public static final MapCodec<PrismMarks> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.fieldOf("mask").forGetter(PrismMarks::mask),
            Codec.LONG.fieldOf("last_hit").forGetter(PrismMarks::lastHit)
    ).apply(i, PrismMarks::new));

    public static final StreamCodec<ByteBuf, PrismMarks> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PrismMarks::mask,
            ByteBufCodecs.VAR_LONG, PrismMarks::lastHit,
            PrismMarks::new);

    public boolean has(Round r) {
        return (mask & (1 << r.ordinal())) != 0;
    }

    public PrismMarks with(Round r, long now) {
        return new PrismMarks(mask | (1 << r.ordinal()), now);
    }

    public boolean complete() {
        return mask == Round.ALL_MARKS;
    }

    public int count() {
        return Integer.bitCount(mask);
    }
}

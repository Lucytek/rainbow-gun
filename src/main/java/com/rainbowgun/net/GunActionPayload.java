package com.rainbowgun.net;

import com.rainbowgun.RainbowGun;
import com.rainbowgun.RainbowGunItem;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> server: the player pressed Reload (R), Inspect (F) or Ammo mode (V) while holding the gun. */
public record GunActionPayload(int action) implements CustomPacketPayload {
    public static final int RELOAD = 0, INSPECT = 1, MODE = 2;

    public static final Type<GunActionPayload> TYPE = new Type<>(RainbowGun.id("gun_action"));
    public static final StreamCodec<ByteBuf, GunActionPayload> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(GunActionPayload::new, GunActionPayload::action);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(GunActionPayload payload, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof RainbowGunItem gun)) return;
        if (payload.action == RELOAD) gun.reload(player, stack);
        else if (payload.action == INSPECT) gun.inspect(player, stack);
        else if (payload.action == MODE) gun.cycleMode(player, stack);
    }
}

package com.rainbowgun.fabric;

import com.rainbowgun.RainbowGun;
import com.rainbowgun.RainbowGunItem;
import com.rainbowgun.Scheduler;
import com.rainbowgun.net.Payloads;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class RainbowGunFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        RainbowGun.init();
        Payloads.register(new ServerSide());
        ServerTickEvents.END_SERVER_TICK.register(server -> Scheduler.tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> Scheduler.clear());
        // the revolver only shoots: left click never hits with it and never breaks blocks
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> leftClick(player));
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> leftClick(player));
    }

    private static InteractionResult leftClick(Player player) {
        return RainbowGunItem.heldBy(player) ? InteractionResult.FAIL : InteractionResult.PASS;
    }

    /** Declares every packet and answers those sent by the clients; the others are answered in {@link FabricClient}. */
    private static final class ServerSide implements Payloads.Registrar {
        @Override
        public <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
                                                             BiConsumer<T, ServerPlayer> handler) {
            PayloadTypeRegistry.serverboundPlay().register(type, codec);
            ServerPlayNetworking.registerGlobalReceiver(type, (p, ctx) -> handler.accept(p, ctx.player()));
        }

        @Override
        public <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
                                                             Consumer<T> handler) {
            PayloadTypeRegistry.clientboundPlay().register(type, codec);
        }
    }
}

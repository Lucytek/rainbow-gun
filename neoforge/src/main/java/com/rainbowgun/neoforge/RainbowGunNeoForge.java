package com.rainbowgun.neoforge;

import com.rainbowgun.RainbowGun;
import com.rainbowgun.net.Payloads;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

@Mod(RainbowGun.MODID)
public final class RainbowGunNeoForge {
    /** Raise it when a packet changes: client and server must match. */
    private static final String NETWORK_VERSION = "2";

    public RainbowGunNeoForge(IEventBus modBus) {
        RainbowGun.init();
        NeoForgePlatform.registerAll(modBus);
        modBus.addListener(RainbowGunNeoForge::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(NETWORK_VERSION);
        Payloads.register(new Payloads.Registrar() {
            @Override
            public <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
                                                                 BiConsumer<T, ServerPlayer> handler) {
                registrar.playToServer(type, codec, (p, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player) handler.accept(p, player);
                });
            }

            @Override
            public <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
                                                                 Consumer<T> handler) {
                registrar.playToClient(type, codec, (p, ctx) -> handler.accept(p));
            }
        });
    }
}

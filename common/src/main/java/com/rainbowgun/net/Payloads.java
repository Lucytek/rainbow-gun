package com.rainbowgun.net;

import com.rainbowgun.ClientBridge;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Every packet of the mod with what to do when it arrives; each loader registers them its own way. */
public final class Payloads {
    public interface Registrar {
        <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
                                                      BiConsumer<T, ServerPlayer> handler);

        <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
                                                      Consumer<T> handler);
    }

    private Payloads() {}

    public static void register(Registrar to) {
        to.toServer(GunActionPayload.TYPE, GunActionPayload.STREAM_CODEC, GunActionPayload::handle);
        // the client fills in ClientBridge later: look at it only when a packet arrives
        to.toClient(GunAnimPayload.TYPE, GunAnimPayload.STREAM_CODEC, p -> ClientBridge.onGunAnim.accept(p));
        to.toClient(FxPayload.TYPE, FxPayload.STREAM_CODEC, p -> ClientBridge.onFx.accept(p));
        to.toClient(FinalePayload.TYPE, FinalePayload.STREAM_CODEC, p -> ClientBridge.onFinale.accept(p));
        to.toClient(FinaleImpactPayload.TYPE, FinaleImpactPayload.STREAM_CODEC, p -> ClientBridge.onFinaleImpact.accept(p));
        to.toClient(MiniFinalePayload.TYPE, MiniFinalePayload.STREAM_CODEC, p -> ClientBridge.onMiniFinale.accept(p));
    }
}

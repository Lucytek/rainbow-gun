package com.rainbowgun.fabric;

import com.rainbowgun.ClientBridge;
import com.rainbowgun.RainbowGun;
import com.rainbowgun.client.RainbowGunClient;
import com.rainbowgun.client.fx.FxManager;
import com.rainbowgun.client.fx.Glow;
import com.rainbowgun.client.gun.GunItemModel;
import com.rainbowgun.net.Payloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.item.ItemModels;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.*;

/** Connects the Fabric client events to {@link RainbowGunClient}. What has no event is in the {@code mixin} package. */
public final class FabricClient implements ClientModInitializer {
    /** Everything but the titles, which stay on screen during a finale. */
    private static final List<Identifier> HIDDEN_IN_FINALES = List.of(MISC_OVERLAYS, CROSSHAIR, SPECTATOR_MENU, HOTBAR, ARMOR_BAR, HEALTH_BAR,
            FOOD_BAR, AIR_BAR, MOUNT_HEALTH, INFO_BAR, EXPERIENCE_LEVEL, HELD_ITEM_TOOLTIP, SPECTATOR_TOOLTIP, MOB_EFFECTS, BOSS_BAR, SLEEP,
            DEMO_TIMER, SCOREBOARD, OVERLAY_MESSAGE, CHAT, PLAYER_LIST);

    @Override
    public void onInitializeClient() {
        ClientBridge.sendToServer = ClientPlayNetworking::send;
        RainbowGunClient.init();
        Payloads.register(new ClientSide());

        ItemModels.ID_MAPPER.put(RainbowGun.id("gun"), GunItemModel.Unbaked.MAP_CODEC);
        RenderPipelines.register(Glow.PIPELINE);
        KeyMapping.Category.register(RainbowGunClient.CATEGORY.id());
        KeyMappingHelper.registerKeyMapping(RainbowGunClient.RELOAD);
        KeyMappingHelper.registerKeyMapping(RainbowGunClient.INSPECT);
        KeyMappingHelper.registerKeyMapping(RainbowGunClient.MODE);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> RainbowGunClient.tick());
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> FxManager.submit(ctx.submitNodeCollector(), ctx.poseStack(), ctx.levelState()));
        ClientPreAttackCallback.EVENT.register((mc, player, clicks) -> RainbowGunClient.blocksAttack());
        registerHud();
    }

    /** During the finale the shooter sees a clean frame: no hotbar, no crosshair, only the titles. */
    private static void registerHud() {
        for (Identifier element : HIDDEN_IN_FINALES) {
            HudElementRegistry.replaceElement(element, vanilla -> (graphics, delta) -> {
                if (!RainbowGunClient.directing()) vanilla.extractRenderState(graphics, delta);
            });
        }
        HudElementRegistry.addLast(RainbowGunClient.SCREEN, (graphics, delta) -> RainbowGunClient.drawScreen(graphics));
    }

    /** Answers the packets sent by the server. */
    private static final class ClientSide implements Payloads.Registrar {
        @Override
        public <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
                                                             BiConsumer<T, ServerPlayer> handler) {}

        @Override
        public <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
                                                             Consumer<T> handler) {
            ClientPlayNetworking.registerGlobalReceiver(type, (p, ctx) -> handler.accept(p));
        }
    }
}

package com.rainbowgun.neoforge;

import com.rainbowgun.ClientBridge;
import com.rainbowgun.RainbowGun;
import com.rainbowgun.client.RainbowGunClient;
import com.rainbowgun.client.fx.FxManager;
import com.rainbowgun.client.fx.Glow;
import com.rainbowgun.client.gun.GunItemModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Connects the NeoForge client events to {@link RainbowGunClient}. */
@Mod(value = RainbowGun.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = RainbowGun.MODID, value = Dist.CLIENT)
public final class NeoForgeClient {
    public NeoForgeClient(IEventBus modBus) {
        modBus.addListener(NeoForgeClient::itemModels);
        ClientBridge.sendToServer = ClientPacketDistributor::sendToServer;
        RainbowGunClient.init();
    }

    private static void itemModels(RegisterItemModelsEvent event) {
        event.register(RainbowGun.id("gun"), GunItemModel.Unbaked.MAP_CODEC);
    }

    @SubscribeEvent
    static void pipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(Glow.PIPELINE);
    }

    @SubscribeEvent
    static void keys(RegisterKeyMappingsEvent event) {
        event.registerCategory(RainbowGunClient.CATEGORY);
        event.register(RainbowGunClient.RELOAD);
        event.register(RainbowGunClient.INSPECT);
        event.register(RainbowGunClient.MODE);
    }

    @SubscribeEvent
    static void armPose(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                return RainbowGunClient.ARM_POSE;
            }
        }, RainbowGun.RAINBOW_GUN.get());
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        RainbowGunClient.tick();
    }

    @SubscribeEvent
    static void effects(SubmitCustomGeometryEvent event) {
        FxManager.submit(event.getSubmitNodeCollector(), event.getPoseStack(), event.getLevelRenderState());
    }

    @SubscribeEvent
    static void gui(RegisterGuiLayersEvent event) {
        event.registerAboveAll(RainbowGunClient.SCREEN, (graphics, delta) -> RainbowGunClient.drawScreen(graphics));
    }

    /** During the finale the shooter sees a clean frame: no hotbar, no crosshair, only the titles. */
    @SubscribeEvent
    static void hideHud(RenderGuiLayerEvent.Pre event) {
        if (!RainbowGunClient.directing()) return;
        var name = event.getName();
        if (name.equals(VanillaGuiLayers.TITLE) || name.equals(VanillaGuiLayers.SUBTITLE_OVERLAY) || name.equals(RainbowGunClient.SCREEN)) return;
        event.setCanceled(true);
    }

    /** The camera is somewhere else during the finale: no first-person hands. */
    @SubscribeEvent
    static void hideHands(RenderHandEvent event) {
        if (RainbowGunClient.directing()) event.setCanceled(true);
    }

    @SubscribeEvent
    static void beforeLiving(RenderLivingEvent.Pre<?, ?, ?> event) {
        if (!RainbowGunClient.beforeLiving(event.getRenderState(), event.getPoseStack())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void afterLiving(RenderLivingEvent.Post<?, ?, ?> event) {
        RainbowGunClient.afterLiving(event.getRenderState(), event.getPoseStack());
    }

    @SubscribeEvent
    static void clicks(InputEvent.InteractionKeyMappingTriggered event) {
        boolean taken = event.isAttack() ? RainbowGunClient.blocksAttack()
                : event.isUseItem() ? RainbowGunClient.takesUse(event.getHand())
                : RainbowGunClient.directing();
        if (!taken) return;
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent
    static void camera(ViewportEvent.ComputeCameraAngles event) {
        RainbowGunClient.CameraKick kick = RainbowGunClient.cameraKick();
        event.setPitch(event.getPitch() + kick.pitch());
        event.setYaw(event.getYaw() + kick.yaw());
        event.setRoll(event.getRoll() + kick.roll());
    }

    @SubscribeEvent
    static void fov(ViewportEvent.ComputeFov event) {
        event.setFOV(event.getFOV() + RainbowGunClient.fovKick());
    }
}

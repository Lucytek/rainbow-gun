package com.rainbowgun.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.rainbowgun.ClientBridge;
import com.rainbowgun.PrismMarks;
import com.rainbowgun.RainbowGun;
import com.rainbowgun.RainbowGunItem;
import com.rainbowgun.Round;
import com.rainbowgun.client.finale.FinaleCinematic;
import com.rainbowgun.client.finale.FinaleTitle;
import com.rainbowgun.client.fx.FxManager;
import com.rainbowgun.client.gun.GunAnims;
import com.rainbowgun.client.gun.GunItemModel;
import com.rainbowgun.client.mini.MiniBody;
import com.rainbowgun.client.mini.MiniCinematic;
import com.rainbowgun.client.mini.MiniTitle;
import com.rainbowgun.net.GunActionPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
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
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

@Mod(value = RainbowGun.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = RainbowGun.MODID, value = Dist.CLIENT)
public final class RainbowGunClient {
    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(RainbowGun.id("rainbow_gun"));
    public static final KeyMapping RELOAD = new KeyMapping("key.rainbowgun.reload", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);
    public static final KeyMapping INSPECT = new KeyMapping("key.rainbowgun.inspect", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F, CATEGORY);
    public static final KeyMapping MODE = new KeyMapping("key.rainbowgun.mode", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);

    /** A cinematic has the shooter's camera: the big prism finale or a one-colour mini finale. */
    public static boolean directing() {
        return FinaleCinematic.directing() || MiniCinematic.directing();
    }

    /** Camera recoil: 1 right after a shot, decays to 0. */
    private static float recoil, recoilYaw;

    public RainbowGunClient(IEventBus modBus) {
        modBus.addListener(RainbowGunClient::itemModels);
        ClientBridge.onLocalShot = param -> {
            recoil = 1;
            recoilYaw = (float) (Math.random() - 0.5) * 1.4f;
            GunAnims.predictLocalShot(param);
        };
        ClientBridge.onGunAnim = p -> Minecraft.getInstance().execute(() -> GunAnims.onPayload(p));
        ClientBridge.onFx = p -> Minecraft.getInstance().execute(() -> FxManager.onPayload(p));
        ClientBridge.onFinale = p -> Minecraft.getInstance().execute(() -> FinaleCinematic.start(p));
        ClientBridge.onFinaleImpact = p -> Minecraft.getInstance().execute(() -> FinaleCinematic.impact(p));
        ClientBridge.onMiniFinale = p -> Minecraft.getInstance().execute(() -> MiniCinematic.start(p));
    }

    private static void itemModels(RegisterItemModelsEvent event) {
        event.register(RainbowGun.id("gun"), GunItemModel.Unbaked.MAP_CODEC);
    }

    @SubscribeEvent
    static void keys(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(RELOAD);
        event.register(INSPECT);
        event.register(MODE);
    }

    @SubscribeEvent
    static void gui(RegisterGuiLayersEvent event) {
        event.registerAboveAll(RainbowGun.id("finale_screen"), (graphics, delta) -> {
            int w = graphics.guiWidth(), h = graphics.guiHeight();
            float bars = Math.max(FinaleCinematic.letterbox(), MiniCinematic.letterbox());
            if (bars > 0) {
                int bh = (int) (h * 0.11f * bars);
                graphics.fill(0, 0, w, bh, 0xFF000000);
                graphics.fill(0, h - bh, w, h, 0xFF000000);
            }
            FinaleTitle.draw(graphics, Minecraft.getInstance().font);
            MiniTitle.draw(graphics, Minecraft.getInstance().font);
            float a = Math.max(FinaleCinematic.flashAlpha(), MiniCinematic.flashAlpha());
            if (a > 0) graphics.fill(0, 0, w, h, (int) (a * 255) << 24 | 0xFFFFFF);
        });
    }

    /** During the finale the shooter sees a clean frame: no hotbar, no crosshair, only the titles. */
    @SubscribeEvent
    static void hideHud(RenderGuiLayerEvent.Pre event) {
        if (!directing()) return;
        var name = event.getName();
        if (name.equals(VanillaGuiLayers.TITLE) || name.equals(VanillaGuiLayers.SUBTITLE_OVERLAY) || name.equals(RainbowGun.id("finale_screen"))) return;
        event.setCanceled(true);
    }

    /** The finale's victim shatters: hide what is left of it. */
    @SubscribeEvent
    static void hideCorpse(RenderLivingEvent.Pre<?, ?, ?> event) {
        if (FinaleCinematic.hides(event.getRenderState()) || MiniCinematic.hides(event.getRenderState())) {
            event.setCanceled(true);
            return;
        }
        MiniBody.preRender(event.getRenderState(), event.getPoseStack());
    }

    @SubscribeEvent
    static void afterLiving(RenderLivingEvent.Post<?, ?, ?> event) {
        MiniBody.postRender(event.getRenderState(), event.getPoseStack());
    }

    /** The camera is somewhere else during the finale: no first-person hands. */
    @SubscribeEvent
    static void hideHands(net.neoforged.neoforge.client.event.RenderHandEvent event) {
        if (directing()) event.setCanceled(true);
    }

    /** The gun is not a club: left click does nothing while holding it. */
    @SubscribeEvent
    static void noAttack(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        boolean holding = mc.player.getMainHandItem().getItem() instanceof RainbowGunItem;
        if (event.isAttack() && holding) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
        if (directing()) {
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }
        // right click always fires, even up close to a door, a chest or a villager
        if (event.isUseItem() && holding && event.getHand() == InteractionHand.MAIN_HAND && mc.gameMode != null) {
            event.setSwingHand(false);
            event.setCanceled(true);
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        }
    }

    @SubscribeEvent
    static void extensions(RegisterClientExtensionsEvent event) {
        // Third person: both arms raised and aiming
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                return HumanoidModel.ArmPose.CROSSBOW_HOLD;
            }
        }, RainbowGun.RAINBOW_GUN.get());
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        recoil *= 0.7f;
        if (!mc.isPaused()) {
            FinaleCinematic.tick();
            MiniCinematic.tick();
        }
        if (mc.player == null || mc.level == null) {
            GunAnims.clear();
            return;
        }

        boolean holding = mc.player.getMainHandItem().getItem() instanceof RainbowGunItem;
        boolean free = holding && mc.gui.screen() == null && !directing();
        while (RELOAD.consumeClick()) if (free) ClientPacketDistributor.sendToServer(new GunActionPayload(GunActionPayload.RELOAD));
        while (INSPECT.consumeClick()) if (free) ClientPacketDistributor.sendToServer(new GunActionPayload(GunActionPayload.INSPECT));
        while (MODE.consumeClick()) if (free) ClientPacketDistributor.sendToServer(new GunActionPayload(GunActionPayload.MODE));

        if (mc.isPaused()) return;
        prismRings(mc.level, mc.player);
    }

    /** The orbiting coloured rings around a marked target, one per round that has hit it. */
    private static void prismRings(ClientLevel level, Entity viewer) {
        long now = level.getGameTime();
        double t = now / 20.0;
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity living) || !living.isAlive() || e.distanceToSqr(viewer) > 48 * 48) continue;
            if (!living.hasData(RainbowGun.MARKS)) continue;
            PrismMarks marks = living.getData(RainbowGun.MARKS);
            if (marks.mask() == 0 || now - marks.lastHit() > PrismMarks.EXPIRE_TICKS) continue;
            double cx = e.getX(), cy = e.getY() + e.getBbHeight() * 0.55, cz = e.getZ();
            for (Round r : Round.values()) {
                if (!marks.has(r)) continue;
                int i = r.ordinal();
                double radius = e.getBbWidth() * 0.95 + 0.1 + i * 0.09;
                double rx = Math.PI / 2 + Math.sin(t * 1.3 + i) * 0.45, ry = t * (0.4 + i * 0.12);
                DustParticleOptions dust = new DustParticleOptions(r.color, 0.7f);
                for (int k = 0; k < 6; k++) {
                    double a = level.getRandom().nextDouble() * Math.PI * 2;
                    double x = Math.cos(a) * radius, y = Math.sin(a) * radius * Math.cos(rx), z = Math.sin(a) * radius * Math.sin(rx);
                    double x2 = x * Math.cos(ry) + z * Math.sin(ry), z2 = -x * Math.sin(ry) + z * Math.cos(ry);
                    level.addParticle(dust, cx + x2, cy + y, cz + z2, 0, 0, 0);
                }
            }
        }
    }

    @SubscribeEvent
    static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (directing()) return;
        float shake = Math.max(FinaleCinematic.shake(), MiniCinematic.shake());
        float jitter = shake > 0.01f ? (float) (Math.random() - 0.5) * shake * 4 : 0;
        event.setPitch(event.getPitch() - recoil * 3.2f + jitter);
        event.setYaw(event.getYaw() + recoil * recoilYaw + jitter * 0.6f);
        event.setRoll(event.getRoll() + jitter * 0.5f);
    }

    @SubscribeEvent
    static void fov(ViewportEvent.ComputeFov event) {
        event.setFOV(event.getFOV() + recoil * 2.5f);
    }
}

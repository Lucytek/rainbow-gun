package com.rainbowgun.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.rainbowgun.ClientBridge;
import com.rainbowgun.PrismMarks;
import com.rainbowgun.RainbowGun;
import com.rainbowgun.RainbowGunItem;
import com.rainbowgun.Round;
import com.rainbowgun.client.finale.FinaleCinematic;
import com.rainbowgun.client.finale.FinaleTitle;
import com.rainbowgun.client.fx.FxManager;
import com.rainbowgun.client.gun.GunAnims;
import com.rainbowgun.client.mini.MiniBody;
import com.rainbowgun.client.mini.MiniCinematic;
import com.rainbowgun.client.mini.MiniTitle;
import com.rainbowgun.net.GunActionPayload;
import com.rainbowgun.platform.Platform;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.lwjgl.glfw.GLFW;

/** The client side of the mod. NeoForge and Fabric call these methods from their own events. */
public final class RainbowGunClient {
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(RainbowGun.id("rainbow_gun"));
    public static final KeyMapping RELOAD = new KeyMapping("key.rainbowgun.reload", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);
    public static final KeyMapping INSPECT = new KeyMapping("key.rainbowgun.inspect", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F, CATEGORY);
    public static final KeyMapping MODE = new KeyMapping("key.rainbowgun.mode", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);

    /** HUD layer with the black bars, the titles and the flash of the finales. */
    public static final Identifier SCREEN = RainbowGun.id("finale_screen");
    /** Third person: both arms raised and aiming. */
    public static final HumanoidModel.ArmPose ARM_POSE = HumanoidModel.ArmPose.CROSSBOW_HOLD;

    /** Camera recoil: 1 right after a shot, decays to 0. */
    private static float recoil, recoilYaw;

    /** Degrees the camera is pushed by a shot or by the shaking of a finale. */
    public record CameraKick(float yaw, float pitch, float roll) {
        private static final CameraKick NONE = new CameraKick(0, 0, 0);
    }

    private RainbowGunClient() {}

    /** Connects the packets and the item to the client code. */
    public static void init() {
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

    /**
     * A cinematic has the shooter's camera: the big prism finale or a one-colour mini finale.
     * Meanwhile the frame is clean (no HUD, no hands) and clicks do nothing.
     */
    public static boolean directing() {
        return FinaleCinematic.directing() || MiniCinematic.directing();
    }

    public static void drawScreen(GuiGraphicsExtractor graphics) {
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
    }

    /** Before an entity is drawn. False = do not draw it: the finale's victim has shattered. */
    public static boolean beforeLiving(LivingEntityRenderState state, PoseStack pose) {
        if (FinaleCinematic.hides(state) || MiniCinematic.hides(state)) return false;
        MiniBody.preRender(state, pose);
        return true;
    }

    public static void afterLiving(LivingEntityRenderState state, PoseStack pose) {
        MiniBody.postRender(state, pose);
    }

    /** The gun is not a club: left click does nothing while holding it. */
    public static boolean blocksAttack() {
        return directing() || holding();
    }

    /** Right click always fires, even up close to a door, a chest or a villager. True = the click has been used. */
    public static boolean takesUse(InteractionHand hand) {
        if (directing()) return true;
        Minecraft mc = Minecraft.getInstance();
        if (hand != InteractionHand.MAIN_HAND || !holding() || mc.gameMode == null) return false;
        mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        return true;
    }

    private static boolean holding() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && RainbowGunItem.heldBy(mc.player);
    }

    /** Once at the end of every client tick. */
    public static void tick() {
        tickGun();
        FxManager.tick();
        DevTests.tick();
    }

    private static void tickGun() {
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

        boolean free = holding() && mc.gui.screen() == null && !directing();
        sendPresses(RELOAD, GunActionPayload.RELOAD, free);
        sendPresses(INSPECT, GunActionPayload.INSPECT, free);
        sendPresses(MODE, GunActionPayload.MODE, free);

        if (mc.isPaused()) return;
        prismRings(mc.level, mc.player);
    }

    private static void sendPresses(KeyMapping key, int action, boolean free) {
        while (key.consumeClick()) if (free) ClientBridge.sendToServer.accept(new GunActionPayload(action));
    }

    /** The orbiting coloured rings around a marked target, one per round that has hit it. */
    private static void prismRings(ClientLevel level, Entity viewer) {
        long now = level.getGameTime();
        double t = now / 20.0;
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity living) || !living.isAlive() || e.distanceToSqr(viewer) > 48 * 48) continue;
            PrismMarks marks = Platform.INSTANCE.marks(living);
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

    public static CameraKick cameraKick() {
        if (directing()) return CameraKick.NONE;
        float shake = Math.max(FinaleCinematic.shake(), MiniCinematic.shake());
        float jitter = shake > 0.01f ? (float) (Math.random() - 0.5) * shake * 4 : 0;
        return new CameraKick(recoil * recoilYaw + jitter * 0.6f, -recoil * 3.2f + jitter, jitter * 0.5f);
    }

    /** Degrees added to the field of view by the recoil. */
    public static float fovKick() {
        return recoil * 2.5f;
    }
}

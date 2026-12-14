package com.rainbowgun.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.rainbowgun.RainbowGun;
import com.rainbowgun.Round;
import com.rainbowgun.client.FinaleCinematic;
import com.rainbowgun.net.FxPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

import java.util.ArrayList;
import java.util.List;

/** Runs every hand-made effect: spawns them from packets, ticks them, submits their geometry. */
@EventBusSubscriber(modid = RainbowGun.MODID, value = Dist.CLIENT)
public final class FxManager {
    private static final List<Fx> ACTIVE = new ArrayList<>();

    private FxManager() {}

    public static void add(Fx fx) {
        ACTIVE.add(fx);
    }

    /** Ends every effect of {@code type} attached to an entity (e.g. ice shatters). */
    public static void end(int entityId, Class<? extends Fx> type) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        for (Fx fx : ACTIVE) if (fx.entityId == entityId && type.isInstance(fx)) fx.end(level);
    }

    /** Ends every status effect on an entity (the finale kills it). */
    public static void endAll(int entityId) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        for (Fx fx : ACTIVE) if (fx.entityId == entityId && !(fx instanceof ShotFx)) fx.end(level);
    }

    /** Drops every status effect on an entity at once, without their break-apart animation. */
    public static void removeAll(int entityId) {
        ACTIVE.removeIf(fx -> fx.entityId == entityId && !(fx instanceof ShotFx));
    }

    public static void onPayload(FxPayload p) {
        switch (p.kind()) {
            case FxPayload.SHOT -> add(new ShotFx(p.entityId(), p.a(), p.b(), Round.of(Math.floorMod(p.data() & 15, Round.COUNT)), (p.data() & 16) != 0));
            case FxPayload.FIRE -> add(new StatusFx.FireAura(p.entityId(), p.data()));
            case FxPayload.BLAST -> add(new StatusFx.Blast(p.a()));
            case FxPayload.BOLT -> add(new StatusFx.Bolt(p.entityId(), p.a(), p.data()));
            case FxPayload.ROOTS -> add(new StatusFx.Roots(p.entityId(), p.a(), p.data()));
            case FxPayload.ICE -> {
                end(p.entityId(), StatusFx.Ice.class);
                add(new StatusFx.Ice(p.entityId(), p.data()));
            }
            case FxPayload.LIFT -> add(new StatusFx.Lift(p.entityId(), p.a(), p.data()));
            case FxPayload.VOID -> add(new StatusFx.VoidBurst(p.a()));
            case FxPayload.ROOTS_BREAK -> end(p.entityId(), StatusFx.Roots.class);
            case FxPayload.ICE_SHATTER -> end(p.entityId(), StatusFx.Ice.class);
            case FxPayload.LIFT_END -> end(p.entityId(), StatusFx.Lift.class);
            default -> {}
        }
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            ACTIVE.clear();
            return;
        }
        if (mc.isPaused()) return;
        ACTIVE.removeIf(fx -> {
            fx.age++;
            return !fx.tick(mc.level);
        });
    }

    @SubscribeEvent
    static void submit(SubmitCustomGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        CameraRenderState camera = event.getLevelRenderState().cameraRenderState;
        float partial = mc.isPaused() ? 0 : mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        PoseStack ps = event.getPoseStack();
        Fx.Ctx ctx = new Fx.Ctx(event.getSubmitNodeCollector(), ps, camera.pos, partial, FxDraw.Basis.of(camera.orientation), mc.level);
        for (Fx fx : ACTIVE) fx.submit(ctx);
        FinaleCinematic.submit(ctx);
        com.rainbowgun.client.MiniCinematic.submit(ctx);
    }
}

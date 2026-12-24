package com.rainbowgun.client.gun;

import com.rainbowgun.GunTimings;
import com.rainbowgun.net.GunAnimPayload;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** Which gun animation each entity is playing, keyed by entity id, timed in client game ticks. */
public final class GunAnims {
    public record Anim(int action, int param, long start) {
        int length() {
            return switch (action) {
                case GunAnimPayload.FIRE -> GunTimings.FIRE;
                case GunAnimPayload.RELOAD -> GunTimings.reload(GunAnimPayload.reloadCount(param));
                default -> GunTimings.INSPECT;
            };
        }
    }

    private static final Map<Integer, Anim> ANIMS = new HashMap<>();

    private GunAnims() {}

    public static void onPayload(GunAnimPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        Anim old = ANIMS.get(p.entityId());
        // the local shot was already predicted when the button was pressed
        if (old != null && p.action() == GunAnimPayload.FIRE && old.action() == GunAnimPayload.FIRE
                && old.param() == p.param() && now - old.start() <= 6) return;
        ANIMS.put(p.entityId(), new Anim(p.action(), p.param(), now));
    }

    public static void predictLocalShot(int fireParam) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ANIMS.put(mc.player.getId(), new Anim(GunAnimPayload.FIRE, fireParam, mc.level.getGameTime()));
    }

    public static @Nullable Anim get(int entityId, long now) {
        Anim a = ANIMS.get(entityId);
        if (a == null) return null;
        if (now - a.start() > a.length() || now < a.start()) {
            ANIMS.remove(entityId);
            return null;
        }
        return a;
    }

    public static boolean isReloadingOrInspecting(int entityId, long now) {
        Anim a = get(entityId, now);
        return a != null && a.action() != GunAnimPayload.FIRE;
    }

    public static void clear() {
        ANIMS.clear();
    }
}

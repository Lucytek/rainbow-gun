package com.rainbowgun.client;

import com.rainbowgun.RainbowGun;
import com.rainbowgun.RainbowGunItem;
import com.rainbowgun.client.finale.FinaleCinematic;
import com.rainbowgun.effect.FinaleTimeline;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Set;

/**
 * Development only (env RG_AUTOTEST=full on the dev client run): plays the gun by itself in the background,
 * without touching the real mouse or keyboard, and saves screenshots to run/screenshots/rg_*.png.
 * Shots go through the real "use" key mapping, so the same code path as a player's right click is tested.
 */
@EventBusSubscriber(modid = RainbowGun.MODID, value = Dist.CLIENT)
public final class DevAutoTest {
    private static final Set<Integer> FINALE_SHOTS = Set.of(6, 12, 18, 24, 36, 44, 52, 60, 66, 72, 75, 78, 82, 88, 96, 106, 120, 140);
    private static int t = -1, phase2 = -1, lastFinaleAge = -1;
    private static boolean finaleSeen;

    private DevAutoTest() {}

    private static void log(String s) {
        System.out.println("[AUTOTEST] " + s);
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "rg_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
        log("screenshot " + name);
    }

    private static void cmd(LocalPlayer p, String c) {
        p.connection.sendCommand(c);
    }

    private static void aim(LocalPlayer p, Vec3 at) {
        Vec3 d = at.subtract(p.getEyePosition());
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.yRotO = yaw;
        p.xRotO = pitch;
        p.setYHeadRot(yaw);
    }

    private static Entity target(Minecraft mc) {
        Entity best = null;
        double bd = 40 * 40;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof IronGolem) || !e.isAlive() || e.isInvisible()) continue;
            double d = e.distanceToSqr(mc.player);
            if (d < bd) {
                bd = d;
                best = e;
            }
        }
        return best;
    }

    private static void fire(Minecraft mc) {
        KeyMapping.click(mc.options.keyUse.getKey());
    }

    private static int shots(Minecraft mc) {
        return RainbowGunItem.shots(mc.player.getMainHandItem());
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (!"full".equals(AutoTestFlag.SCENARIO)) return;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        if (mc.player == null || mc.level == null) {
            t = -1;
            return;
        }
        t++;
        LocalPlayer p = mc.player;

        if (t == 30) {
            log("in world, setting up");
            cmd(p, "gamemode creative");
            cmd(p, "difficulty peaceful");
            cmd(p, "time set 18000");
            cmd(p, "kill @e[type=!player]");
            cmd(p, "item replace entity @s hotbar.0 with rainbowgun:rainbow_gun");
            p.getInventory().setSelectedSlot(0);
        }
        if (t == 36) {
            // a flat open grass arena around the player: clear line of fire, and grass for the flowers
            // always the same freshly cleared arena (the test world is superflat, ground at y -61)
            cmd(p, "fill 170 -63 400 210 -62 440 dirt");
            cmd(p, "fill 170 -61 400 210 -61 440 grass_block");
            cmd(p, "fill 170 -60 400 210 -50 440 air");
            cmd(p, "tp @s 190 -60 410 0 0");
        }
        if (t == 45) cmd(p, "summon iron_golem 190 -60 421 {PersistenceRequired:1b}");

        // phase 1: the seven rounds in a row on a moving golem, then the finale
        Entity tg = target(mc);
        boolean directing = FinaleCinematic.directing();
        if (phase2 < 0 && t >= 60 && tg != null && !directing && !finaleSeen) aim(p, tg.getBoundingBox().getCenter());
        if (phase2 < 0 && t >= 70 && t <= 70 + 6 * 18 && (t - 70) % 18 == 0) {
            int before = shots(mc);
            fire(mc);
            log("fire #" + ((t - 70) / 18) + " drum=" + before + " target=" + (tg == null ? "none" : tg.position()));
        }
        if (phase2 < 0 && t > 70 && t <= 70 + 6 * 18 + 6 && (t - 70) % 18 == 6) shot(mc, "p1_shot" + ((t - 70) / 18));

        if (FinaleCinematic.active()) {
            finaleSeen = true;
            int age = FinaleCinematic.age();
            if (age != lastFinaleAge && FINALE_SHOTS.contains(age)) shot(mc, String.format("finale_%03d", age));
            lastFinaleAge = age;
        }
        if (phase2 < 0 && t == 70 + 6 * 18 + 40 && !finaleSeen) log("FAIL: the finale did not start");
        if (phase2 < 0 && finaleSeen && !FinaleCinematic.active() && !directing) {
            phase2 = t;
            log("finale over, phase 2: broken prism + shooting next to a chest");
        }
        if (phase2 < 0 && t > 900) {
            log("FAIL: timeout");
            mc.stop();
        }

        // phase 2: a miss breaks the prism; right click next to a chest still fires
        if (phase2 >= 0) {
            int k = t - phase2;
            if (k == 5) {
                shot(mc, "p2_flowers");
                cmd(p, "item replace entity @s hotbar.0 with rainbowgun:rainbow_gun");
                cmd(p, "execute positioned ^ ^ ^8 run summon iron_golem ~ ~ ~ {PersistenceRequired:1b}");
            }
            if (k >= 20 && k < 34 && tg != null) aim(p, tg.getBoundingBox().getCenter());
            if (k == 25) fire(mc);
            if (k == 34) {
                p.setXRot(-75);
                p.xRotO = -75;
            }
            if (k == 36) fire(mc);
            if (k == 40) shot(mc, "p2_broken");
            if (k == 50) {
                cmd(p, "kill @e[type=iron_golem]");
                cmd(p, "setblock ^ ^ ^2 chest");
            }
            if (k == 56) {
                BlockPos chest = null;
                for (BlockPos bp : BlockPos.betweenClosed(p.blockPosition().offset(-3, -1, -3), p.blockPosition().offset(3, 2, 3)))
                    if (mc.level.getBlockState(bp).is(net.minecraft.world.level.block.Blocks.CHEST)) chest = bp.immutable();
                if (chest != null) aim(p, Vec3.atCenterOf(chest));
                log("chest " + (chest == null ? "NOT FOUND" : "at " + chest));
            }
            if (k == 60) {
                phaseShotsBefore = shots(mc);
                fire(mc);
            }
            if (k == 66) {
                boolean opened = mc.gui.screen() != null;
                int after = shots(mc);
                log((opened ? "FAIL" : "PASS") + ": right click on a chest " + (opened ? "opened it" : "did not open it")
                        + ", drum " + phaseShotsBefore + " -> " + after + (after > phaseShotsBefore ? " (fired)" : " (did NOT fire)"));
                shot(mc, "p2_chest");
                if (opened) mc.gui.setScreen(null);
            }
            if (k == 80) {
                log("done");
                mc.stop();
            }
        }
    }

    private static int phaseShotsBefore;

    static {
        if (AutoTestFlag.ENABLED) log("enabled, scenario " + AutoTestFlag.SCENARIO + ", finale impact at " + FinaleTimeline.FINALE_IMPACT);
    }
}

package com.rainbowgun.client;

import com.rainbowgun.Drum;
import com.rainbowgun.RainbowGun;
import com.rainbowgun.RainbowGunItem;
import com.rainbowgun.Round;
import com.rainbowgun.client.mini.MiniCinematic;
import com.rainbowgun.effect.FinaleTimeline;
import com.rainbowgun.net.GunActionPayload;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Arrays;

/**
 * Development only (env RG_AUTOTEST=mono): survival reload with only some colours (they alternate), the V mode
 * key, a partial reload that keeps the rounds left, third-person shots, then the seven one-colour mini finales.
 * Screenshots go to run/screenshots/rg_*.png.
 */
@EventBusSubscriber(modid = RainbowGun.MODID, value = Dist.CLIENT)
public final class DevMonoTest {
    private static int t = -1, step, timer, colour, fired, lastAge = -1;
    private static boolean seen;

    private DevMonoTest() {}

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

    private static void action(int a) {
        ClientPacketDistributor.sendToServer(new GunActionPayload(a));
    }

    private static void fire(Minecraft mc) {
        KeyMapping.click(mc.options.keyUse.getKey());
    }

    private static ItemStack gun(Minecraft mc) {
        return mc.player.getMainHandItem();
    }

    private static String drum(Minecraft mc) {
        return Arrays.toString(Drum.get(gun(mc)));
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

    private static void sky(LocalPlayer p) {
        p.setXRot(-70);
        p.xRotO = -70;
    }

    private static Entity golem(Minecraft mc) {
        Entity best = null;
        double bd = 60 * 60;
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

    private static void check(String what, String got, String want) {
        log((got.equals(want) ? "PASS: " : "FAIL: ") + what + " drum " + got + (got.equals(want) ? "" : " (expected " + want + ")"));
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (!"mono".equals(AutoTestFlag.SCENARIO)) return;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        if (mc.player == null || mc.level == null) {
            t = -1;
            return;
        }
        t++;
        LocalPlayer p = mc.player;

        if (t == 30) {
            log("in world, setting up (mono)");
            cmd(p, "gamemode creative");
            cmd(p, "difficulty peaceful");
            cmd(p, "time set 6000");
            cmd(p, "kill @e[type=!player]");
            cmd(p, "fill 170 -63 400 210 -62 440 dirt");
            cmd(p, "fill 170 -61 400 210 -61 440 grass_block");
            cmd(p, "fill 170 -60 400 210 -45 440 air");
            cmd(p, "tp @s 190 -60 410 0 0");
        }
        // ---- A: survival, only red x3, green x2, blue x5: the colours you have take turns
        if (t == 50) {
            cmd(p, "gamemode survival");
            cmd(p, "clear @s");
            cmd(p, "item replace entity @s hotbar.0 with rainbowgun:rainbow_gun");
            cmd(p, "give @s rainbowgun:bullet_red 3");
            cmd(p, "give @s rainbowgun:bullet_green 2");
            cmd(p, "give @s rainbowgun:bullet_blue 5");
            p.getInventory().setSelectedSlot(0);
        }
        if (t >= 60 && t <= 120) sky(p);
        if (t >= 60 && t <= 120 && (t - 60) % 10 == 0) fire(mc);
        if (t == 128) log("after 7 shots: drum " + drum(mc));
        if (t == 130) action(GunActionPayload.RELOAD);
        if (t == 180) shot(mc, "reload_fp");
        if (t == 260) check("rainbow mode, only R G B in inventory ->", drum(mc), "[0, 3, 4, 0, 3, 4, 0]");
        // ---- partial reload in blue mode: keeps the 4 rounds left, refills the 3 spent with blue
        if (t >= 265 && t <= 285) sky(p);
        if (t == 265 || t == 275 || t == 285) fire(mc);
        if (t >= 292 && t <= 300 && (t - 292) % 2 == 0) action(GunActionPayload.MODE);
        if (t == 304) log("mode now " + Drum.mode(gun(mc)) + " (4 = blue)");
        if (t == 306) action(GunActionPayload.RELOAD);
        if (t == 390) check("blue mode partial reload ->", drum(mc), "[4, 4, 4, 0, 3, 4, 0]");
        // ---- third person: the gun held low, in the hands
        if (t == 392) {
            p.setXRot(10);
            p.xRotO = 10;
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
        if (t == 398) shot(mc, "third_front");
        if (t == 400) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (t == 406) shot(mc, "third_back");
        if (t == 408) mc.options.setCameraType(CameraType.FIRST_PERSON);

        // ---- B: the seven one-colour mini finales
        if (t == 410) {
            cmd(p, "gamemode creative");
            cmd(p, "item replace entity @s hotbar.0 with rainbowgun:rainbow_gun");
            step = 1;
            timer = 0;
            colour = 0;
        }
        if (step == 0 || t <= 412) return;
        timer++;
        switch (step) {
            case 1 -> { // empty the fresh rainbow drum into the sky
                sky(p);
                if (timer % 9 == 0) fire(mc);
                if (Drum.next(Drum.get(gun(mc)), RainbowGunItem.shots(gun(mc))) < 0) next(2);
            }
            case 2 -> { // V until the mode is this colour
                if (Drum.mode(gun(mc)) == colour) next(3);
                else if (timer % 3 == 0) action(GunActionPayload.MODE);
                if (timer > 60) fail("mode " + colour + " not reached");
            }
            case 3 -> {
                if (timer == 1) action(GunActionPayload.RELOAD);
                if (timer > 125) {
                    int[] d = Drum.get(gun(mc));
                    log((Drum.mono(d) == colour ? "PASS: " : "FAIL: ") + Round.of(colour) + " mode reload -> " + Arrays.toString(d));
                    cmd(p, "kill @e[type=iron_golem]");
                    cmd(p, "summon iron_golem 190 -60 421 {PersistenceRequired:1b}");
                    next(4);
                }
            }
            case 4 -> { // seven shots of one colour on the golem
                Entity g = golem(mc);
                if (g != null) aim(p, g.getBoundingBox().getCenter());
                if (timer > 12 && timer % 11 == 0 && fired < 7 && g != null) {
                    fire(mc);
                    fired++;
                }
                if (MiniCinematic.active()) next(5);
                else if (fired >= 7 && timer > 12 + 7 * 11 + 40) fail(Round.of(colour) + " mini finale did not start");
            }
            case 5 -> {
                int age = MiniCinematic.age();
                int hit = FinaleTimeline.miniImpact(Round.of(colour));
                int gone = FinaleTimeline.miniGone(Round.of(colour));
                int[] want = {10, 20, 28, hit - 3, hit + 2, hit + 7, hit + 14, gone + 2, gone + 14};
                if (age != lastAge) for (int a : want) if (a == age) shot(mc, String.format("mini_%d_%03d", colour, age));
                lastAge = age;
                if (!MiniCinematic.active() && !RainbowGunClient.directing() || timer > 260) {
                    Entity g = golem(mc);
                    log((g == null ? "PASS: " : "FAIL: ") + Round.of(colour) + " mini finale over, target " + (g == null ? "destroyed" : "still alive"));
                    nextColour();
                }
            }
            default -> {}
        }
    }

    private static void next(int s) {
        step = s;
        timer = 0;
        fired = 0;
    }

    private static void fail(String why) {
        log("FAIL: " + why);
        nextColour();
    }

    private static void nextColour() {
        colour++;
        lastAge = -1;
        if (colour >= Round.COUNT) {
            log("done");
            step = 0;
            Minecraft.getInstance().stop();
            return;
        }
        next(2);
    }
}

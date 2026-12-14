package com.rainbowgun.client;

import com.rainbowgun.RainbowGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Locale;

/**
 * Development only (env RG_AUTOTEST=logo): the gun on an item display in a dark closed room, full bright, HUD hidden,
 * photographed from a few angles for the project logo. Screenshots go to run/screenshots/rg_logo_*.png.
 */
@EventBusSubscriber(modid = RainbowGun.MODID, value = Dist.CLIENT)
public final class DevLogoShots {
    private static int t = -1;

    /** yaw (around up), tilt (around the view axis), roll toward the camera; degrees. */
    private static final float[][] ANGLES = {
            {0, 15, 0}, {0, 20, 0}, {12, 15, 0}, {25, 12, 8}, {35, 10, 12}, {-15, 15, 0}};

    private DevLogoShots() {}

    private static void cmd(LocalPlayer p, String c) {
        p.connection.sendCommand(c);
    }

    private static String rot(float yaw, float tilt, float roll) {
        double y = Math.toRadians(yaw), z = Math.toRadians(tilt), x = Math.toRadians(roll);
        // quaternion of yaw (Y) * tilt (Z) * roll (X)
        double cy = Math.cos(y / 2), sy = Math.sin(y / 2), cz = Math.cos(z / 2), sz = Math.sin(z / 2), cx = Math.cos(x / 2), sx = Math.sin(x / 2);
        // q = qy * qz
        double ax = 0, ay = sy, az = 0, aw = cy;          // qy
        double bx = 0, by = 0, bz = sz, bw = cz;          // qz
        double qx = aw * bx + ax * bw + ay * bz - az * by;
        double qy = aw * by - ax * bz + ay * bw + az * bx;
        double qz = aw * bz + ax * by - ay * bx + az * bw;
        double qw = aw * bw - ax * bx - ay * by - az * bz;
        // q = q * qx
        double rx = qw * sx + qx * cx, ry = qy * cx + qz * sx, rz = qz * cx - qy * sx, rw = qw * cx - qx * sx;
        return String.format(Locale.ROOT, "[%ff,%ff,%ff,%ff]", rx, ry, rz, rw);
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (!"logo".equals(AutoTestFlag.SCENARIO)) return;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        if (mc.player == null || mc.level == null) {
            t = -1;
            return;
        }
        t++;
        LocalPlayer p = mc.player;
        if (t == 30) {
            System.out.println("[AUTOTEST] logo: setting up");
            mc.getWindow().setWindowed(1600, 900);
            mc.options.fov().set(40);
            cmd(p, "gamemode creative");
            cmd(p, "difficulty peaceful");
            cmd(p, "time set 18000");
            cmd(p, "kill @e[type=!player]");
            cmd(p, "fill 180 -53 400 201 -40 426 black_concrete hollow");
            cmd(p, "tp @s 190.5 -52 408.5 0 0");
            cmd(p, "clear @s");
        }
        if (t == 50) {
            cmd(p, "summon item_display 190.5 -50.38 414.5 {Tags:[\"rglogo\"],item:{id:\"rainbowgun:rainbow_gun\",count:1},"
                    + "item_display:\"fixed\",brightness:{sky:15,block:15},view_range:4f}");
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        }
        int base = 80, every = 30;
        int i = (t - base) / every, k = (t - base) % every;
        if (t >= base && i < ANGLES.length) {
            if (k == 0) {
                float[] a = ANGLES[i];
                cmd(p, "data merge entity @e[tag=rglogo,limit=1] {transformation:{left_rotation:" + rot(a[0], a[1], a[2])
                        + ",right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[4.6f,4.6f,4.6f]}}");
            }
            if (k == 20) {
                Screenshot.grab(mc.gameDirectory, "rg_logo_" + i + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
                System.out.println("[AUTOTEST] screenshot logo_" + i);
            }
        }
        if (t == base + ANGLES.length * every + 20) {
            System.out.println("[AUTOTEST] done");
            mc.stop();
        }
    }
}

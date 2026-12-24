package com.rainbowgun.client;

import com.rainbowgun.Round;
import com.rainbowgun.client.fx.FxManager;
import com.rainbowgun.client.fx.ShotFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Development only (env RG_AUTOTEST=trails): the trail of every round as the shooter sees it, then from the side
 * by day and by night. Screenshots go to run/screenshots/rg_*.png.
 */
public final class DevTrailTest {
    private static final int START = 80, EACH = 28;
    private static final String[] VIEWS = {"eye", "day", "night"};
    private static int t = -1;

    private DevTrailTest() {}

    private static void cmd(LocalPlayer p, String c) {
        p.connection.sendCommand(c);
    }

    private static void look(LocalPlayer p, float yaw, float pitch) {
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.yRotO = yaw;
        p.xRotO = pitch;
        p.setYHeadRot(yaw);
    }

    static void tick() {
        if (!"trails".equals(AutoTestFlag.SCENARIO)) return;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        if (mc.player == null || mc.level == null) {
            t = -1;
            return;
        }
        t++;
        LocalPlayer p = mc.player;
        if (t == 30) for (String c : new String[]{"gamemode creative", "tp @s 190 -60 410 0 0", "time set 6000", "weather clear", "gamerule spawn_mobs false"}) cmd(p, c);
        if (t == 50) for (String c : new String[]{"kill @e[type=!player]", "fill 170 -61 400 210 -61 440 grass_block", "fill 170 -60 400 210 -45 440 air",
                "fill 184 -60 424 196 -55 424 stone_bricks", "item replace entity @s hotbar.0 with rainbowgun:rainbow_gun"}) cmd(p, c);
        if (t < START) return;
        int shot = (t - START) / EACH, tick = (t - START) % EACH, view = shot / Round.COUNT, colour = shot % Round.COUNT;
        if (view >= VIEWS.length) {
            System.out.println("[AUTOTEST] PASS: every trail drawn");
            t = -1;
            mc.stop();
            return;
        }
        if (view == 0) look(p, 0, 0);
        else look(p, -90, 5);
        if (tick == 0 && colour == 0 && view > 0) {
            cmd(p, "tp @s 184.5 -60 417 -90 5");
            cmd(p, view == 1 ? "time set 6000" : "time set 18000");
        }
        if (tick == 6) shoot(mc, view, colour);
        for (int after : new int[]{2, 5, 10, 17}) if (tick == 6 + after) shot(mc, VIEWS[view] + "_" + colour + "_" + String.format("%02d", after));
    }

    private static void shoot(Minecraft mc, int view, int colour) {
        if (view == 0) AutoTestFlag.press(mc.options.keyUse);
        else FxManager.add(new ShotFx(-1, new Vec3(190, -58.4, 411), new Vec3(190, -58.4, 424), Round.of(colour), true));
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "rg_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}

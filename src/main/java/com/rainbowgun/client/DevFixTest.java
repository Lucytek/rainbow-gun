package com.rainbowgun.client;

import com.rainbowgun.RainbowGun;
import com.rainbowgun.client.mini.MiniCinematic;
import com.rainbowgun.net.GunActionPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Set;

/**
 * Development only (env RG_AUTOTEST=details): the inventory icon, a reload that leaves chambers empty, every round
 * on a spotted horse, then one-colour chains on targets with little health (they must live until their finale).
 * Screenshots go to run/screenshots/rg_*.png.
 */
@EventBusSubscriber(modid = RainbowGun.MODID, value = Dist.CLIENT)
public final class DevFixTest {
    /** Creamy horse with black dots. */
    private static final String HORSE = "horse 190 -60 416 {NoAI:1b,Tame:1b,Variant:1025,Rotation:[70f,0f],equipment:{saddle:{id:\"minecraft:saddle\"}}}";
    private static final String CHICKEN = "chicken 190 -60 415 {NoAI:1b}";
    /** One-colour chains to play: target, round. */
    private static final Object[][] CHAINS = {{HORSE, 6}, {CHICKEN, 6}, {CHICKEN, 0}};
    private static final Set<Integer> RELOAD_SHOTS = Set.of(11, 13, 15, 17, 19, 23, 26, 50);
    private static final Set<Integer> FINALE_SHOTS = Set.of(8, 14, 20, 26, 32, 38, 44, 48, 58);

    private static int t = -1, chain = -1, timer, lastAge = -1;
    private static boolean started;

    private DevFixTest() {}

    private static void log(String s) {
        System.out.println("[AUTOTEST] " + s);
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "rg_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }

    private static void cmd(LocalPlayer p, String c) {
        p.connection.sendCommand(c);
    }

    private static void fire(Minecraft mc) {
        KeyMapping.click(mc.options.keyUse.getKey());
    }

    private static void giveGun(LocalPlayer p, String drum) {
        cmd(p, "item replace entity @s hotbar.0 with rainbowgun:rainbow_gun[rainbowgun:drum=" + drum + "]");
    }

    private static LivingEntity target(Minecraft mc) {
        for (Entity e : mc.level.entitiesForRendering())
            if (e instanceof LivingEntity le && !(e instanceof Player) && le.isAlive() && e.distanceTo(mc.player) < 30 && !e.isInvisible()) return le;
        return null;
    }

    private static void aim(LocalPlayer p, Vec3 at) {
        Vec3 d = at.subtract(p.getEyePosition());
        look(p, (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90,
                (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG));
    }

    private static void look(LocalPlayer p, float yaw, float pitch) {
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.yRotO = yaw;
        p.xRotO = pitch;
        p.setYHeadRot(yaw);
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (!"details".equals(AutoTestFlag.SCENARIO)) return;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        if (mc.player == null || mc.level == null) {
            t = -1;
            return;
        }
        t++;
        LocalPlayer p = mc.player;
        if (t == 30) {
            log("in world, setting up (details)");
            for (String c : new String[]{"gamemode creative", "tp @s 190 -60 410 0 0", "time set 6000", "weather clear", "gamerule spawn_mobs false"}) cmd(p, c);
        }
        if (t == 50) {
            // the arena is loaded now
            for (String c : new String[]{"kill @e[type=!player]", "fill 170 -63 400 210 -62 440 dirt", "fill 170 -61 400 210 -61 440 grass_block",
                    "fill 170 -60 400 210 -45 440 air", "fill 170 -44 400 210 -29 440 air", "fill 170 -28 400 210 -13 440 air",
                    "gamemode survival", "clear @s", "effect give @s night_vision infinite 0 true"}) cmd(p, c);
            giveGun(p, "[0,1,2,3,4,5,6]");
            p.getInventory().setSelectedSlot(0);
        }
        // the icon, in the hotbar and in the inventory
        if (t == 60) KeyMapping.click(mc.options.keyInventory.getKey());
        if (t == 72) shot(mc, "icon");
        if (t == 74) p.closeContainer();

        // empty the drum, then reload with two rounds only: five chambers stay empty
        if (t >= 80 && t < 150) look(p, 0, -50);
        if (t >= 84 && t <= 84 + 6 * 8 && (t - 84) % 8 == 0) fire(mc);
        if (t == 140) cmd(p, "give @s rainbowgun:bullet_violet 2");
        if (t == 150) {
            look(p, 0, 10);
            ClientPacketDistributor.sendToServer(new GunActionPayload(GunActionPayload.RELOAD));
        }
        if (RELOAD_SHOTS.contains(t - 150)) shot(mc, String.format("reload_%02d", t - 150));
        if (t == 226) ClientPacketDistributor.sendToServer(new GunActionPayload(GunActionPayload.INSPECT));
        if (t == 226 + 28 || t == 226 + 45 || t == 226 + 62) shot(mc, "inspect_" + (t - 226));

        // rounds red to indigo on a spotted horse
        if (t == 330) {
            giveGun(p, "[0,1,2,3,4,5,6]");
            cmd(p, "summon " + HORSE);
        }
        LivingEntity target = target(mc);
        if (t > 332 && target != null && !RainbowGunClient.directing()) aim(p, target.getBoundingBox().getCenter());
        if (t == 345) shot(mc, "horse_before");
        if (t >= 350 && t < 350 + 6 * 16) {
            int i = (t - 350) / 16, k = (t - 350) % 16;
            if (k == 0) fire(mc);
            if (k == 5 || k == 13) shot(mc, "horse_" + i + "_" + k);
        }
        if (t == 450) nextChain(p);
        if (chain >= 0) playChain(mc, p, target);
    }

    private static void nextChain(LocalPlayer p) {
        chain++;
        timer = 0;
        lastAge = -1;
        started = false;
        if (chain >= CHAINS.length) {
            log("done");
            chain = -1;
            Minecraft.getInstance().stop();
            return;
        }
        int r = (int) CHAINS[chain][1];
        cmd(p, "kill @e[type=!player]");
        giveGun(p, java.util.Collections.nCopies(7, r).toString().replace(" ", ""));
    }

    private static void playChain(Minecraft mc, LocalPlayer p, LivingEntity target) {
        timer++;
        // after the dead ones are gone
        if (timer == 30) cmd(p, "summon " + CHAINS[chain][0]);
        if (timer >= 45 && timer <= 45 + 6 * 9 && (timer - 45) % 9 == 0) {
            log("chain " + chain + " shot " + (timer - 45) / 9 + " health " + (target == null ? "DEAD" : target.getHealth()));
            fire(mc);
        }
        if (MiniCinematic.active() && !started) {
            started = true;
            log("PASS: chain " + chain + " finale started");
        }
        int age = MiniCinematic.age();
        if (started && MiniCinematic.active() && age != lastAge && FINALE_SHOTS.contains(age)) shot(mc, String.format("chain%d_%02d", chain, age));
        lastAge = age;
        if (started && !RainbowGunClient.directing() && !MiniCinematic.active() || timer > 260) {
            log((started && target == null ? "PASS" : "FAIL") + ": chain " + chain + " over, target " + (target == null ? "gone" : "still there"));
            nextChain(p);
        }
    }
}

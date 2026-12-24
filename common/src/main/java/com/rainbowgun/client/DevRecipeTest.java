package com.rainbowgun.client;

import com.rainbowgun.RainbowGun;
import com.rainbowgun.Round;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.util.ArrayList;
import java.util.List;

/**
 * Development only (env RG_AUTOTEST=recipes): lays out every recipe of the mod on a real crafting table and checks
 * what comes out. Screenshots go to run/screenshots/rg_recipe_*.png.
 */
final class DevRecipeTest {
    private static final BlockPos TABLE = new BlockPos(190, -60, 412);
    private static final int START = 60, EACH = 20;
    private static final List<String> RECIPES = new ArrayList<>(List.of("rainbow_gun"));
    static {
        for (Round r : Round.values()) RECIPES.add("bullet_" + r.id);
    }
    private static int t = -1;

    private DevRecipeTest() {}

    static void tick() {
        if (!"recipes".equals(AutoTestFlag.SCENARIO)) return;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        t++;
        if (t == 30) for (String c : new String[]{"gamemode survival", "tp @s 190 -60 410 0 30", "time set 6000", "gamerule spawn_mobs false",
                "setblock 190 -60 412 crafting_table"}) mc.player.connection.sendCommand(c);
        if (t < START) return;
        int i = (t - START) / EACH, tick = (t - START) % EACH;
        if (i >= RECIPES.size()) {
            System.out.println("[AUTOTEST] done");
            mc.stop();
            return;
        }
        String name = RECIPES.get(i);
        if (tick == 0) onServer(mc, DevRecipeTest::openTable);
        if (tick == 5) onServer(mc, player -> layOut(player, name));
        if (tick == 14) check(mc, name);
        if (tick == 15) Screenshot.grab(mc.gameDirectory, "rg_recipe_" + i + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }

    private static void onServer(Minecraft mc, java.util.function.Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }

    private static void openTable(ServerPlayer player) {
        player.closeContainer();
        player.getInventory().clearContent();
        player.openMenu(new SimpleMenuProvider((id, inventory, p) ->
                new CraftingMenu(id, inventory, ContainerLevelAccess.create(player.level(), TABLE)), Component.translatable("container.crafting")));
    }

    private static void layOut(ServerPlayer player, String name) {
        var holder = player.level().getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, RainbowGun.id(name)));
        if (holder.isEmpty() || !(holder.get().value() instanceof ShapedRecipe recipe)) {
            System.out.println("[AUTOTEST] FAIL: recipe " + name + " not loaded");
            return;
        }
        var ingredients = recipe.getIngredients();
        for (int k = 0; k < ingredients.size(); k++) {
            int slot = 1 + k / recipe.getWidth() * 3 + k % recipe.getWidth();
            ingredients.get(k).ifPresent(in -> player.containerMenu.getSlot(slot).set(new ItemStack(in.items().findFirst().orElseThrow())));
        }
    }

    private static void check(Minecraft mc, String name) {
        ItemStack out = mc.player.containerMenu.getSlot(0).getItem();
        boolean ok = out.typeHolder().is(RainbowGun.id(name));
        System.out.println("[AUTOTEST] " + (ok ? "PASS: " : "FAIL: ") + name + " -> " + out);
    }
}

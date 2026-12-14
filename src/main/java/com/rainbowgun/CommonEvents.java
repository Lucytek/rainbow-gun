package com.rainbowgun;

import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = RainbowGun.MODID)
public final class CommonEvents {
    private CommonEvents() {}

    private static boolean holding(Player player) {
        return player.getMainHandItem().getItem() instanceof RainbowGunItem;
    }

    /** F inspects the revolver instead of swapping hands while the gun is in the main hand. */
    @SubscribeEvent
    static void noSwapWhileHolding(LivingSwapItemsEvent.Hands event) {
        if (event.getEntity().getMainHandItem().getItem() instanceof RainbowGunItem) event.setCanceled(true);
    }

    /** The revolver only shoots: left click never hits with it... */
    @SubscribeEvent
    static void noMelee(AttackEntityEvent event) {
        if (holding(event.getEntity())) event.setCanceled(true);
    }

    /** ...and never breaks blocks. */
    @SubscribeEvent
    static void noMining(PlayerInteractEvent.LeftClickBlock event) {
        if (holding(event.getEntity())) event.setCanceled(true);
    }
}

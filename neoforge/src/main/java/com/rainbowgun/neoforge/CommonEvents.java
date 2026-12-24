package com.rainbowgun.neoforge;

import com.rainbowgun.RainbowGun;
import com.rainbowgun.RainbowGunItem;
import com.rainbowgun.Scheduler;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = RainbowGun.MODID)
final class CommonEvents {
    private CommonEvents() {}

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        Scheduler.tick();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        Scheduler.clear();
    }

    /** F inspects the revolver instead of swapping hands while the gun is in the main hand. */
    @SubscribeEvent
    static void noSwapWhileHolding(LivingSwapItemsEvent.Hands event) {
        if (RainbowGunItem.heldBy(event.getEntity())) event.setCanceled(true);
    }

    /** The revolver only shoots: left click never hits with it... */
    @SubscribeEvent
    static void noMelee(AttackEntityEvent event) {
        if (RainbowGunItem.heldBy(event.getEntity())) event.setCanceled(true);
    }

    /** ...and never breaks blocks. */
    @SubscribeEvent
    static void noMining(PlayerInteractEvent.LeftClickBlock event) {
        if (RainbowGunItem.heldBy(event.getEntity())) event.setCanceled(true);
    }
}

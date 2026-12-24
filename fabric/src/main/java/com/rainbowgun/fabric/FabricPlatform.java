package com.rainbowgun.fabric;

import com.rainbowgun.PrismMarks;
import com.rainbowgun.RainbowGun;
import com.rainbowgun.RainbowGunItem;
import com.rainbowgun.platform.Platform;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;

public final class FabricPlatform implements Platform {
    private static final AttachmentType<PrismMarks> MARKS = AttachmentRegistry.create(RainbowGun.id("prism_marks"),
            b -> b.persistent(PrismMarks.CODEC.codec()).syncWith(PrismMarks.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** Fabric registers at once: the value exists as soon as this returns. */
    @Override
    @SuppressWarnings("unchecked")
    public <R, T extends R> Supplier<T> register(ResourceKey<Registry<R>> registry, String name, Supplier<T> value) {
        Registry<R> target = (Registry<R>) BuiltInRegistries.REGISTRY.getValue(registry.identifier());
        T registered = Registry.register(target, RainbowGun.id(name), value.get());
        return () -> registered;
    }

    @Override
    public RainbowGunItem createGun(Item.Properties properties) {
        return new RainbowGunItem(properties) {
            /** Firing or reloading changes the drum data; the gun must stay in hand, not be lowered and raised again. */
            @Override
            public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
                return false;
            }
        };
    }

    @Override
    public CreativeModeTab.Builder createTab() {
        return FabricCreativeModeTab.builder();
    }

    @Override
    public PrismMarks marks(LivingEntity entity) {
        return entity.getAttachedOrElse(MARKS, PrismMarks.EMPTY);
    }

    @Override
    public void setMarks(LivingEntity entity, PrismMarks marks) {
        entity.setAttached(MARKS, marks);
    }

    @Override
    public void send(ServerPlayer player, CustomPacketPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }

    @Override
    public void sendToTrackingAndSelf(ServerPlayer player, CustomPacketPayload payload) {
        send(player, payload);
        for (ServerPlayer other : PlayerLookup.tracking(player)) if (other != player) send(other, payload);
    }
}

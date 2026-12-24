package com.rainbowgun.neoforge;

import com.rainbowgun.PrismMarks;
import com.rainbowgun.RainbowGun;
import com.rainbowgun.RainbowGunItem;
import com.rainbowgun.platform.Platform;
import net.minecraft.core.Registry;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public final class NeoForgePlatform implements Platform {
    private static final Map<ResourceKey<?>, DeferredRegister<?>> REGISTERS = new HashMap<>();
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, RainbowGun.MODID);
    private static final Supplier<AttachmentType<PrismMarks>> MARKS = ATTACHMENTS.register("prism_marks",
            () -> AttachmentType.builder(() -> PrismMarks.EMPTY).serialize(PrismMarks.CODEC).sync(PrismMarks.STREAM_CODEC).build());

    /** NeoForge fills the registries later, on its own events. */
    static void registerAll(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        for (DeferredRegister<?> register : REGISTERS.values()) register.register(modBus);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <R, T extends R> Supplier<T> register(ResourceKey<Registry<R>> registry, String name, Supplier<T> value) {
        var register = (DeferredRegister<R>) REGISTERS.computeIfAbsent(registry, k -> DeferredRegister.create(registry, RainbowGun.MODID));
        return register.register(name, value);
    }

    @Override
    public RainbowGunItem createGun(Item.Properties properties) {
        return new RainbowGunItem(properties) {
            /** Firing or reloading changes the drum data; the gun must stay in hand, not be lowered and raised again. */
            @Override
            public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
                return slotChanged || !newStack.is(this);
            }
        };
    }

    @Override
    public CreativeModeTab.Builder createTab() {
        return CreativeModeTab.builder().withTabsBefore(CreativeModeTabs.COMBAT);
    }

    @Override
    public PrismMarks marks(LivingEntity entity) {
        return entity.hasData(MARKS) ? entity.getData(MARKS) : PrismMarks.EMPTY;
    }

    @Override
    public void setMarks(LivingEntity entity, PrismMarks marks) {
        entity.setData(MARKS, marks);
        entity.syncData(MARKS);
    }

    @Override
    public void send(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    @Override
    public void sendToTrackingAndSelf(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, payload);
    }
}

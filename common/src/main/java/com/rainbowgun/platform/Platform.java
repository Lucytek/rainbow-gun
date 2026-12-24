package com.rainbowgun.platform;

import com.rainbowgun.PrismMarks;
import com.rainbowgun.RainbowGunItem;
import net.minecraft.core.Registry;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;

import java.util.ServiceLoader;
import java.util.function.Supplier;

/** What NeoForge and Fabric do differently. Each of them ships its own implementation (META-INF/services). */
public interface Platform {
    Platform INSTANCE = ServiceLoader.load(Platform.class, Platform.class.getClassLoader()).findFirst().orElseThrow();

    /** Registers a value; it can be read from the supplier once the registries are filled. */
    <R, T extends R> Supplier<T> register(ResourceKey<Registry<R>> registry, String name, Supplier<T> value);

    /** The revolver, which must stay still in hand when its data changes: the hook for that has another name on each loader. */
    RainbowGunItem createGun(Item.Properties properties);

    CreativeModeTab.Builder createTab();

    /** The rounds that have hit an entity. Saved with it and known to the clients that see it. */
    PrismMarks marks(LivingEntity entity);

    void setMarks(LivingEntity entity, PrismMarks marks);

    void send(ServerPlayer player, CustomPacketPayload payload);

    void sendToTrackingAndSelf(ServerPlayer player, CustomPacketPayload payload);
}

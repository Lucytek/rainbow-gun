package com.rainbowgun;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.rainbowgun.platform.Platform;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import org.slf4j.Logger;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/** Everything the mod adds to the game. The order matters: the gun needs its data types, the tab needs the items. */
public final class RainbowGun {
    public static final String MODID = "rainbowgun";
    public static final Logger LOGGER = LogUtils.getLogger();

    /** How many rounds of the drum have been fired (0 = full drum, 7 = empty). */
    public static final Supplier<DataComponentType<Integer>> SHOTS =
            component("shots", b -> b.persistent(Codec.intRange(0, Round.COUNT)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** What each chamber holds (see {@link Drum}). */
    public static final Supplier<DataComponentType<List<Integer>>> DRUM =
            component("drum", b -> b.persistent(Codec.intRange(Drum.EMPTY, Drum.SPENT).listOf(Round.COUNT, Round.COUNT))
                    .networkSynchronized(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(Round.COUNT))));
    /** Ammo mode chosen with V: -1 rainbow, 0-6 one colour. */
    public static final Supplier<DataComponentType<Integer>> MODE =
            component("ammo_mode", b -> b.persistent(Codec.intRange(-1, Round.COUNT - 1)).networkSynchronized(ByteBufCodecs.VAR_INT));

    // Synthesised by tools/GenSounds.java (see assets/rainbowgun/sounds.json)
    public static final Supplier<SoundEvent> GUN_SHOT = sound("gun.shot");
    public static final Supplier<SoundEvent> GUN_DRY = sound("gun.dry");
    public static final Supplier<SoundEvent> GUN_OPEN = sound("gun.open");
    public static final Supplier<SoundEvent> GUN_CLOSE = sound("gun.close");
    public static final Supplier<SoundEvent> GUN_EJECT = sound("gun.eject");
    public static final Supplier<SoundEvent> GUN_INSERT = sound("gun.insert");
    public static final Supplier<SoundEvent> GUN_SPIN = sound("gun.spin");
    public static final Supplier<SoundEvent> GUN_CLICK = sound("gun.click");
    public static final Supplier<SoundEvent> FX_ZAP = sound("fx.zap");
    public static final Supplier<SoundEvent> FX_RISE = sound("fx.rise");
    public static final Supplier<SoundEvent> FX_FALL = sound("fx.fall");
    public static final Supplier<SoundEvent> FX_IMPACT = sound("fx.impact");
    public static final Supplier<SoundEvent> FX_CHOIR = sound("fx.choir");

    public static final Supplier<RainbowGunItem> RAINBOW_GUN = item("rainbow_gun", p -> Platform.INSTANCE.createGun(
            p.stacksTo(1).component(SHOTS.get(), 0).component(DRUM.get(), Drum.RAINBOW).component(MODE.get(), Drum.MODE_RAINBOW)));

    public static final Map<Round, Supplier<Item>> BULLETS = new EnumMap<>(Round.class);
    static {
        for (Round r : Round.values())
            BULLETS.put(r, item("bullet_" + r.id, p -> new Item(p.stacksTo(64))));
    }

    public static final Supplier<CreativeModeTab> TAB = Platform.INSTANCE.register(Registries.CREATIVE_MODE_TAB, "rainbow_gun", () -> Platform.INSTANCE.createTab()
            .title(Component.translatable("itemGroup.rainbowgun"))
            .icon(() -> BULLETS.get(Round.RED).get().getDefaultInstance())
            .displayItems((params, out) -> {
                out.accept(RAINBOW_GUN.get());
                for (Round r : Round.values()) out.accept(BULLETS.get(r).get());
            }).build());

    private RainbowGun() {}

    /** Called by each loader at startup: loading this class is what registers everything above. */
    public static void init() {}

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    private static <T> Supplier<DataComponentType<T>> component(String name, UnaryOperator<DataComponentType.Builder<T>> setup) {
        return Platform.INSTANCE.register(Registries.DATA_COMPONENT_TYPE, name, () -> setup.apply(DataComponentType.builder()).build());
    }

    private static Supplier<SoundEvent> sound(String name) {
        return Platform.INSTANCE.register(Registries.SOUND_EVENT, name, () -> SoundEvent.createVariableRangeEvent(id(name)));
    }

    private static <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> create) {
        return Platform.INSTANCE.register(Registries.ITEM, name,
                () -> create.apply(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(name)))));
    }
}

package com.rainbowgun;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.rainbowgun.net.FinaleImpactPayload;
import com.rainbowgun.net.FinalePayload;
import com.rainbowgun.net.FxPayload;
import com.rainbowgun.net.GunActionPayload;
import com.rainbowgun.net.GunAnimPayload;
import com.rainbowgun.net.MiniFinalePayload;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Mod(RainbowGun.MODID)
public class RainbowGun {
    public static final String MODID = "rainbowgun";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);

    /** How many rounds of the drum have been fired (0 = full drum, 7 = empty). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SHOTS =
            COMPONENTS.registerComponentType("shots", b -> b.persistent(Codec.intRange(0, Round.COUNT)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** What each chamber holds (see {@link Drum}). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<Integer>>> DRUM =
            COMPONENTS.registerComponentType("drum", b -> b.persistent(Codec.intRange(Drum.EMPTY, Drum.SPENT).listOf(Round.COUNT, Round.COUNT))
                    .networkSynchronized(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(Round.COUNT))));
    /** Ammo mode chosen with V: -1 rainbow, 0-6 one colour. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MODE =
            COMPONENTS.registerComponentType("ammo_mode", b -> b.persistent(Codec.intRange(-1, Round.COUNT - 1)).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final Supplier<AttachmentType<PrismMarks>> MARKS = ATTACHMENTS.register("prism_marks",
            () -> AttachmentType.builder(() -> PrismMarks.EMPTY).serialize(PrismMarks.CODEC).sync(PrismMarks.STREAM_CODEC).build());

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

    public static final DeferredItem<RainbowGunItem> RAINBOW_GUN = ITEMS.registerItem("rainbow_gun", RainbowGunItem::new,
            p -> p.stacksTo(1).component(SHOTS.get(), 0).component(DRUM.get(), Drum.RAINBOW).component(MODE.get(), Drum.MODE_RAINBOW));

    public static final Map<Round, DeferredItem<Item>> BULLETS = new EnumMap<>(Round.class);
    static {
        for (Round r : Round.values())
            BULLETS.put(r, ITEMS.registerSimpleItem("bullet_" + r.id, p -> p.stacksTo(64)));
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("rainbow_gun", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.rainbowgun"))
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> BULLETS.get(Round.RED).get().getDefaultInstance())
            .displayItems((params, out) -> {
                out.accept(RAINBOW_GUN.get());
                for (Round r : Round.values()) out.accept(BULLETS.get(r).get());
            }).build());

    public RainbowGun(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        TABS.register(modBus);
        SOUNDS.register(modBus);
        modBus.addListener(RainbowGun::registerPayloads);
    }

    private static Supplier<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id(name)));
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar reg = event.registrar("2");
        reg.playToServer(GunActionPayload.TYPE, GunActionPayload.STREAM_CODEC, GunActionPayload::handle);
        reg.playToClient(GunAnimPayload.TYPE, GunAnimPayload.STREAM_CODEC, (p, ctx) -> ClientBridge.onGunAnim.accept(p));
        reg.playToClient(FxPayload.TYPE, FxPayload.STREAM_CODEC, (p, ctx) -> ClientBridge.onFx.accept(p));
        reg.playToClient(FinalePayload.TYPE, FinalePayload.STREAM_CODEC, (p, ctx) -> ClientBridge.onFinale.accept(p));
        reg.playToClient(FinaleImpactPayload.TYPE, FinaleImpactPayload.STREAM_CODEC, (p, ctx) -> ClientBridge.onFinaleImpact.accept(p));
        reg.playToClient(MiniFinalePayload.TYPE, MiniFinalePayload.STREAM_CODEC, (p, ctx) -> ClientBridge.onMiniFinale.accept(p));
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}

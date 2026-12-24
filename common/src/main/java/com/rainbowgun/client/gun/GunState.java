package com.rainbowgun.client.gun;

import com.rainbowgun.Drum;
import com.rainbowgun.RainbowGunItem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Everything the renderer needs for one frame of one gun: cylinder position and what each chamber holds
 * ({@link Drum}), where it is drawn, the running animation and its time in ticks (with partial tick),
 * plus a clock for idle glow.
 */
public record GunState(int shots, int[] drum, boolean firstPerson, boolean inHand, GunAnims.@Nullable Anim anim, float time, float clock) {
    public static final GunState STATIC = new GunState(0, Drum.RAINBOW.stream().mapToInt(Integer::intValue).toArray(), false, false, null, 0, 0);

    public static GunState capture(ItemStack stack, ItemDisplayContext ctx, @Nullable ItemOwner owner) {
        Minecraft mc = Minecraft.getInstance();
        int shots = RainbowGunItem.shots(stack);
        boolean fp = ctx.firstPerson();
        boolean hand = fp || ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        long now = mc.level != null ? mc.level.getGameTime() : 0;
        GunAnims.Anim anim = null;
        float t = 0;
        LivingEntity holder = owner != null ? owner.asLivingEntity() : null;
        if (hand && holder != null) {
            anim = GunAnims.get(holder.getId(), now);
            if (anim != null) t = (now - anim.start()) + partial;
        }
        return new GunState(shots, Drum.get(stack), fp, hand, anim, t, now + partial);
    }
}

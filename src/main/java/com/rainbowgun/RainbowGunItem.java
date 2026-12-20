package com.rainbowgun;

import com.rainbowgun.effect.PrismEffects;
import com.rainbowgun.net.GunAnimPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The revolver. Right click fires the next round of the drum (red first, violet last),
 * R reloads round by round, F inspects. Left click does nothing. The model and every animation
 * are drawn by the client ({@code client.gun}), driven by {@link GunAnimPayload}.
 */
public class RainbowGunItem extends Item {
    public static final int FIRE_COOLDOWN = 6;

    public RainbowGunItem(Properties properties) {
        super(properties);
    }

    public static int shots(ItemStack stack) {
        return stack.getOrDefault(RainbowGun.SHOTS.get(), 0);
    }

    @Override
    public boolean canDestroyBlock(ItemStack stack, BlockState state, Level level, BlockPos pos, LivingEntity entity) {
        return false;
    }

    /** Firing or reloading changes the drum data; the gun must stay in hand, not be lowered and raised again. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !newStack.is(this);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int shots = shots(stack);
        if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;

        int[] drum = Drum.get(stack);
        int chamber = Drum.next(drum, shots);
        if (chamber < 0) {
            if (level instanceof ServerLevel) {
                player.sendOverlayMessage(Component.translatable("message.rainbowgun.empty").withStyle(ChatFormatting.GRAY));
                sound(player, RainbowGun.GUN_DRY, 0.9f, 1f);
            }
            player.getCooldowns().addCooldown(stack, 8);
            return InteractionResult.FAIL;
        }

        Round round = Round.of(drum[chamber]);
        // a drum of one colour only (what is left of it, plus the spent casings): its 7 hits make a mini finale
        int mono = round.ordinal();
        for (int v : drum) if (v != mono && v != Drum.SPENT) mono = -1;
        int param = GunAnimPayload.fireParam(chamber, round.ordinal());
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            drum[chamber] = Drum.SPENT;
            Drum.set(stack, drum);
            stack.set(RainbowGun.SHOTS.get(), chamber + 1);
            anim(serverPlayer, GunAnimPayload.FIRE, param);
            PrismEffects.fire(serverLevel, serverPlayer, round, mono >= 0 ? chamber : -1);
        } else if (level.isClientSide()) {
            ClientBridge.onLocalShot.accept(param);
        }
        player.getCooldowns().addCooldown(stack, FIRE_COOLDOWN);
        return InteractionResult.CONSUME;
    }

    /** V: rainbow -> red -> ... -> violet -> rainbow. R then reloads in that mode. */
    public void cycleMode(ServerPlayer player, ItemStack stack) {
        int mode = Drum.mode(stack) + 1;
        if (mode >= Round.COUNT) mode = Drum.MODE_RAINBOW;
        stack.set(RainbowGun.MODE.get(), mode);
        player.sendOverlayMessage(modeName(mode));
        sound(player, RainbowGun.GUN_CLICK, 0.7f, 1.3f);
        if (mode >= 0) sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, Round.of(mode).pitch * 1.4f);
        else for (Round r : Round.values()) Scheduler.later(r.ordinal(), () -> sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 0.3f, r.pitch * 1.4f));
    }

    private static Component modeName(int mode) {
        var name = Component.empty();
        if (mode < 0) {
            String s = Component.translatable("mode.rainbowgun.rainbow").getString();
            for (int i = 0; i < s.length(); i++) name.append(Component.literal(String.valueOf(s.charAt(i))).withColor(Round.of(i * 7 / Math.max(1, s.length())).color));
        } else {
            Round r = Round.of(mode);
            name.append(Component.translatable(r.translationKey()).withColor(r.color));
        }
        return Component.translatable("message.rainbowgun.mode", name).withStyle(ChatFormatting.GRAY);
    }

    /**
     * Refills only the chambers that are spent or empty; the rounds still in the drum stay. Rainbow mode: each
     * chamber gets its own colour when all those colours are at hand, otherwise the colours you have take turns
     * (R G B R G B R). One-colour mode: only that colour. As many as you have; the rest stay empty.
     */
    public void reload(ServerPlayer player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(stack)) return;
        int[] drum = Drum.get(stack);
        int oldShots = shots(stack);
        int mode = Drum.mode(stack);
        boolean free = player.getAbilities().instabuild;
        Inventory inv = player.getInventory();

        List<Integer> open = new ArrayList<>();
        for (int j = 0; j < Round.COUNT; j++) if (!Drum.loaded(drum[j])) open.add(j);
        if (open.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.rainbowgun.full").withStyle(ChatFormatting.GRAY));
            return;
        }
        int[] have = new int[Round.COUNT];
        for (Round r : Round.values()) have[r.ordinal()] = free ? Integer.MAX_VALUE : count(inv, r);

        int[] fill = new int[Round.COUNT];
        java.util.Arrays.fill(fill, -1);
        if (mode >= 0) {
            for (int j : open) if (have[mode] > 0) { fill[j] = mode; have[mode]--; }
        } else {
            int[] need = new int[Round.COUNT];
            for (int j : open) need[j]++;
            boolean all = true;
            for (int c = 0; c < Round.COUNT; c++) if (need[c] > have[c]) all = false;
            if (all) {
                for (int j : open) { fill[j] = j; have[j]--; }
            } else {
                // the colours at hand take turns, in rainbow order
                int c = 0;
                for (int j : open) {
                    int tries = 0;
                    while (have[c] <= 0 && tries++ < Round.COUNT) c = (c + 1) % Round.COUNT;
                    if (have[c] <= 0) break;
                    fill[j] = c;
                    have[c]--;
                    c = (c + 1) % Round.COUNT;
                }
            }
        }

        int mask = 0, spentMask = 0;
        List<Integer> order = new ArrayList<>();
        for (int j = 0; j < Round.COUNT; j++) {
            if (drum[j] == Drum.SPENT) spentMask |= 1 << j;
            if (fill[j] >= 0) {
                mask |= 1 << j;
                order.add(j);
            }
        }
        if (order.isEmpty()) {
            Component what = mode >= 0 ? Component.translatable(Round.of(mode).translationKey()).withColor(Round.of(mode).color)
                    : Component.translatable("mode.rainbowgun.any");
            player.sendOverlayMessage(Component.translatable("message.rainbowgun.missing", what));
            return;
        }
        if (!free) for (int j : order) inv.getItem(find(inv, Round.of(fill[j]))).shrink(1);
        for (int j = 0; j < Round.COUNT; j++) {
            if (fill[j] >= 0) drum[j] = fill[j];
            else if (drum[j] == Drum.SPENT) drum[j] = Drum.EMPTY;   // the casings fall out anyway
        }
        int n = order.size();
        player.getCooldowns().addCooldown(stack, GunTimings.reload(n));
        anim(player, GunAnimPayload.RELOAD, GunAnimPayload.reloadParam(mask, spentMask, oldShots));
        Drum.set(stack, drum);
        stack.set(RainbowGun.SHOTS.get(), 0);

        sound(player, RainbowGun.GUN_OPEN, 0.9f, 1f);
        if (spentMask != 0) Scheduler.later(GunTimings.RELOAD_OPEN + 2, () -> sound(player, RainbowGun.GUN_EJECT, 0.9f, 1f));
        int spent = n;
        for (int i = 0; i < n; i++) {
            Round r = Round.of(fill[order.get(i)]);
            int j = i;
            Scheduler.later(GunTimings.roundSeated(j), () -> {
                sound(player, RainbowGun.GUN_INSERT, 0.9f, 0.95f + r.ordinal() * 0.03f);
                sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, r.pitch * 1.4f);
                player.sendOverlayMessage(Component.translatable("message.rainbowgun.inserted", Component.translatable(r.translationKey())).withColor(r.color));
            });
            Scheduler.later(GunTimings.roundSeated(j) + 3, () -> sound(player, RainbowGun.GUN_CLICK, 0.6f, 1.1f));
        }
        int close = GunTimings.closeStart(spent);
        Scheduler.later(close, () -> sound(player, RainbowGun.GUN_SPIN, 0.9f, 1f));
        Scheduler.later(close + 9, () -> sound(player, RainbowGun.GUN_CLOSE, 1f, 1f));
    }

    public void inspect(ServerPlayer player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(stack)) return;
        int shots = shots(stack);
        player.getCooldowns().addCooldown(stack, GunTimings.INSPECT);
        anim(player, GunAnimPayload.INSPECT, shots);
        Scheduler.later(14, () -> sound(player, RainbowGun.GUN_OPEN, 0.7f, 1.1f));
        int[] drum = Drum.get(stack);
        int k = 0;
        for (int j = 0; j < Round.COUNT; j++) {
            if (!Drum.loaded(drum[j])) continue;
            Round r = Round.of(drum[j]);
            Scheduler.later(30 + k++ * 6, () -> sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, r.pitch * 1.5f));
        }
        Scheduler.later(72, () -> sound(player, RainbowGun.GUN_SPIN, 0.8f, 1.1f));
        Scheduler.later(78, () -> sound(player, RainbowGun.GUN_CLOSE, 0.9f, 1.05f));
    }

    private static void anim(ServerPlayer player, int action, int param) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new GunAnimPayload(player.getId(), action, param));
    }

    private static int count(Inventory inv, Round r) {
        Item bullet = RainbowGun.BULLETS.get(r).get();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(bullet)) n += inv.getItem(i).getCount();
        return n;
    }

    private static int find(Inventory inv, Round r) {
        Item bullet = RainbowGun.BULLETS.get(r).get();
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(bullet)) return i;
        return -1;
    }

    private static void sound(Player player, Supplier<SoundEvent> sound, float volume, float pitch) {
        sound(player, sound.get(), volume, pitch);
    }

    private static void sound(Player player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }
}

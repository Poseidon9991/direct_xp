package com.poseidon.directxp;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Grants XP directly to a player with full Mending repair support and zero
 * {@code takeXpDelay} loss on multi-kills or stack consumption.
 */
public final class DirectXpHelper {

    private static final Map<UUID, Long> LAST_SOUND_TICK = new ConcurrentHashMap<>();

    private DirectXpHelper() {
    }

    public static void clearState() {
        LAST_SOUND_TICK.clear();
    }

    public static void grantXp(ServerPlayer player, int amount) {
        if (player == null || amount <= 0 || !player.isAlive() || player.isSpectator()) {
            return;
        }
        int remaining = amount;
        if (DirectXpConfig.MENDING_SUPPORT.get()) {
            remaining = repairMendingGear(player, remaining);
        }
        if (remaining > 0) {
            player.giveExperiencePoints(remaining);
        }
        if (DirectXpConfig.PLAY_XP_SOUND.get()) {
            long now = player.level().getGameTime();
            Long prev = LAST_SOUND_TICK.get(player.getUUID());
            if (prev == null || now - prev >= 3L) {
                LAST_SOUND_TICK.put(player.getUUID(), now);
                RandomSource rng = player.getRandom();
                float pitch = 0.75F + rng.nextFloat() * 0.40F;
                player.level().playSound(
                        null,
                        player.getX(), player.getY(), player.getZ(),
                        SoundEvents.EXPERIENCE_ORB_PICKUP,
                        SoundSource.PLAYERS,
                        0.12F,
                        pitch
                );
            }
        }
        if (DirectXpConfig.SHOW_ACTION_BAR_POPUP.get()) {
            player.displayClientMessage(
                    Component.literal("+" + amount + " XP").withStyle(ChatFormatting.GREEN),
                    true
            );
        }
    }

    private static int repairMendingGear(ServerPlayer player, int xp) {
        int remaining = xp;
        // Loop up to 8 times so large XP bursts (e.g. stack of bottles or boss kills)
        // can fully mend one damaged item and spill over to other damaged Mending gear.
        for (int pass = 0; pass < 8 && remaining > 0; pass++) {
            Map.Entry<EquipmentSlot, ItemStack> entry =
                    EnchantmentHelper.getRandomItemWith(Enchantments.MENDING, player, ItemStack::isDamaged);
            if (entry == null) {
                break;
            }
            ItemStack stack = entry.getValue();
            if (stack.isEmpty() || !stack.isDamaged()) {
                break;
            }
            float ratio = stack.getXpRepairRatio();
            if (ratio <= 0.0F) {
                break;
            }
            int maxRepair = Math.min((int) (remaining * ratio), stack.getDamageValue());
            if (maxRepair <= 0) {
                break;
            }
            stack.setDamageValue(stack.getDamageValue() - maxRepair);
            int xpSpent = (int) Math.ceil(maxRepair / ratio);
            remaining = Math.max(0, remaining - Math.max(1, xpSpent));
        }
        return remaining;
    }

    public static int rollBottleXp(RandomSource rng) {
        int min = DirectXpConfig.BOTTLE_XP_MIN.get();
        int max = DirectXpConfig.BOTTLE_XP_MAX.get();
        if (max <= min) {
            return min;
        }
        // Vanilla Bottle o' Enchanting uses 3 + rand(5) + rand(5) (triangular 3..11)
        if (min == 3 && max == 11) {
            return 3 + rng.nextInt(5) + rng.nextInt(5);
        }
        return min + rng.nextInt(max - min + 1);
    }
}

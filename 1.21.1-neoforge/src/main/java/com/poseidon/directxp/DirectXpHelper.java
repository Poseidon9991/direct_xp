package com.poseidon.directxp;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Grants XP directly to a player with full 1.21.1 data-driven Mending repair support
 * and zero {@code takeXpDelay} loss on multi-kills or stack consumption.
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
        ServerLevel sLevel = player.serverLevel();
        int remaining = xp;
        for (int pass = 0; pass < 8 && remaining > 0; pass++) {
            Optional<EnchantedItemInUse> opt = EnchantmentHelper.getRandomItemWith(
                    EnchantmentEffectComponents.REPAIR_WITH_XP, player, ItemStack::isDamaged);
            if (opt.isEmpty()) {
                break;
            }
            ItemStack stack = opt.get().itemStack();
            if (stack.isEmpty() || !stack.isDamaged()) {
                break;
            }
            int repairCap = EnchantmentHelper.modifyDurabilityToRepairFromXp(sLevel, stack, remaining);
            if (repairCap <= 0) {
                break;
            }
            int actualRepair = Math.min(repairCap, stack.getDamageValue());
            if (actualRepair <= 0) {
                break;
            }
            stack.setDamageValue(stack.getDamageValue() - actualRepair);
            int xpSpent = Math.max(1, (int) Math.ceil((double) actualRepair * remaining / repairCap));
            remaining = Math.max(0, remaining - xpSpent);
        }
        return remaining;
    }

    public static int rollBottleXp(RandomSource rng) {
        int min = DirectXpConfig.BOTTLE_XP_MIN.get();
        int max = DirectXpConfig.BOTTLE_XP_MAX.get();
        if (max <= min) {
            return min;
        }
        if (min == 3 && max == 11) {
            return 3 + rng.nextInt(5) + rng.nextInt(5);
        }
        return min + rng.nextInt(max - min + 1);
    }
}

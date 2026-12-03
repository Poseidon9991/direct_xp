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

    public static void clearPlayerState(UUID playerId) {
        LAST_SOUND_TICK.remove(playerId);
    }

    public static int scaleXp(int baseXp, double activityMultiplier, RandomSource rng) {
        if (!DirectXpConfig.xpGainEnabled || baseXp <= 0) {
            return 0;
        }
        double totalMultiplier = DirectXpConfig.globalXpMultiplier * activityMultiplier;
        if (totalMultiplier <= 0.0D) {
            return 0;
        }
        if (totalMultiplier == 1.0D) {
            return baseXp;
        }
        double scaled = baseXp * totalMultiplier;
        int whole = (int) Math.floor(scaled);
        double frac = scaled - whole;
        if (frac > 0.0D && rng.nextDouble() < frac) {
            whole++;
        }
        return whole;
    }

    public static void grantXp(ServerPlayer player, int amount) {
        if (!DirectXpConfig.xpGainEnabled || player == null || amount <= 0 || !player.isAlive() || player.isSpectator()) {
            return;
        }
        int remaining = DirectXpConfig.mendingSupport ? repairMendingGear(player, amount) : amount;
        if (remaining > 0) {
            player.giveExperiencePoints(remaining);
        }
        if (DirectXpConfig.playXpSound) {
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
        if (DirectXpConfig.showActionBarPopup) {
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
        int min = DirectXpConfig.bottleXpMin;
        int max = DirectXpConfig.bottleXpMax;
        if (max <= min) {
            return min;
        }
        if (min == 3 && max == 11) {
            return 3 + rng.nextInt(5) + rng.nextInt(5);
        }
        return min + rng.nextInt(max - min + 1);
    }
}

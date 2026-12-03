package com.poseidon.directxp;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownExperienceBottle;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DirectXpEvents {

    private static final int MAX_RECENT_ACTIONS = 128;
    private static final long ACTION_TTL_TICKS = 6L;
    private static final double DRAGON_RANGE_SQ = 160.0D * 160.0D;
    private static final double DRAGON_WINDOW_RADIUS_SQ = 28.0D * 28.0D;

    private enum XpSource {
        BOTTLE,
        MINING,
        COOKING,
        FARMING,
        FISHING,
        TRADING,
        OTHER;

        double multiplier() {
            return switch (this) {
                case BOTTLE -> DirectXpConfig.bottleXpMultiplier;
                case MINING -> DirectXpConfig.miningXpMultiplier;
                case COOKING -> DirectXpConfig.cookingXpMultiplier;
                case FARMING -> DirectXpConfig.farmingXpMultiplier;
                case FISHING -> DirectXpConfig.fishingXpMultiplier;
                case TRADING -> DirectXpConfig.tradingXpMultiplier;
                case OTHER -> DirectXpConfig.otherActivityXpMultiplier;
            };
        }
    }

    private record AttackerRecord(UUID playerId, long tick) {}
    private record ActionRecord(UUID playerId, ResourceKey<Level> dim, double x, double y, double z,
                                long tick, XpSource source, double maxDistSq) {}
    private record DragonDeathWindow(ResourceKey<Level> dim, double x, double y, double z, long untilTick) {}
    private record OrbAttribution(ServerPlayer player, double multiplier) {}

    private final Map<UUID, AttackerRecord> lastPlayerAttacker = new ConcurrentHashMap<>();
    private final Deque<ActionRecord> recentDirectActions = new ArrayDeque<>();
    private final Deque<ActionRecord> recentItemUses = new ArrayDeque<>();
    private final List<DragonDeathWindow> dragonDeathWindows = new ArrayList<>();

    // -------------------------------------------------------------------------
    // 1. Combat Attribution (melee, bows, TaCZ guns, modded projectiles, explosions, tamed pets)
    // -------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingHurt(LivingHurtEvent event) {
        if (!DirectXpConfig.enabled || !DirectXpConfig.directMobXp || event.isCanceled() || event.getAmount() <= 0.0F) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || victim instanceof Player) {
            return;
        }
        ServerPlayer attacker = resolvePlayerFromSource(event.getSource());
        if (attacker != null) {
            long now = victim.level().getGameTime();
            lastPlayerAttacker.put(victim.getUUID(), new AttackerRecord(attacker.getUUID(), now));
            if (lastPlayerAttacker.size() > 2048) {
                pruneAttackerMap(now);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLivingDeath(LivingDeathEvent event) {
        if (!DirectXpConfig.enabled) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) {
            return;
        }

        if (DirectXpConfig.directMobXp && !(victim instanceof Player)) {
            ServerPlayer killer = resolvePlayerFromSource(event.getSource());
            if (killer != null) {
                lastPlayerAttacker.put(victim.getUUID(), new AttackerRecord(killer.getUUID(), victim.level().getGameTime()));
            }
        }

        if ((DirectXpConfig.directDragonXp || !DirectXpConfig.xpGainEnabled)
                && victim instanceof EnderDragon dragon
                && victim.level() instanceof ServerLevel sLevel) {
            handleDragonDeath(dragon, sLevel);
        }
    }

    private void handleDragonDeath(EnderDragon dragon, ServerLevel level) {
        if (!DirectXpConfig.xpGainEnabled) {
            dragonDeathWindows.add(new DragonDeathWindow(
                    level.dimension(), dragon.getX(), dragon.getY(), dragon.getZ(), level.getGameTime() + 260L));
            return;
        }

        EndDragonFight fight = dragon.getDragonFight();
        boolean repeat = fight != null && fight.hasPreviouslyKilledDragon();
        int totalXp = repeat ? 500 : 12000;

        List<ServerPlayer> participants = new ArrayList<>();
        for (ServerPlayer sp : level.players()) {
            if (sp.isAlive() && !sp.isSpectator() && sp.distanceToSqr(dragon) <= DRAGON_RANGE_SQ) {
                participants.add(sp);
            }
        }
        if (!participants.isEmpty()) {
            int perPlayer = Math.max(1, (int) Math.ceil((double) totalXp / participants.size()));
            for (ServerPlayer sp : participants) {
                int scaled = DirectXpHelper.scaleXp(perPlayer, DirectXpConfig.mobKillXpMultiplier, sp.getRandom());
                DirectXpHelper.grantXp(sp, scaled);
            }
            dragonDeathWindows.add(new DragonDeathWindow(
                    level.dimension(), dragon.getX(), dragon.getY(), dragon.getZ(), level.getGameTime() + 260L));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingExperienceDrop(LivingExperienceDropEvent event) {
        if (!DirectXpConfig.enabled) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || victim instanceof Player) {
            return;
        }
        if (!DirectXpConfig.xpGainEnabled) {
            lastPlayerAttacker.remove(victim.getUUID());
            event.setCanceled(true);
            return;
        }
        if (!DirectXpConfig.directMobXp) {
            return;
        }

        int xp = event.getDroppedExperience();
        ServerPlayer killer = resolveKillerPlayer(victim, event.getAttackingPlayer());
        lastPlayerAttacker.remove(victim.getUUID());

        if (killer != null) {
            int scaled = DirectXpHelper.scaleXp(xp, DirectXpConfig.mobKillXpMultiplier, killer.getRandom());
            if (scaled > 0) {
                DirectXpHelper.grantXp(killer, scaled);
            }
            event.setCanceled(true);
        } else if (DirectXpConfig.cancelOrphanOrbs) {
            event.setCanceled(true);
        }
    }

    @Nullable
    private ServerPlayer resolveKillerPlayer(LivingEntity victim, @Nullable Player eventAttacker) {
        if (eventAttacker instanceof ServerPlayer sp && sp.isAlive() && !sp.isSpectator()) {
            return sp;
        }
        if (victim.level() instanceof ServerLevel sLevel) {
            AttackerRecord rec = lastPlayerAttacker.get(victim.getUUID());
            if (rec != null) {
                long age = sLevel.getGameTime() - rec.tick();
                if (age >= 0 && age <= DirectXpConfig.killAttributionWindowTicks) {
                    ServerPlayer sp = sLevel.getServer().getPlayerList().getPlayer(rec.playerId());
                    if (sp != null && sp.isAlive() && !sp.isSpectator()) {
                        return sp;
                    }
                }
            }
        }
        ServerPlayer fromLastDamage = resolvePlayerFromSource(victim.getLastDamageSource());
        if (fromLastDamage != null) {
            return fromLastDamage;
        }
        LivingEntity credit = victim.getKillCredit();
        return (credit instanceof ServerPlayer sp && sp.isAlive() && !sp.isSpectator()) ? sp : null;
    }

    @Nullable
    private ServerPlayer resolvePlayerFromSource(@Nullable DamageSource source) {
        if (source == null) {
            return null;
        }
        Entity cause = source.getEntity();
        if (cause instanceof ServerPlayer sp) {
            return sp;
        }
        Entity direct = source.getDirectEntity();
        if (direct instanceof ServerPlayer sp) {
            return sp;
        }
        if (direct instanceof Projectile proj && proj.getOwner() instanceof ServerPlayer sp) {
            return sp;
        }
        if (DirectXpConfig.includeTamedKills) {
            if (cause instanceof OwnableEntity own && own.getOwner() instanceof ServerPlayer sp) {
                return sp;
            }
            if (direct instanceof OwnableEntity own && own.getOwner() instanceof ServerPlayer sp) {
                return sp;
            }
        }
        return null;
    }

    // -------------------------------------------------------------------------
    // 2. Direct XP Bottles & Activity Attribution (Mining, Farming, Fishing, Cooking, Trading)
    // -------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!DirectXpConfig.enabled) {
            return;
        }
        Player player = event.getEntity();
        Level level = event.getLevel();
        ItemStack stack = event.getItemStack();

        if (!level.isClientSide && player instanceof ServerPlayer sp && !stack.isEmpty() && DirectXpConfig.interceptAllXpOrbs) {
            recordAction(recentItemUses, sp.getUUID(), level.dimension(),
                    sp.getX(), sp.getY(), sp.getZ(), level.getGameTime(), XpSource.BOTTLE, 5.5D * 5.5D);
        }

        if (!DirectXpConfig.directXpBottles || !stack.is(Items.EXPERIENCE_BOTTLE)) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));

        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            int count = (sp.isShiftKeyDown() && DirectXpConfig.sneakUseWholeStack)
                    ? stack.getCount()
                    : 1;

            if (DirectXpConfig.xpGainEnabled) {
                int totalXp = 0;
                for (int i = 0; i < count; i++) {
                    totalXp += DirectXpHelper.rollBottleXp(sp.getRandom());
                }
                int scaled = DirectXpHelper.scaleXp(totalXp, DirectXpConfig.bottleXpMultiplier, sp.getRandom());
                DirectXpHelper.grantXp(sp, scaled);
            }

            level.playSound(
                    null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.EXPERIENCE_BOTTLE_THROW,
                    SoundSource.NEUTRAL,
                    0.35F,
                    0.75F + sp.getRandom().nextFloat() * 0.35F
            );
            sp.awardStat(Stats.ITEM_USED.get(Items.EXPERIENCE_BOTTLE), count);

            if (!sp.getAbilities().instabuild) {
                stack.shrink(count);
                if (DirectXpConfig.returnGlassBottle) {
                    ItemStack bottles = new ItemStack(Items.GLASS_BOTTLE, count);
                    if (!sp.getInventory().add(bottles)) {
                        sp.drop(bottles, false);
                    }
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!DirectXpConfig.enabled || !DirectXpConfig.interceptAllXpOrbs || event.isCanceled()) {
            return;
        }
        if (event.getPlayer() instanceof ServerPlayer sp && event.getLevel() instanceof ServerLevel sLevel) {
            BlockPos pos = event.getPos();
            BlockState state = event.getState();
            XpSource source = (state.getBlock() instanceof CropBlock || state.is(BlockTags.CROPS))
                    ? XpSource.FARMING
                    : XpSource.MINING;
            recordAction(recentDirectActions, sp.getUUID(), sLevel.dimension(),
                    pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                    sLevel.getGameTime(), source, 4.5D * 4.5D);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBabyEntitySpawn(BabyEntitySpawnEvent event) {
        if (!DirectXpConfig.enabled || !DirectXpConfig.interceptAllXpOrbs || event.isCanceled()) {
            return;
        }
        Player cause = event.getCausedByPlayer();
        Mob parent = event.getParentA();
        if (cause instanceof ServerPlayer sp && parent != null && !parent.level().isClientSide) {
            recordAction(recentDirectActions, sp.getUUID(), parent.level().dimension(),
                    parent.getX(), parent.getY(), parent.getZ(),
                    parent.level().getGameTime(), XpSource.FARMING, 5.0D * 5.0D);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onItemFished(ItemFishedEvent event) {
        if (!DirectXpConfig.enabled || !DirectXpConfig.interceptAllXpOrbs || event.isCanceled()) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer sp && !sp.level().isClientSide) {
            recordAction(recentDirectActions, sp.getUUID(), sp.level().dimension(),
                    sp.getX(), sp.getY(), sp.getZ(),
                    sp.level().getGameTime(), XpSource.FISHING, 4.0D * 4.0D);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onProjectileImpact(ProjectileImpactEvent event) {
        if (!DirectXpConfig.enabled || !DirectXpConfig.interceptAllXpOrbs) {
            return;
        }
        Projectile proj = event.getProjectile();
        if (proj instanceof ThrownExperienceBottle && !proj.level().isClientSide
                && proj.getOwner() instanceof ServerPlayer sp) {
            recordAction(recentDirectActions, sp.getUUID(), proj.level().dimension(),
                    proj.getX(), proj.getY(), proj.getZ(),
                    proj.level().getGameTime(), XpSource.BOTTLE, 4.0D * 4.0D);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof ExperienceOrb orb)) {
            return;
        }
        if (!DirectXpConfig.enabled) {
            return;
        }
        Level level = event.getLevel();
        if (level.isClientSide || !(level instanceof ServerLevel sLevel)) {
            return;
        }
        if (!DirectXpConfig.xpGainEnabled) {
            event.setCanceled(true);
            return;
        }
        if (!DirectXpConfig.interceptAllXpOrbs) {
            return;
        }

        double x = orb.getX();
        double y = orb.getY();
        double z = orb.getZ();

        if (isInsideDragonWindow(sLevel, x, y, z)) {
            event.setCanceled(true);
            return;
        }

        int value = orb.getValue();
        OrbAttribution attribution = findOrbAttribution(sLevel, x, y, z);
        if (attribution != null) {
            ServerPlayer player = attribution.player();
            int scaled = DirectXpHelper.scaleXp(value, attribution.multiplier(), player.getRandom());
            if (scaled > 0) {
                DirectXpHelper.grantXp(player, scaled);
            }
            event.setCanceled(true);
        } else if (DirectXpConfig.cancelOrphanOrbs) {
            event.setCanceled(true);
        }
    }

    @Nullable
    private OrbAttribution findOrbAttribution(ServerLevel level, double x, double y, double z) {
        long now = level.getGameTime();
        ResourceKey<Level> dim = level.dimension();

        // 1. Specific actions (thrown bottles, mining ores, farming/breeding, fishing)
        OrbAttribution attr = matchRecentAction(recentDirectActions, level, dim, x, y, z, now);
        if (attr != null) {
            return attr;
        }

        // 2. Modded XP item use (Create Experience Nuggets, Mystical Agriculture, etc.)
        attr = matchRecentAction(recentItemUses, level, dim, x, y, z, now);
        if (attr != null) {
            return attr;
        }

        // 3. Nearest alive player within fallback radius (cooking/smelting, trading, grindstone, other)
        double bestDistSq = DirectXpConfig.orbPickupRadiusSq;
        ServerPlayer nearest = null;
        for (ServerPlayer candidate : level.players()) {
            if (!candidate.isAlive() || candidate.isSpectator()) {
                continue;
            }
            double dx = candidate.getX() - x;
            double dy = candidate.getY() - y;
            double dz = candidate.getZ() - z;
            double d2 = dx * dx + dy * dy + dz * dz;
            if (d2 <= bestDistSq) {
                bestDistSq = d2;
                nearest = candidate;
            }
        }
        if (nearest == null) {
            return null;
        }
        XpSource fallbackSource;
        if (nearest.containerMenu instanceof AbstractFurnaceMenu) {
            fallbackSource = XpSource.COOKING;
        } else if (nearest.containerMenu instanceof MerchantMenu) {
            fallbackSource = XpSource.TRADING;
        } else {
            fallbackSource = XpSource.OTHER;
        }
        return new OrbAttribution(nearest, fallbackSource.multiplier());
    }

    @SubscribeEvent
    public void onTooltip(ItemTooltipEvent event) {
        if (!DirectXpConfig.enabled || !DirectXpConfig.directXpBottles || !event.getItemStack().is(Items.EXPERIENCE_BOTTLE)) {
            return;
        }
        event.getToolTip().add(Component.translatable("tooltip.directxp.bottle_use")
                .withStyle(ChatFormatting.GREEN));
        if (DirectXpConfig.sneakUseWholeStack) {
            event.getToolTip().add(Component.translatable("tooltip.directxp.bottle_sneak")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        DirectXpHelper.clearPlayerState(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        lastPlayerAttacker.clear();
        recentDirectActions.clear();
        recentItemUses.clear();
        dragonDeathWindows.clear();
        DirectXpHelper.clearState();
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private void recordAction(Deque<ActionRecord> deque, UUID playerId, ResourceKey<Level> dim,
                              double x, double y, double z, long tick, XpSource source, double maxDistSq) {
        while (!deque.isEmpty()) {
            ActionRecord oldest = deque.peekFirst();
            if (tick - oldest.tick() > 10L || tick < oldest.tick() || deque.size() >= MAX_RECENT_ACTIONS) {
                deque.pollFirst();
            } else {
                break;
            }
        }
        deque.addLast(new ActionRecord(playerId, dim, x, y, z, tick, source, maxDistSq));
    }

    @Nullable
    private OrbAttribution matchRecentAction(Deque<ActionRecord> deque, ServerLevel level,
                                             ResourceKey<Level> dim, double x, double y, double z, long now) {
        if (deque.isEmpty()) {
            return null;
        }
        ActionRecord best = null;
        double bestD2 = Double.MAX_VALUE;

        Iterator<ActionRecord> it = deque.iterator();
        while (it.hasNext()) {
            ActionRecord r = it.next();
            if (now - r.tick() > ACTION_TTL_TICKS || now < r.tick()) {
                it.remove();
                continue;
            }
            if (!r.dim().equals(dim)) {
                continue;
            }
            double dx = r.x() - x;
            double dy = r.y() - y;
            double dz = r.z() - z;
            double d2 = dx * dx + dy * dy + dz * dz;
            if (d2 <= r.maxDistSq() && d2 <= bestD2) {
                bestD2 = d2;
                best = r;
            }
        }
        if (best == null) {
            return null;
        }
        ServerPlayer sp = level.getServer().getPlayerList().getPlayer(best.playerId());
        return (sp != null && sp.isAlive() && !sp.isSpectator())
                ? new OrbAttribution(sp, best.source().multiplier())
                : null;
    }

    private boolean isInsideDragonWindow(ServerLevel level, double x, double y, double z) {
        if (dragonDeathWindows.isEmpty()) {
            return false;
        }
        long now = level.getGameTime();
        ResourceKey<Level> dim = level.dimension();
        Iterator<DragonDeathWindow> it = dragonDeathWindows.iterator();
        while (it.hasNext()) {
            DragonDeathWindow w = it.next();
            if (now > w.untilTick()) {
                it.remove();
                continue;
            }
            if (w.dim().equals(dim)) {
                double dx = w.x() - x;
                double dy = w.y() - y;
                double dz = w.z() - z;
                if (dx * dx + dy * dy + dz * dz <= DRAGON_WINDOW_RADIUS_SQ) {
                    return true;
                }
            }
        }
        return false;
    }

    private void pruneAttackerMap(long now) {
        long window = DirectXpConfig.killAttributionWindowTicks;
        lastPlayerAttacker.entrySet().removeIf(e -> now - e.getValue().tick() > window);
    }
}

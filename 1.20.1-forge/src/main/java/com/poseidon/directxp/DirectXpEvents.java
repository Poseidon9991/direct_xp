package com.poseidon.directxp;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownExperienceBottle;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DirectXpEvents {

    private record AttackerRecord(UUID playerId, long tick) {}
    private record ActionRecord(UUID playerId, ResourceKey<Level> dim, Vec3 pos, long tick) {}
    private record DragonDeathWindow(ResourceKey<Level> dim, Vec3 pos, long untilTick) {}

    private final Map<UUID, AttackerRecord> lastPlayerAttacker = new ConcurrentHashMap<>();
    private final List<ActionRecord> recentBottleSplashes = new ArrayList<>();
    private final List<ActionRecord> recentBlockBreaks = new ArrayList<>();
    private final List<ActionRecord> recentItemUses = new ArrayList<>();
    private final List<DragonDeathWindow> dragonDeathWindows = new ArrayList<>();

    // -------------------------------------------------------------------------
    // 1. Combat Attribution (melee, bows, TaCZ bullets, modded projectiles, explosions, tamed pets)
    // -------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingHurt(LivingHurtEvent event) {
        if (event.isCanceled() || !DirectXpConfig.ENABLED.get() || !DirectXpConfig.DIRECT_MOB_XP.get()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || victim instanceof Player) {
            return;
        }
        ServerPlayer attacker = resolvePlayerFromSource(event.getSource());
        if (attacker != null) {
            lastPlayerAttacker.put(victim.getUUID(), new AttackerRecord(attacker.getUUID(), victim.level().getGameTime()));
            if (lastPlayerAttacker.size() > 2048) {
                pruneAttackerMap(victim.level().getGameTime());
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLivingDeath(LivingDeathEvent event) {
        if (!DirectXpConfig.ENABLED.get()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) {
            return;
        }

        // Capture one-shot kills (e.g. TaCZ sniper headshots) even if hurt event was bypassed
        if (DirectXpConfig.DIRECT_MOB_XP.get() && !(victim instanceof Player)) {
            ServerPlayer killer = resolvePlayerFromSource(event.getSource());
            if (killer != null) {
                lastPlayerAttacker.put(victim.getUUID(), new AttackerRecord(killer.getUUID(), victim.level().getGameTime()));
            }
        }

        // Ender Dragon direct boss XP split
        if (DirectXpConfig.DIRECT_DRAGON_XP.get() && victim instanceof EnderDragon dragon
                && victim.level() instanceof ServerLevel sLevel) {
            handleDragonDeath(dragon, sLevel);
        }
    }

    private void handleDragonDeath(EnderDragon dragon, ServerLevel level) {
        EndDragonFight fight = dragon.getDragonFight();
        boolean repeat = fight != null && fight.hasPreviouslyKilledDragon();
        int totalXp = repeat ? 500 : 12000;

        List<ServerPlayer> participants = new ArrayList<>();
        for (ServerPlayer sp : level.players()) {
            if (sp.isAlive() && !sp.isSpectator() && sp.distanceToSqr(dragon) <= 160.0D * 160.0D) {
                participants.add(sp);
            }
        }
        if (!participants.isEmpty()) {
            int perPlayer = Math.max(1, (int) Math.ceil((double) totalXp / participants.size()));
            for (ServerPlayer sp : participants) {
                DirectXpHelper.grantXp(sp, perPlayer);
            }
            // Suppress vanilla's 200-tick delayed dragon XP orb rain so XP is not double-granted
            synchronized (dragonDeathWindows) {
                dragonDeathWindows.add(new DragonDeathWindow(
                        level.dimension(), dragon.position(), level.getGameTime() + 260L));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingExperienceDrop(LivingExperienceDropEvent event) {
        if (!DirectXpConfig.ENABLED.get() || !DirectXpConfig.DIRECT_MOB_XP.get()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || victim instanceof Player) {
            return;
        }
        int xp = event.getDroppedExperience();
        ServerPlayer killer = resolveKillerPlayer(victim, event.getAttackingPlayer());
        lastPlayerAttacker.remove(victim.getUUID());

        if (killer != null) {
            if (xp > 0) {
                DirectXpHelper.grantXp(killer, xp);
            }
            event.setCanceled(true);
        } else if (DirectXpConfig.CANCEL_ORPHAN_ORBS.get()) {
            event.setCanceled(true);
        }
    }

    @Nullable
    private ServerPlayer resolveKillerPlayer(LivingEntity victim, @Nullable Player eventAttacker) {
        if (eventAttacker instanceof ServerPlayer sp) {
            return sp;
        }
        if (victim.level() instanceof ServerLevel sLevel) {
            AttackerRecord rec = lastPlayerAttacker.get(victim.getUUID());
            if (rec != null) {
                long age = sLevel.getGameTime() - rec.tick();
                if (age >= 0 && age <= DirectXpConfig.KILL_ATTRIBUTION_WINDOW_TICKS.get()) {
                    MinecraftServer server = sLevel.getServer();
                    ServerPlayer sp = server.getPlayerList().getPlayer(rec.playerId());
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
        if (credit instanceof ServerPlayer sp) {
            return sp;
        }
        return null;
    }

    @Nullable
    private ServerPlayer resolvePlayerFromSource(@Nullable DamageSource source) {
        if (source == null) {
            return null;
        }
        // Covers direct melee, TaCZ EntityKineticBullet (owner = shooter), vanilla arrows, tridents, explosions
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
        if (DirectXpConfig.INCLUDE_TAMED_KILLS.get()) {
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
    // 2. Direct XP Bottles & Modded XP Item / Block / Orb Interception
    // -------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!DirectXpConfig.ENABLED.get()) {
            return;
        }
        Player player = event.getEntity();
        Level level = event.getLevel();
        ItemStack stack = event.getItemStack();

        // Record item use on server so modded XP items (e.g. Create Experience Nuggets) attribute cleanly
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            recordAction(recentItemUses, sp.getUUID(), level.dimension(), sp.position(), level.getGameTime());
        }

        if (!DirectXpConfig.DIRECT_XP_BOTTLES.get() || !stack.is(Items.EXPERIENCE_BOTTLE)) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));

        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            int count = (sp.isShiftKeyDown() && DirectXpConfig.SNEAK_USE_WHOLE_STACK.get())
                    ? stack.getCount()
                    : 1;
            int totalXp = 0;
            for (int i = 0; i < count; i++) {
                totalXp += DirectXpHelper.rollBottleXp(sp.getRandom());
            }

            DirectXpHelper.grantXp(sp, totalXp);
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
                if (DirectXpConfig.RETURN_GLASS_BOTTLE.get()) {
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
        if (event.isCanceled() || !DirectXpConfig.ENABLED.get() || !DirectXpConfig.INTERCEPT_ALL_XP_ORBS.get()) {
            return;
        }
        if (event.getPlayer() instanceof ServerPlayer sp && event.getLevel() instanceof ServerLevel sLevel) {
            recordAction(recentBlockBreaks, sp.getUUID(), sLevel.dimension(),
                    Vec3.atCenterOf(event.getPos()), sLevel.getGameTime());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onProjectileImpact(ProjectileImpactEvent event) {
        if (!DirectXpConfig.ENABLED.get() || !DirectXpConfig.INTERCEPT_ALL_XP_ORBS.get()) {
            return;
        }
        Projectile proj = event.getProjectile();
        if (proj instanceof ThrownExperienceBottle && !proj.level().isClientSide
                && proj.getOwner() instanceof ServerPlayer sp) {
            recordAction(recentBottleSplashes, sp.getUUID(), proj.level().dimension(),
                    proj.position(), proj.level().getGameTime());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!DirectXpConfig.ENABLED.get() || !DirectXpConfig.INTERCEPT_ALL_XP_ORBS.get()) {
            return;
        }
        if (!(event.getEntity() instanceof ExperienceOrb orb)) {
            return;
        }
        Level level = event.getLevel();
        if (level.isClientSide) {
            event.setCanceled(true);
            return;
        }
        if (!(level instanceof ServerLevel sLevel)) {
            return;
        }

        // Suppress delayed Ender Dragon death orbs since boss XP was already split directly
        if (isInsideDragonWindow(sLevel, orb.position())) {
            event.setCanceled(true);
            return;
        }

        int value = orb.getValue();
        ServerPlayer recipient = findOrbRecipient(sLevel, orb.position());
        if (recipient != null) {
            if (value > 0) {
                DirectXpHelper.grantXp(recipient, value);
            }
            event.setCanceled(true);
        } else if (DirectXpConfig.CANCEL_ORPHAN_ORBS.get()) {
            event.setCanceled(true);
        }
    }

    @Nullable
    private ServerPlayer findOrbRecipient(ServerLevel level, Vec3 pos) {
        long now = level.getGameTime();
        ResourceKey<Level> dim = level.dimension();

        // 1. Thrown XP Bottle impact (works at any throw distance!)
        ServerPlayer sp = matchRecentAction(recentBottleSplashes, level, dim, pos, 4.0D, now);
        if (sp != null) return sp;

        // 2. Ore / spawner block break
        sp = matchRecentAction(recentBlockBreaks, level, dim, pos, 4.5D, now);
        if (sp != null) return sp;

        // 3. Modded XP item use (Create Experience Nuggets, Mystical Agriculture, etc.)
        sp = matchRecentAction(recentItemUses, level, dim, pos, 5.5D, now);
        if (sp != null) return sp;

        // 4. Nearest alive player within fallback radius (smelting, breeding, villager trades, fishing)
        double radius = DirectXpConfig.ORB_PICKUP_RADIUS.get();
        double bestDistSq = radius * radius;
        ServerPlayer nearest = null;
        for (ServerPlayer candidate : level.players()) {
            if (!candidate.isAlive() || candidate.isSpectator()) {
                continue;
            }
            double d2 = candidate.position().distanceToSqr(pos);
            if (d2 <= bestDistSq) {
                bestDistSq = d2;
                nearest = candidate;
            }
        }
        return nearest;
    }

    @SubscribeEvent
    public void onTooltip(ItemTooltipEvent event) {
        if (!DirectXpConfig.ENABLED.get() || !DirectXpConfig.DIRECT_XP_BOTTLES.get()) {
            return;
        }
        if (!event.getItemStack().is(Items.EXPERIENCE_BOTTLE)) {
            return;
        }
        event.getToolTip().add(Component.translatable("tooltip.directxp.bottle_use")
                .withStyle(ChatFormatting.GREEN));
        if (DirectXpConfig.SNEAK_USE_WHOLE_STACK.get()) {
            event.getToolTip().add(Component.translatable("tooltip.directxp.bottle_sneak")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        lastPlayerAttacker.clear();
        synchronized (recentBottleSplashes) { recentBottleSplashes.clear(); }
        synchronized (recentBlockBreaks) { recentBlockBreaks.clear(); }
        synchronized (recentItemUses) { recentItemUses.clear(); }
        synchronized (dragonDeathWindows) { dragonDeathWindows.clear(); }
        DirectXpHelper.clearState();
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private void recordAction(List<ActionRecord> list, UUID playerId, ResourceKey<Level> dim, Vec3 pos, long tick) {
        synchronized (list) {
            list.removeIf(r -> tick - r.tick() > 10L || tick < r.tick());
            list.add(new ActionRecord(playerId, dim, pos, tick));
        }
    }

    @Nullable
    private ServerPlayer matchRecentAction(List<ActionRecord> list, ServerLevel level,
                                           ResourceKey<Level> dim, Vec3 pos, double maxDist, long now) {
        double maxDistSq = maxDist * maxDist;
        UUID bestPlayer = null;
        double bestD2 = maxDistSq;
        synchronized (list) {
            Iterator<ActionRecord> it = list.iterator();
            while (it.hasNext()) {
                ActionRecord r = it.next();
                if (now - r.tick() > 6L || now < r.tick()) {
                    it.remove();
                    continue;
                }
                if (!r.dim().equals(dim)) {
                    continue;
                }
                double d2 = r.pos().distanceToSqr(pos);
                if (d2 <= bestD2) {
                    bestD2 = d2;
                    bestPlayer = r.playerId();
                }
            }
        }
        if (bestPlayer == null) {
            return null;
        }
        ServerPlayer sp = level.getServer().getPlayerList().getPlayer(bestPlayer);
        return (sp != null && sp.isAlive() && !sp.isSpectator()) ? sp : null;
    }

    private boolean isInsideDragonWindow(ServerLevel level, Vec3 pos) {
        long now = level.getGameTime();
        ResourceKey<Level> dim = level.dimension();
        synchronized (dragonDeathWindows) {
            Iterator<DragonDeathWindow> it = dragonDeathWindows.iterator();
            while (it.hasNext()) {
                DragonDeathWindow w = it.next();
                if (now > w.untilTick()) {
                    it.remove();
                    continue;
                }
                if (w.dim().equals(dim) && w.pos().distanceToSqr(pos) <= 28.0D * 28.0D) {
                    return true;
                }
            }
        }
        return false;
    }

    private void pruneAttackerMap(long now) {
        long window = DirectXpConfig.KILL_ATTRIBUTION_WINDOW_TICKS.get();
        lastPlayerAttacker.entrySet().removeIf(e -> now - e.getValue().tick() > window);
    }
}

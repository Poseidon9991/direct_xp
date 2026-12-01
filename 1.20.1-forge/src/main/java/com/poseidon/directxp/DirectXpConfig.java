package com.poseidon.directxp;

import net.minecraftforge.common.ForgeConfigSpec;

public final class DirectXpConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLED;
    public static final ForgeConfigSpec.BooleanValue DIRECT_MOB_XP;
    public static final ForgeConfigSpec.BooleanValue INCLUDE_TAMED_KILLS;
    public static final ForgeConfigSpec.IntValue KILL_ATTRIBUTION_WINDOW_TICKS;
    public static final ForgeConfigSpec.BooleanValue DIRECT_DRAGON_XP;

    public static final ForgeConfigSpec.BooleanValue DIRECT_XP_BOTTLES;
    public static final ForgeConfigSpec.BooleanValue SNEAK_USE_WHOLE_STACK;
    public static final ForgeConfigSpec.IntValue BOTTLE_XP_MIN;
    public static final ForgeConfigSpec.IntValue BOTTLE_XP_MAX;
    public static final ForgeConfigSpec.BooleanValue RETURN_GLASS_BOTTLE;

    public static final ForgeConfigSpec.BooleanValue INTERCEPT_ALL_XP_ORBS;
    public static final ForgeConfigSpec.DoubleValue ORB_PICKUP_RADIUS;
    public static final ForgeConfigSpec.BooleanValue CANCEL_ORPHAN_ORBS;

    public static final ForgeConfigSpec.BooleanValue MENDING_SUPPORT;
    public static final ForgeConfigSpec.BooleanValue PLAY_XP_SOUND;
    public static final ForgeConfigSpec.BooleanValue SHOW_ACTION_BAR_POPUP;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("general");
        ENABLED = b.comment("Master toggle for DirectXP.")
                .define("enabled", true);
        MENDING_SUPPORT = b.comment("Repair Mending-enchanted gear with direct XP before adding remaining XP to the player's bar.")
                .define("mendingSupport", true);
        PLAY_XP_SOUND = b.comment("Play a soft rate-limited XP pickup chime when gaining direct XP.")
                .define("playXpSound", true);
        SHOW_ACTION_BAR_POPUP = b.comment("Show a brief '+N XP' action-bar popup when gaining direct XP.")
                .define("showActionBarPopup", false);
        b.pop();

        b.push("combat");
        DIRECT_MOB_XP = b.comment("Grant mob kill XP directly to the killer (works with melee, bows, TaCZ guns, modded projectiles, explosions).")
                .define("directMobXp", true);
        INCLUDE_TAMED_KILLS = b.comment("Credit direct XP to the owner when a tamed pet or owned entity gets the kill.")
                .define("includeTamedKills", true);
        KILL_ATTRIBUTION_WINDOW_TICKS = b.comment("Ticks after a player damages a mob during which they still receive kill XP (covers bleed/fire/fall/explosions).")
                .defineInRange("killAttributionWindowTicks", 100, 10, 600);
        DIRECT_DRAGON_XP = b.comment("Split Ender Dragon XP directly among participating players instead of spawning orbs.")
                .define("directDragonXp", true);
        b.pop();

        b.push("bottles_and_items");
        DIRECT_XP_BOTTLES = b.comment("Right-clicking Bottle o' Enchanting grants XP directly instead of throwing an orb-spawning bottle.")
                .define("directXpBottles", true);
        SNEAK_USE_WHOLE_STACK = b.comment("Sneak + Right-click consumes the entire held stack of Bottles o' Enchanting at once.")
                .define("sneakUseWholeStack", true);
        BOTTLE_XP_MIN = b.comment("Minimum XP granted per Bottle o' Enchanting (vanilla average is 3-11).")
                .defineInRange("bottleXpMin", 3, 1, 10000);
        BOTTLE_XP_MAX = b.comment("Maximum XP granted per Bottle o' Enchanting (vanilla average is 3-11).")
                .defineInRange("bottleXpMax", 11, 1, 10000);
        RETURN_GLASS_BOTTLE = b.comment("Return an empty Glass Bottle when absorbing a Bottle o' Enchanting directly.")
                .define("returnGlassBottle", false);
        b.pop();

        b.push("orbs");
        INTERCEPT_ALL_XP_ORBS = b.comment("Intercept all remaining XP orbs (mining ores, smelting, breeding, villager trades, modded XP items, thrown bottles) and route XP directly to the player.")
                .define("interceptAllXpOrbs", true);
        ORB_PICKUP_RADIUS = b.comment("Fallback search radius (blocks) to find the nearest player for unattributed XP orbs.")
                .defineInRange("orbPickupRadius", 16.0D, 2.0D, 64.0D);
        CANCEL_ORPHAN_ORBS = b.comment("Cancel XP orbs when no player is within range (eliminates idle mob-farm XP orb lag).")
                .define("cancelOrphanOrbs", true);
        b.pop();

        SPEC = b.build();
    }

    private DirectXpConfig() {
    }
}

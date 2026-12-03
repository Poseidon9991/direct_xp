package com.poseidon.directxp;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.event.config.ModConfigEvent;

public final class DirectXpConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLED;
    public static final ForgeConfigSpec.BooleanValue XP_GAIN_ENABLED;
    public static final ForgeConfigSpec.BooleanValue MENDING_SUPPORT;
    public static final ForgeConfigSpec.BooleanValue PLAY_XP_SOUND;
    public static final ForgeConfigSpec.BooleanValue SHOW_ACTION_BAR_POPUP;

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

    public static final ForgeConfigSpec.DoubleValue GLOBAL_XP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MOB_KILL_XP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MINING_XP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue COOKING_XP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue FARMING_XP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue FISHING_XP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue TRADING_XP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue BOTTLE_XP_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue OTHER_ACTIVITY_XP_MULTIPLIER;

    // Cached primitives refreshed on config load/reload for zero-overhead hot-path reads
    public static volatile boolean enabled = true;
    public static volatile boolean xpGainEnabled = true;
    public static volatile boolean mendingSupport = true;
    public static volatile boolean playXpSound = true;
    public static volatile boolean showActionBarPopup = false;

    public static volatile boolean directMobXp = true;
    public static volatile boolean includeTamedKills = true;
    public static volatile int killAttributionWindowTicks = 100;
    public static volatile boolean directDragonXp = true;

    public static volatile boolean directXpBottles = true;
    public static volatile boolean sneakUseWholeStack = true;
    public static volatile int bottleXpMin = 3;
    public static volatile int bottleXpMax = 11;
    public static volatile boolean returnGlassBottle = false;

    public static volatile boolean interceptAllXpOrbs = true;
    public static volatile double orbPickupRadiusSq = 16.0D * 16.0D;
    public static volatile boolean cancelOrphanOrbs = true;

    public static volatile double globalXpMultiplier = 1.0D;
    public static volatile double mobKillXpMultiplier = 1.0D;
    public static volatile double miningXpMultiplier = 1.0D;
    public static volatile double cookingXpMultiplier = 1.0D;
    public static volatile double farmingXpMultiplier = 1.0D;
    public static volatile double fishingXpMultiplier = 1.0D;
    public static volatile double tradingXpMultiplier = 1.0D;
    public static volatile double bottleXpMultiplier = 1.0D;
    public static volatile double otherActivityXpMultiplier = 1.0D;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("general");
        ENABLED = b.comment("Master toggle for DirectXP.")
                .define("enabled", true);
        XP_GAIN_ENABLED = b.comment("Enable or disable all XP gain from any activity when DirectXP is active.")
                .define("xpGainEnabled", true);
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

        b.push("multipliers");
        GLOBAL_XP_MULTIPLIER = b.comment("Global multiplier applied to all XP gained through DirectXP (0.0 disables XP gain, 1.0 is vanilla).")
                .defineInRange("globalXpMultiplier", 1.0D, 0.0D, 100.0D);
        MOB_KILL_XP_MULTIPLIER = b.comment("Multiplier for XP gained from killing mobs and bosses.")
                .defineInRange("mobKillXpMultiplier", 1.0D, 0.0D, 100.0D);
        MINING_XP_MULTIPLIER = b.comment("Multiplier for XP gained from mining blocks (ores, spawners, sculk, etc.).")
                .defineInRange("miningXpMultiplier", 1.0D, 0.0D, 100.0D);
        COOKING_XP_MULTIPLIER = b.comment("Multiplier for XP gained from smelting/cooking in furnaces, smokers, and blast furnaces.")
                .defineInRange("cookingXpMultiplier", 1.0D, 0.0D, 100.0D);
        FARMING_XP_MULTIPLIER = b.comment("Multiplier for XP gained from farming activities (animal breeding, modded crop XP).")
                .defineInRange("farmingXpMultiplier", 1.0D, 0.0D, 100.0D);
        FISHING_XP_MULTIPLIER = b.comment("Multiplier for XP gained from fishing.")
                .defineInRange("fishingXpMultiplier", 1.0D, 0.0D, 100.0D);
        TRADING_XP_MULTIPLIER = b.comment("Multiplier for XP gained from villager trading.")
                .defineInRange("tradingXpMultiplier", 1.0D, 0.0D, 100.0D);
        BOTTLE_XP_MULTIPLIER = b.comment("Multiplier for XP gained from Bottles o' Enchanting and modded XP items.")
                .defineInRange("bottleXpMultiplier", 1.0D, 0.0D, 100.0D);
        OTHER_ACTIVITY_XP_MULTIPLIER = b.comment("Multiplier for XP gained from any other activity (grindstone, modded sources, etc.).")
                .defineInRange("otherActivityXpMultiplier", 1.0D, 0.0D, 100.0D);
        b.pop();

        SPEC = b.build();
    }

    private DirectXpConfig() {
    }

    public static void onConfigLoad(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == SPEC) {
            bake();
        }
    }

    public static void onConfigReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == SPEC) {
            bake();
        }
    }

    public static void bake() {
        enabled = ENABLED.get();
        xpGainEnabled = XP_GAIN_ENABLED.get();
        mendingSupport = MENDING_SUPPORT.get();
        playXpSound = PLAY_XP_SOUND.get();
        showActionBarPopup = SHOW_ACTION_BAR_POPUP.get();

        directMobXp = DIRECT_MOB_XP.get();
        includeTamedKills = INCLUDE_TAMED_KILLS.get();
        killAttributionWindowTicks = KILL_ATTRIBUTION_WINDOW_TICKS.get();
        directDragonXp = DIRECT_DRAGON_XP.get();

        directXpBottles = DIRECT_XP_BOTTLES.get();
        sneakUseWholeStack = SNEAK_USE_WHOLE_STACK.get();
        bottleXpMin = BOTTLE_XP_MIN.get();
        bottleXpMax = BOTTLE_XP_MAX.get();
        returnGlassBottle = RETURN_GLASS_BOTTLE.get();

        interceptAllXpOrbs = INTERCEPT_ALL_XP_ORBS.get();
        double r = ORB_PICKUP_RADIUS.get();
        orbPickupRadiusSq = r * r;
        cancelOrphanOrbs = CANCEL_ORPHAN_ORBS.get();

        globalXpMultiplier = GLOBAL_XP_MULTIPLIER.get();
        mobKillXpMultiplier = MOB_KILL_XP_MULTIPLIER.get();
        miningXpMultiplier = MINING_XP_MULTIPLIER.get();
        cookingXpMultiplier = COOKING_XP_MULTIPLIER.get();
        farmingXpMultiplier = FARMING_XP_MULTIPLIER.get();
        fishingXpMultiplier = FISHING_XP_MULTIPLIER.get();
        tradingXpMultiplier = TRADING_XP_MULTIPLIER.get();
        bottleXpMultiplier = BOTTLE_XP_MULTIPLIER.get();
        otherActivityXpMultiplier = OTHER_ACTIVITY_XP_MULTIPLIER.get();
    }
}

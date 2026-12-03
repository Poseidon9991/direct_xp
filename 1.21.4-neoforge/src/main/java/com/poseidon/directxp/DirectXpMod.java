package com.poseidon.directxp;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

@Mod(DirectXpMod.MODID)
public final class DirectXpMod {
    public static final String MODID = "directxp";

    public DirectXpMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, DirectXpConfig.SPEC);
        modEventBus.addListener(DirectXpConfig::onConfigLoad);
        modEventBus.addListener(DirectXpConfig::onConfigReload);
        NeoForge.EVENT_BUS.register(new DirectXpEvents());
    }
}

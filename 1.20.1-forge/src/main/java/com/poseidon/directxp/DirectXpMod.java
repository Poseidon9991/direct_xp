package com.poseidon.directxp;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(DirectXpMod.MODID)
public final class DirectXpMod {
    public static final String MODID = "directxp";

    @SuppressWarnings("removal")
    public DirectXpMod() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, DirectXpConfig.SPEC);
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(DirectXpConfig::onConfigLoad);
        modBus.addListener(DirectXpConfig::onConfigReload);
        MinecraftForge.EVENT_BUS.register(new DirectXpEvents());
    }
}

package com.poseidon.directxp;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(DirectXpMod.MODID)
public final class DirectXpMod {
    public static final String MODID = "directxp";

    @SuppressWarnings("removal")
    public DirectXpMod() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, DirectXpConfig.SPEC);
        MinecraftForge.EVENT_BUS.register(new DirectXpEvents());
    }
}

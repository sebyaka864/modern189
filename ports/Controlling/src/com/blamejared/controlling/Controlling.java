package com.blamejared.controlling;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;

@Mod(modid = Controlling.MODID, name = "Controlling", useMetadata = true, clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class Controlling {
    public static final String MODID = "controlling";

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(new ControlsSearch());
    }
}

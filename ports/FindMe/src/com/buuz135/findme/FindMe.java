package com.buuz135.findme;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod(modid = FindMe.MODID, name = "FindMe", useMetadata = true, acceptedMinecraftVersions = "[1.8.9]", acceptableRemoteVersions = "*")
public class FindMe {
    public static final String MODID = "findme";

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) throws Exception {
        Messages.init();
        if (event.getSide() == Side.CLIENT) {
            ClientRegistry.registerKeyBinding(Finder.KEY);
            MinecraftForge.EVENT_BUS.register(Finder.INSTANCE);
            if (getClass().getResource("/net/minecraftforge/client/event/RenderTooltipEvent.class") != null) {
                // By name: on a Forge without the event, this class cannot be loaded.
                MinecraftForge.EVENT_BUS.register(Class.forName("com.buuz135.findme.Tooltips").newInstance());
            }
        }
    }
}

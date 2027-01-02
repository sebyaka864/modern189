package modern189.candela;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/** Either side may have it without the other: the light itself is saved and sent as always. */
@Mod(modid = "candela", name = "Candela", version = "@VERSION@", acceptableRemoteVersions = "*", acceptedMinecraftVersions = "[1.8.9]")
public class CandelaMod {
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(new ChunkEvents());
    }
}

package modern189.candela;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Either side may have it without the other: the light itself is saved and sent as always. */
@Mod(modid = "candela", name = "Candela", version = "@VERSION@", acceptableRemoteVersions = "*", acceptedMinecraftVersions = "[1.8.9]")
public class CandelaMod {
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    /** Before the chunk is in the world, and so before onLoad. */
    @SubscribeEvent
    public void onRead(ChunkDataEvent.Load event) {
        Edges.read(event.getChunk(), event.getData());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLoad(ChunkEvent.Load event) {
        Edges.loaded(event.getChunk());
    }

    @SubscribeEvent
    public void onSave(ChunkDataEvent.Save event) {
        Edges.write(event.getChunk(), event.getData());
    }
}

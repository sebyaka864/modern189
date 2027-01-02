package modern189.candela;

import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Apart from the mod: Corvid, which has Candela in it, registers this by itself. */
public final class ChunkEvents {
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

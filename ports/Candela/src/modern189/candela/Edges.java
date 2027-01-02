package modern189.candela;

import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;

/**
 * Where light came to the edge of what is loaded. The game does not work light out within 17 blocks of a chunk that is not
 * there, and never comes back to it: that is how dark squares stay in a world. Here the places on the edge are kept with
 * their chunk, in the world's files too, and looked at again once the chunk beside it is there.
 */
final class Edges {
    private static final String TAG = "candela";
    /** West, east, north, south; the other side is `side ^ 1`. */
    private static final int[] DX = {-1, 1, 0, 0}, DZ = {0, 0, -1, 1};
    private static final EnumSkyBlock[] TYPES = {EnumSkyBlock.BLOCK, EnumSkyBlock.SKY};
    /** For each chunk, `side << 1 | sky`: the places on that side, `y << 4 | along`. */
    private static final Map<World, Map<Long, BitSet[]>> WORLDS = new WeakHashMap<>();

    private Edges() {
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    static synchronized void add(World world, Chunk chunk, int side, boolean sky, int y, int along) {
        BitSet[] sides = of(world, chunk.xPosition, chunk.zPosition, true);
        int i = side << 1 | (sky ? 1 : 0);
        if (sides[i] == null) {
            sides[i] = new BitSet(4096);
        }
        sides[i].set(y << 4 | along);
        chunk.setModified(true);
    }

    private static BitSet[] of(World world, int x, int z, boolean make) {
        Map<Long, BitSet[]> chunks = WORLDS.get(world);
        if (chunks == null) {
            if (!make) {
                return null;
            }
            WORLDS.put(world, chunks = new HashMap<>());
        }
        BitSet[] sides = chunks.get(key(x, z));
        if (sides == null && make) {
            chunks.put(key(x, z), sides = new BitSet[8]);
        }
        return sides;
    }

    private static synchronized BitSet take(World world, int x, int z, int i) {
        BitSet[] sides = of(world, x, z, false);
        if (sides == null || sides[i] == null) {
            return null;
        }
        BitSet places = sides[i];
        sides[i] = null;
        for (BitSet left : sides) {
            if (left != null) {
                return places;
            }
        }
        WORLDS.get(world).remove(key(x, z));
        return places;
    }

    /** The chunk is in the world now: what waited for it on both sides of its four edges. */
    static void loaded(Chunk chunk) {
        World world = chunk.getWorld();
        if (world.isRemote) {
            return;
        }
        IChunkProvider provider = world.getChunkProvider();
        for (int side = 0; side < 4; side++) {
            int x = chunk.xPosition + DX[side], z = chunk.zPosition + DZ[side];
            if (provider == null || !provider.chunkExists(x, z)) {
                continue;
            }
            for (int sky = 0; sky < 2; sky++) {
                BitSet here = take(world, chunk.xPosition, chunk.zPosition, side << 1 | sky), there = take(world, x, z, (side ^ 1) << 1 | sky);
                if (here != null && there != null) {
                    here.or(there);
                } else if (here == null) {
                    here = there;
                }
                if (here != null) {
                    LightEngine.edge(world, TYPES[sky], chunk.xPosition, chunk.zPosition, side, here);
                }
            }
        }
    }

    static synchronized void read(Chunk chunk, NBTTagCompound data) {
        if (!data.hasKey(TAG, 10)) {
            return;
        }
        NBTTagCompound tag = data.getCompoundTag(TAG);
        for (int i = 0; i < 8; i++) {
            BitSet places = BitSet.valueOf(tag.getByteArray("" + i));
            if (!places.isEmpty() && places.length() <= 4096) {
                of(chunk.getWorld(), chunk.xPosition, chunk.zPosition, true)[i] = places;
            }
        }
    }

    /**
     * A chunk on its way out takes its places along.
     * shortcut: with Forge's dormantChunkCacheSize set (0 unless changed) a chunk comes back without being read, and without them.
     */
    static synchronized void write(Chunk chunk, NBTTagCompound data) {
        BitSet[] sides = of(chunk.getWorld(), chunk.xPosition, chunk.zPosition, false);
        if (sides == null) {
            return;
        }
        NBTTagCompound tag = new NBTTagCompound();
        for (int i = 0; i < 8; i++) {
            if (sides[i] != null) {
                tag.setByteArray("" + i, sides[i].toByteArray());
            }
        }
        data.setTag(TAG, tag);
        if (!chunk.isLoaded()) {
            WORLDS.get(chunk.getWorld()).remove(key(chunk.xPosition, chunk.zPosition));
        }
    }
}

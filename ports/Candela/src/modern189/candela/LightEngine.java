package modern189.candela;

import java.util.Arrays;
import java.util.BitSet;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.NibbleArray;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/**
 * Light after a change: first all that came from light that is gone is taken away, then what is left spreads again. Many
 * changed places (a column under a new roof) are worked out together. Every place ends with what the game's rule says:
 * its own light, or its brightest neighbour's less the block's opacity. Done at once, so nobody ever reads old light.
 */
public final class LightEngine {
    /** Off only for the tests, to compare with the game. */
    public static boolean enabled = true;
    /** The tests' world is not one of the game's. */
    static boolean anyWorld;
    /** The first four are Edges' sides. */
    private static final int[] DX = {-1, 1, 0, 0, 0, 0}, DZ = {0, 0, -1, 1, 0, 0}, DY = {0, 0, 0, 0, -1, 1};
    /** Worlds tick on threads of their own, and a mod's block may set light while it is asked for its own. */
    private static final ThreadLocal<LightEngine> IDLE = new ThreadLocal<>();

    /** A mod's own kind of world may keep its blocks elsewhere. */
    private static final ClassValue<Boolean> GAMES_OWN = new ClassValue<Boolean>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return type.getName().startsWith("net.minecraft.");
        }
    };
    /** Blocks whose light depends on the place. */
    private static final ClassValue<Boolean> PLACED = new ClassValue<Boolean>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("getLightValue", IBlockAccess.class, BlockPos.class).getDeclaringClass() != Block.class
                        || type.getMethod("getLightOpacity", IBlockAccess.class, BlockPos.class).getDeclaringClass() != Block.class;
            } catch (NoSuchMethodException | LinkageError e) {
                return true;
            }
        }
    };

    private static int[] heightsBefore;

    private World world;
    private IChunkProvider provider;
    private EnumSkyBlock type;
    private boolean sky;
    /** 8 x 8 chunks, each at the last three bits of its place. A chunk that is not loaded is null with its key set. */
    private final Chunk[] chunks = new Chunk[64];
    private final long[] keys = new long[64];
    /** For each section of those: in which of its 27 parts (an edge or the middle, each way) somebody was told of new light. */
    private final int[] told = new int[64 * 16];
    /** x, z (26 bits each), y and the level. */
    private long[] gone = new long[1024], spread = new long[1024];
    private int goneCount, spreadCount;
    /** What `look` found. */
    private int own, thick;

    private LightEngine() {
    }

    /** World.checkLightFor: 1 done, 0 not all chunks are there, -1 left to the game. */
    public static int checkLightFor(World world, EnumSkyBlock type, BlockPos pos) {
        if (!handles(world)) {
            return -1;
        }
        int y = pos.getY();
        if (y < 0 || y > 255 || !inside(pos.getX(), pos.getZ()) || world.isRemote && !world.isAreaLoaded(pos, 17, false)) {
            return 0;
        }
        LightEngine engine = start(world, type);
        try {
            if (engine.chunk(pos.getX(), pos.getZ()) == null) {
                return 0;
            }
            engine.changed(pos.getX(), y, pos.getZ());
            engine.run();
        } finally {
            engine.stop();
        }
        return 1;
    }

    /** Chunk.updateSkylightNeighborHeight: the same for a part of a column. */
    public static int updateSkylightNeighborHeight(Chunk chunk, int x, int z, int from, int to) {
        World world = chunk.getWorld();
        if (!handles(world)) {
            return -1;
        }
        if (to <= from || !inside(x, z) || world.isRemote && !world.isAreaLoaded(new BlockPos(x, 0, z), 17)) {
            return 0;
        }
        LightEngine engine = start(world, EnumSkyBlock.SKY);
        try {
            if (engine.chunk(x, z) == null) {
                return 0;
            }
            for (int y = Math.max(from, 0); y < to && y < 256; y++) {
                engine.changed(x, y, z);
            }
            engine.run();
        } finally {
            engine.stop();
        }
        chunk.setModified(true);
        return 1;
    }

    /**
     * Chunk.relightBlock: a block changed at the top of a column. The game also writes the sky's light down the column from there,
     * over what came in from the sides.
     */
    public static int relightBlock(Chunk chunk, int x, int y, int z) {
        World world = chunk.getWorld();
        int placeX = (chunk.xPosition << 4) + x, placeZ = (chunk.zPosition << 4) + z;
        if (!handles(world) || world.isRemote && !world.isAreaLoaded(new BlockPos(placeX, 0, placeZ), 17)) {
            return -1;
        }
        LightEngine engine = start(world, EnumSkyBlock.SKY);
        try {
            if (engine.chunk(placeX, placeZ) != chunk) {
                return -1;
            }
            int[] heights = chunk.getHeightMap();
            int was = heights[z << 4 | x], top = Math.max(was, y);
            while (top > 0 && chunk.getBlockLightOpacity(new BlockPos(placeX, top - 1, placeZ)) == 0) {
                top--;
            }
            if (top != was) {
                world.markBlocksDirtyVertical(placeX, placeZ, top, was);
                makeBetween(chunk, was, top);
                heights[z << 4 | x] = top;
                chunk.heightMapMinimum = Math.min(chunk.heightMapMinimum, top);
                chunk.setModified(true);
                for (int i = Math.max(0, Math.min(was, top)); i < Math.max(was, top) && i < 256; i++) {
                    engine.changed(placeX, i, placeZ);
                }
                engine.run();
            }
        } finally {
            engine.stop();
        }
        return 1;
    }

    /**
     * Before Chunk.setBlockState puts the first block of a section. The game would work the whole chunk's sky out again, and
     * forget what came in from the sides, or leave the section dark when the block is under a roof.
     */
    public static void section(Chunk chunk, BlockPos pos, IBlockState state) {
        int y = pos.getY();
        if (y >= 0 && y < 256 && chunk.getBlockStorageArray()[y >> 4] == null && state.getBlock() != Blocks.air && handles(chunk.getWorld())) {
            make(chunk, y >> 4);
        }
    }

    /**
     * A section that is not there has no light of its own, only what the height says. Made before the height changes, it
     * keeps what it had, so its neighbours hear of the change.
     */
    private static void makeBetween(Chunk chunk, int was, int is) {
        for (int at = Math.max(0, Math.min(was, is)) >> 4; at <= Math.min(255, Math.max(was, is) - 1) >> 4; at++) {
            if (chunk.getBlockStorageArray()[at] == null) {
                make(chunk, at);
            }
        }
    }

    /** The client's chunk before Chunk.fillChunk. Only its own thread does that. */
    public static void filling(Chunk chunk) {
        heightsBefore = chunk.getHeightMap().clone();
    }

    /**
     * After many changes at once the server sends the sections with new blocks again. The light around those may have changed as
     * well, and the game leaves it as it was.
     */
    public static void filled(Chunk chunk, int sent, boolean whole) {
        int[] before = heightsBefore, now = chunk.getHeightMap();
        heightsBefore = null;
        World world = chunk.getWorld();
        int x = chunk.xPosition << 4, z = chunk.zPosition << 4;
        if (whole || sent == 0 || before == null || !handles(world) || !world.isRemote || !world.isAreaLoaded(new BlockPos(x + 8, 0, z + 8), 23)) {
            return;
        }
        boolean bright = !world.provider.getHasNoSky();
        for (int i = 0; i < 256; i++) {
            // The game keeps the old height of a column that has no blocks any more.
            if (now[i] > 0 && chunk.getBlockLightOpacity(new BlockPos(x + (i & 15), now[i] - 1, z + (i >> 4))) == 0) {
                now[i] = 0;
                chunk.heightMapMinimum = 0;
            }
        }
        int[] heights = now.clone();
        System.arraycopy(before, 0, now, 0, 256);
        for (int i = 0; bright && i < 256; i++) {
            if (before[i] != heights[i]) {
                makeBetween(chunk, before[i], heights[i]);
            }
        }
        System.arraycopy(heights, 0, now, 0, 256);
        for (EnumSkyBlock type : EnumSkyBlock.values()) {
            LightEngine engine = start(world, type);
            try {
                for (int i = 0; engine.sky && bright && i < 256; i++) {
                    for (int y = Math.max(0, Math.min(before[i], heights[i])); y < Math.max(before[i], heights[i]) && y < 256; y++) {
                        if ((sent >> (y >> 4) & 1) == 0) {
                            engine.changed(x + (i & 15), y, z + (i >> 4));
                        }
                    }
                }
                // First the places around what was sent: the old light in them must not come back in.
                for (int out = 1; out >= 0; out--) {
                    for (int at = 0; at < 16; at++) {
                        if ((sent >> at & 1) != 0) {
                            engine.faces(x, at << 4, z, out);
                        }
                    }
                }
                engine.run();
            } finally {
                engine.stop();
            }
        }
    }

    private void faces(int x, int y, int z, int out) {
        for (int i = 0; i < 256; i++) {
            int a = i & 15, b = i >> 4;
            changed(x - out, y + a, z + b);
            changed(x + 15 + out, y + a, z + b);
            changed(x + a, y + b, z - out);
            changed(x + a, y + b, z + 15 + out);
            if (y > 0 || out == 0) {
                changed(x + a, y - out, z + b);
            }
            if (y < 240 || out == 0) {
                changed(x + a, y + 15 + out, z + b);
            }
        }
    }

    private static ExtendedBlockStorage make(Chunk chunk, int at) {
        boolean bright = !chunk.getWorld().provider.getHasNoSky();
        ExtendedBlockStorage section = new ExtendedBlockStorage(at << 4, bright);
        for (int i = 0; bright && i < 4096; i++) {
            if (open(chunk, i & 15, (at << 4) + (i >> 8), i >> 4 & 15)) {
                section.setExtSkylightValue(i & 15, i >> 8, i >> 4 & 15, 15);
            }
        }
        chunk.getBlockStorageArray()[at] = section;
        return section;
    }

    /** The places on one side of a chunk and those they touch in the next one. Both chunks are there. */
    static void edge(World world, EnumSkyBlock type, int chunkX, int chunkZ, int side, BitSet places) {
        if (!handles(world)) {
            return;
        }
        LightEngine engine = start(world, type);
        try {
            for (int i = places.nextSetBit(0); i >= 0; i = places.nextSetBit(i + 1)) {
                int along = i & 15, x = (chunkX << 4) + (side == 0 ? 0 : side == 1 ? 15 : along), z = (chunkZ << 4) + (side == 2 ? 0 : side == 3 ? 15 : along);
                engine.changed(x, i >> 4, z);
                engine.changed(x + DX[side], i >> 4, z + DZ[side]);
            }
            engine.run();
        } finally {
            engine.stop();
        }
    }

    private static boolean handles(World world) {
        return enabled && (anyWorld || GAMES_OWN.get(world.getClass())) && world.getWorldType() != WorldType.DEBUG_WORLD;
    }

    private static boolean inside(int x, int z) {
        return x >= -30000000 && z >= -30000000 && x < 30000000 && z < 30000000;
    }

    private static LightEngine start(World world, EnumSkyBlock type) {
        LightEngine engine = IDLE.get();
        IDLE.set(null);
        if (engine == null) {
            engine = new LightEngine();
        }
        engine.world = world;
        engine.provider = world.getChunkProvider();
        engine.type = type;
        engine.sky = type == EnumSkyBlock.SKY;
        Arrays.fill(engine.keys, Long.MIN_VALUE);
        return engine;
    }

    /** Holds on to no world. */
    private void stop() {
        world = null;
        provider = null;
        Arrays.fill(chunks, null);
        goneCount = spreadCount = 0;
        IDLE.set(this);
    }

    private Chunk chunk(int x, int z) {
        int cx = x >> 4, cz = z >> 4, slot = (cx & 7) << 3 | cz & 7;
        long key = (long) cx << 32 | cz & 0xFFFFFFFFL;
        if (keys[slot] == key) {
            return chunks[slot];
        }
        Chunk chunk = inside(x, z) && provider.chunkExists(cx, cz) ? provider.provideChunk(cx, cz) : null;
        if (chunk != null && chunk.isEmpty()) {
            chunk = null;
        }
        keys[slot] = key;
        chunks[slot] = chunk;
        Arrays.fill(told, slot << 4, (slot << 4) + 16, 0);
        return chunk;
    }

    private static int light(NibbleArray light, int x, int y, int z) {
        int i = (y & 15) << 8 | (z & 15) << 4 | x & 15;
        return light.getData()[i >> 1] >> ((i & 1) << 2) & 15;
    }

    private int light(Chunk chunk, int x, int y, int z) {
        ExtendedBlockStorage section = chunk.getBlockStorageArray()[y >> 4];
        if (section == null) {
            return sky && open(chunk, x, y, z) ? 15 : 0;
        }
        return light(sky ? section.getSkylightArray() : section.getBlocklightArray(), x, y, z);
    }

    /** Chunk.canSeeSky. */
    private static boolean open(Chunk chunk, int x, int y, int z) {
        return y >= chunk.getHeightMap()[(z & 15) << 4 | x & 15];
    }

    /** What a place has by itself (own), and how much light loses in it (thick, 15 is all). */
    private void look(Chunk chunk, int x, int y, int z) {
        if (sky && open(chunk, x, y, z)) {
            own = 15;
            thick = 1;
            return;
        }
        ExtendedBlockStorage section = chunk.getBlockStorageArray()[y >> 4];
        if (section == null) {
            own = 0;
            thick = 1;
            return;
        }
        Block block = section.getBlockByExtId(x & 15, y & 15, z & 15);
        int shines, stops;
        if (PLACED.get(block.getClass())) {
            BlockPos pos = new BlockPos(x, y, z);
            shines = block.getLightValue(world, pos);
            stops = block.getLightOpacity(world, pos);
        } else {
            shines = block.getLightValue();
            stops = block.getLightOpacity();
        }
        // The game lets light through what shines, glowstone too.
        thick = stops >= 15 && shines > 0 ? 1 : Math.max(1, Math.min(stops, 15));
        own = sky || thick >= 15 ? 0 : Math.min(shines, 15);
    }

    private void set(Chunk chunk, int x, int y, int z, int level) {
        ExtendedBlockStorage section = chunk.getBlockStorageArray()[y >> 4];
        if (section == null) {
            section = make(chunk, y >> 4);
        }
        if (sky) {
            section.setExtSkylightValue(x & 15, y & 15, z & 15, level);
        } else {
            section.setExtBlocklightValue(x & 15, y & 15, z & 15, level);
        }
        chunk.setModified(true);
        // Whoever draws the world marks the sections around the place. Another place in the same part marks the same ones.
        int part = 1 << part(x) + 3 * part(y) + 9 * part(z), at = ((x >> 4 & 7) << 3 | z >> 4 & 7) << 4 | y >> 4;
        if ((told[at] & part) == 0) {
            told[at] |= part;
            world.notifyLightSet(new BlockPos(x, y, z));
        }
    }

    private static int part(int a) {
        return (a & 15) == 0 ? 0 : (a & 15) == 15 ? 2 : 1;
    }

    /** The chunk of a neighbour. One that is missing is remembered with the chunk that asks. */
    private Chunk next(Chunk from, int x, int y, int z, int side) {
        int nx = x + DX[side], nz = z + DZ[side];
        if (side >= 4 || nx >> 4 == x >> 4 && nz >> 4 == z >> 4) {
            return from;
        }
        Chunk chunk = chunk(nx, nz);
        if (chunk == null && !world.isRemote && inside(nx, nz)) {
            Edges.add(world, from, side, sky, y, side < 2 ? z & 15 : x & 15);
        }
        return chunk;
    }

    /** Works the place out again, now that something in or around it may have changed. */
    private void changed(int x, int y, int z) {
        Chunk chunk = chunk(x, z);
        if (chunk == null || sky && world.provider.getHasNoSky()) {
            return;
        }
        look(chunk, x, y, z);
        int was = light(chunk, x, y, z), base = own, less = thick, is = base;
        for (int side = 0; side < 6 && is < 15 && less < 15; side++) {
            int ny = y + DY[side];
            if (ny < 0) {
                continue;
            }
            if (ny > 255) {
                is = Math.max(is, sky ? 15 - less : 0);
                continue;
            }
            Chunk there = next(chunk, x, y, z, side);
            if (there != null) {
                is = Math.max(is, light(there, x + DX[side], ny, z + DZ[side]) - less);
            }
        }
        if (is > was) {
            set(chunk, x, y, z, is);
            spread(x, y, z, is);
        } else if (is < was) {
            set(chunk, x, y, z, base);
            gone(x, y, z, was);
            spread(x, y, z, base);
        }
    }

    private static long pack(int x, int y, int z, int level) {
        return (long) x << 38 | (z & 0x3FFFFFFL) << 12 | y << 4 | level;
    }

    private void gone(int x, int y, int z, int level) {
        if (goneCount == gone.length) {
            gone = Arrays.copyOf(gone, goneCount * 2);
        }
        gone[goneCount++] = pack(x, y, z, level);
    }

    private void spread(int x, int y, int z, int level) {
        if (level <= 1) {
            return;
        }
        if (spreadCount == spread.length) {
            spread = Arrays.copyOf(spread, spreadCount * 2);
        }
        spread[spreadCount++] = pack(x, y, z, level);
    }

    private void run() {
        for (int i = 0; i < goneCount; i++) {
            long e = gone[i];
            int x = (int) (e >> 38), z = (int) (e << 26 >> 38), y = (int) (e >> 4) & 255, level = (int) e & 15;
            Chunk chunk = chunk(x, z);
            for (int side = 0; side < 6; side++) {
                int nx = x + DX[side], ny = y + DY[side], nz = z + DZ[side];
                if ((ny & ~255) != 0) {
                    // Over the top is always sky.
                    if (ny > 255 && sky) {
                        look(chunk, x, y, z);
                        raise(chunk, x, y, z, 15 - thick);
                    }
                    continue;
                }
                Chunk there = next(chunk, x, y, z, side);
                int has = there == null ? 0 : light(there, nx, ny, nz);
                if (has == 0) {
                    continue;
                }
                if (has < level) {
                    look(there, nx, ny, nz);
                    if (has <= level - thick && own < has) {
                        set(there, nx, ny, nz, own);
                        gone(nx, ny, nz, has);
                        has = own;
                    }
                }
                spread(nx, ny, nz, has);
            }
        }
        for (int i = 0; i < spreadCount; i++) {
            long e = spread[i];
            int x = (int) (e >> 38), z = (int) (e << 26 >> 38), y = (int) (e >> 4) & 255, level = (int) e & 15;
            Chunk chunk = chunk(x, z);
            // Taken away or made brighter since: then it is in the list again.
            if (light(chunk, x, y, z) != level) {
                continue;
            }
            for (int side = 0; side < 6; side++) {
                int nx = x + DX[side], ny = y + DY[side], nz = z + DZ[side];
                if ((ny & ~255) != 0) {
                    continue;
                }
                Chunk there = next(chunk, x, y, z, side);
                if (there != null && light(there, nx, ny, nz) < level - 1) {
                    look(there, nx, ny, nz);
                    raise(there, nx, ny, nz, level - thick);
                }
            }
        }
    }

    private void raise(Chunk chunk, int x, int y, int z, int level) {
        if (level > light(chunk, x, y, z)) {
            set(chunk, x, y, z, level);
            spread(x, y, z, level);
        }
    }
}

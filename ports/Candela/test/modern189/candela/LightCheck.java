package modern189.candela;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import modern189.ports.Headless;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.S21PacketChunkData;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.IWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

/** Every place of every chunk against the game's rule, worked out from nothing. */
public final class LightCheck {
    private static final int FROM = -2, TO = 2, LOW = 32, HIGH = 96;
    private static final EnumSkyBlock[] TYPES = {EnumSkyBlock.BLOCK, EnumSkyBlock.SKY};
    private static boolean failed;
    private static int shown;
    private static IBlockState[] blocks;

    private LightCheck() {
    }

    public static void main(String[] args) throws Exception {
        Headless.start();
        LightEngine.anyWorld = true;
        Block placed = new Placed();
        Block.blockRegistry.register(4000, new ResourceLocation("candela", "placed"), placed);
        Block.BLOCK_STATE_IDS.put(placed.getDefaultState(), 4000 << 4);
        // None of these asks for its neighbours: that would load chunks.
        blocks = new IBlockState[] {Blocks.stone.getDefaultState(), Blocks.air.getDefaultState(), Blocks.air.getDefaultState(), Blocks.glowstone.getDefaultState(),
            Blocks.leaves.getDefaultState(), Blocks.ice.getDefaultState(), placed.getDefaultState(), Blocks.stone.getDefaultState(), Blocks.end_stone.getDefaultState()};
        random();
        roofs();
        sparse();
        sent();
        missing();
        told();
        speed();
        System.exit(failed ? 1 : 0);
    }

    /** A mod's block, other light in other places. */
    private static final class Placed extends Block {
        Placed() {
            super(Material.glass);
        }

        @Override
        public int getLightValue(IBlockAccess world, BlockPos pos) {
            return pos.getX() & 15;
        }

        @Override
        public int getLightOpacity(IBlockAccess world, BlockPos pos) {
            return pos.getZ() & 7;
        }
    }

    /** What the game puts off to the chunks' next tick. */
    private static World ticked(World world) throws Exception {
        for (Chunk chunk : new java.util.ArrayList<>(chunks(world).values())) {
            chunk.func_150804_b(false);
        }
        return world;
    }

    private static World world(long seed) {
        World world = Headless.world();
        for (int x = FROM; x <= TO; x++) {
            for (int z = FROM; z <= TO; z++) {
                world.getChunkFromChunkCoords(x, z);
            }
        }
        Random r = new Random(seed);
        for (int i = 0; i < 6000; i++) {
            put(world, r, place(r));
        }
        return world;
    }

    private static BlockPos place(Random r) {
        int wide = (TO - FROM + 1) * 16;
        return new BlockPos(FROM * 16 + r.nextInt(wide), LOW + r.nextInt(HIGH - LOW), FROM * 16 + r.nextInt(wide));
    }

    private static void put(World world, Random r, BlockPos pos) {
        world.setBlockState(pos, blocks[r.nextInt(blocks.length)], 2);
    }

    /** What the game's rule gives for the chunks that are there. */
    private static byte[] right(World world, EnumSkyBlock type) {
        int wide = (TO - FROM + 1) * 16;
        byte[] light = new byte[wide * wide * 256], thick = new byte[light.length];
        int[] list = new int[light.length * 4];
        int count = 0;
        for (int i = 0; i < light.length; i++) {
            BlockPos pos = pos(i, wide);
            Chunk chunk = there(world, pos);
            if (chunk == null) {
                thick[i] = 99;
                continue;
            }
            Block block = chunk.getBlock(pos);
            int opacity = block.getLightOpacity(world, pos), own = block.getLightValue(world, pos);
            opacity = opacity >= 15 && own > 0 ? 1 : Math.max(Math.min(opacity, 15), 1);
            light[i] = (byte) (type == EnumSkyBlock.SKY ? chunk.canSeeSky(pos) ? 15 : pos.getY() == 255 ? Math.max(0, 15 - opacity) : 0 : opacity >= 15 ? 0 : own);
            thick[i] = (byte) opacity;
        }
        int[] steps = {1, -1, wide, -wide, wide * wide, -wide * wide};
        for (int level = 15; level > 1; level--) {
            for (int i = 0; i < light.length; i++) {
                if (light[i] != level) {
                    continue;
                }
                int x = i % wide, z = i / wide % wide, y = i / (wide * wide);
                for (int s = 0; s < 6; s++) {
                    if (s == 0 && x == wide - 1 || s == 1 && x == 0 || s == 2 && z == wide - 1 || s == 3 && z == 0 || s == 4 && y == 255 || s == 5 && y == 0) {
                        continue;
                    }
                    int n = i + steps[s];
                    light[n] = (byte) Math.max(light[n], level - thick[n]);
                }
            }
        }
        return light;
    }

    private static BlockPos pos(int i, int wide) {
        return new BlockPos(FROM * 16 + i % wide, i / (wide * wide), FROM * 16 + i / wide % wide);
    }

    private static Chunk there(World world, BlockPos pos) {
        return world.getChunkProvider().chunkExists(pos.getX() >> 4, pos.getZ() >> 4) ? world.getChunkFromBlockCoords(pos) : null;
    }

    /** Places that are not as the rule says. */
    private static int wrong(World world) {
        int wide = (TO - FROM + 1) * 16, wrong = 0;
        for (EnumSkyBlock type : TYPES) {
            byte[] right = right(world, type);
            for (int i = 0; i < right.length; i++) {
                BlockPos pos = pos(i, wide);
                Chunk chunk = there(world, pos);
                if (chunk != null && chunk.getLightFor(type, pos) != right[i]) {
                    if (LightEngine.enabled && shown++ < 12) {
                        System.out.println("  " + type + " " + pos + " is " + chunk.getLightFor(type, pos) + ", not " + right[i] + ", " + chunk.getBlock(pos) + ", sky from " + chunk.getHeightValue(pos.getX() & 15, pos.getZ() & 15));
                    }
                    wrong++;
                }
            }
        }
        return wrong;
    }

    private static void random() throws Exception {
        int wrong = 0, game = 0;
        for (int seed = 0; seed < 4; seed++) {
            LightEngine.enabled = true;
            wrong += wrong(ticked(world(seed)));
            LightEngine.enabled = false;
            game += wrong(ticked(world(seed)));
        }
        LightEngine.enabled = true;
        result("random", wrong == 0, wrong + " places wrong after 24,000 blocks, the game alone " + game);
    }

    /** Whole columns go dark and light again, over the void and over ground, into sections that are not there yet. */
    private static void roofs() {
        World world = world(7);
        Random r = new Random(7);
        int wrong = 0;
        for (int round = 0; round < 6; round++) {
            int x = r.nextInt(30) - 15, z = r.nextInt(30) - 15, y = 100 + r.nextInt(156);
            for (int i = 0; i < 81; i++) {
                world.setBlockState(new BlockPos(x + i % 9, y, z + i / 9), Blocks.stone.getDefaultState(), 2);
            }
            wrong += wrong(world);
            for (int i = 0; i < 81; i += 1 + r.nextInt(2)) {
                world.setBlockState(new BlockPos(x + i % 9, y, z + i / 9), Blocks.air.getDefaultState(), 2);
            }
            wrong += wrong(world);
        }
        result("roofs", wrong == 0, wrong + " places wrong");
    }

    /** Few blocks at any height, so sections that are not there lie beside some that are. */
    private static void sparse() throws Exception {
        int wrong = 0;
        for (int seed = 0; seed < 4; seed++) {
            World world = Headless.world();
            for (int i = 0; i < 25; i++) {
                world.getChunkFromChunkCoords(i % 5 - 2, i / 5 - 2);
            }
            Random r = new Random(seed);
            for (int round = 0; round < 3; round++) {
                for (int i = 0; i < 400; i++) {
                    put(world, r, new BlockPos(r.nextInt(24) - 12, r.nextInt(256), r.nextInt(24) - 12));
                }
                wrong += wrong(world);
            }
        }
        result("sparse", wrong == 0, wrong + " places wrong");
    }

    /** A client that gets many changes at once, as the server sends them: whole sections, only those with new blocks. */
    private static void sent() throws Exception {
        int[] differ = new int[2];
        for (int run = 0; run < 2; run++) {
            LightEngine.enabled = true;
            World server = world(21), client = Headless.world();
            ReflectionHelper.findField(World.class, "isRemote", "field_72995_K").set(client, true);
            LightEngine.enabled = false;
            for (Chunk chunk : chunks(server).values()) {
                send(chunk, client, 0xFFFF);
            }
            LightEngine.enabled = true;
            Random r = new Random(21);
            for (int round = 0; round < 12; round++) {
                Map<Chunk, Integer> changed = new java.util.LinkedHashMap<>();
                int x = r.nextInt(16) - 12, z = r.nextInt(16) - 12, y = round % 3 == 0 ? 100 + r.nextInt(150) : 34 + r.nextInt(50);
                IBlockState state = blocks[r.nextInt(blocks.length)];
                for (int i = 0; i < (round % 3 == 0 ? 64 : 512); i++) {
                    BlockPos pos = new BlockPos(x + (i & 7), y + (i >> 6), z + (i >> 3 & 7));
                    if (server.setBlockState(pos, state, 2)) {
                        changed.merge(server.getChunkFromBlockCoords(pos), 1 << (pos.getY() >> 4), (a, b) -> a | b);
                    }
                }
                LightEngine.enabled = run == 0;
                for (Map.Entry<Chunk, Integer> e : changed.entrySet()) {
                    send(e.getKey(), client, e.getValue());
                }
                LightEngine.enabled = true;
                for (Chunk chunk : chunks(server).values()) {
                    Chunk there = client.getChunkFromChunkCoords(chunk.xPosition, chunk.zPosition);
                    for (int i = 0; i < 65536; i++) {
                        BlockPos pos = new BlockPos((chunk.xPosition << 4) + (i & 15), i >> 8, (chunk.zPosition << 4) + (i >> 4 & 15));
                        for (EnumSkyBlock type : TYPES) {
                            if (chunk.getLightFor(type, pos) != there.getLightFor(type, pos) && differ[run]++ < 6) {
                                System.out.println("  " + run + " round " + round + " " + type + " " + pos + " is " + there.getLightFor(type, pos) + ", not " + chunk.getLightFor(type, pos)
                                        + ", sky from " + there.getHeightValue(pos.getX() & 15, pos.getZ() & 15) + ", not " + chunk.getHeightValue(pos.getX() & 15, pos.getZ() & 15));
                            }
                        }
                    }
                }
            }
        }
        result("sent", differ[0] == 0 && differ[1] > 0, differ[0] + " places differ from the server's, the game alone " + differ[1]);
    }

    private static void send(Chunk from, World to, int sections) {
        S21PacketChunkData.Extracted data = S21PacketChunkData.func_179756_a(from, false, true, sections);
        to.getChunkFromChunkCoords(from.xPosition, from.zPosition).fillChunk(data.data, data.dataSize, false);
    }

    /** Chunks leave and come back, with their places in their data, while blocks change beside them. */
    private static void missing() throws Exception {
        int wrong = 0, game = 0, back = 0;
        for (int run = 0; run < 2; run++) {
            LightEngine.enabled = run == 0;
            World world = world(11);
            Map<Long, Chunk> chunks = chunks(world);
            Random r = new Random(11);
            Map<Long, Chunk> away = new TreeMap<>();
            Map<Long, NBTTagCompound> saved = new TreeMap<>();
            for (int step = 0; step < 4000; step++) {
                if (step % 20 == 0) {
                    Long key = new java.util.ArrayList<>(new java.util.TreeSet<>(chunks.keySet())).get(r.nextInt(chunks.size()));
                    if (away.size() < 12) {
                        Chunk chunk = chunks.remove(key);
                        NBTTagCompound data = new NBTTagCompound();
                        chunk.setChunkLoaded(false);
                        Edges.write(chunk, data);
                        away.put(key, chunk);
                        saved.put(key, data);
                    }
                }
                if (step % 35 == 0 && !away.isEmpty()) {
                    Long key = new java.util.ArrayList<>(away.keySet()).get(r.nextInt(away.size()));
                    back(chunks, key, away.remove(key), saved.remove(key));
                    back++;
                }
                BlockPos pos = place(r);
                if (there(world, pos) != null) {
                    put(world, r, pos);
                }
            }
            for (Long key : away.keySet()) {
                back(chunks, key, away.get(key), saved.get(key));
            }
            if (run == 0) {
                wrong = wrong(ticked(world));
                Field all = Edges.class.getDeclaredField("WORLDS");
                all.setAccessible(true);
                result("edges", chunks.size() == 25, "left waiting: " + waiting((Map<?, ?>) all.get(null), world));
            } else {
                game = wrong(ticked(world));
            }
        }
        LightEngine.enabled = true;
        result("missing", wrong == 0 && back > 20, wrong + " places wrong after chunks came back " + back + " times, the game alone " + game);
    }

    private static int waiting(Map<?, ?> worlds, World world) {
        Map<?, ?> chunks = (Map<?, ?>) worlds.get(world);
        return chunks == null ? 0 : chunks.size();
    }

    private static void back(Map<Long, Chunk> chunks, Long key, Chunk chunk, NBTTagCompound data) {
        Edges.read(chunk, data);
        chunks.put(key, chunk);
        chunk.setChunkLoaded(true);
        if (LightEngine.enabled) {
            Edges.loaded(chunk);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<Long, Chunk> chunks(World world) throws Exception {
        Field field = world.getChunkProvider().getClass().getDeclaredField("chunks");
        field.setAccessible(true);
        return (Map<Long, Chunk>) field.get(world.getChunkProvider());
    }

    /** Every section that shows a changed place is marked, and in fewer calls. */
    private static void told() {
        int[] calls = new int[2];
        int lost = 0;
        for (int run = 0; run < 2; run++) {
            LightEngine.enabled = run == 0;
            World world = world(3);
            Listener listener = new Listener();
            world.addWorldAccess(listener);
            Random r = new Random(5);
            for (int i = 0; i < 300; i++) {
                BlockPos pos = new BlockPos(r.nextInt(20) - 10, LOW + r.nextInt(HIGH - LOW), r.nextInt(20) - 10);
                byte[] before = all(world, pos);
                listener.marked.clear();
                put(world, r, pos);
                byte[] after = all(world, pos);
                for (int n = 0; run == 0 && n < before.length; n++) {
                    if (before[n] != after[n]) {
                        BlockPos at = at(pos, n);
                        for (int c = 0; c < 8; c++) {
                            lost += listener.marked.contains(section(at.add((c & 1) * 2 - 1, (c >> 1 & 1) * 2 - 1, (c >> 2) * 2 - 1))) ? 0 : 1;
                        }
                    }
                }
            }
            calls[run] = listener.calls;
        }
        LightEngine.enabled = true;
        result("told", lost == 0 && calls[0] * 5 < calls[1], lost + " sections missed, " + calls[0] + " calls, the game alone " + calls[1]);
    }

    private static BlockPos at(BlockPos middle, int n) {
        return middle.add(n % 33 - 16, n / 1089 % 33 - 16, n / 33 % 33 - 16);
    }

    private static byte[] all(World world, BlockPos middle) {
        byte[] light = new byte[33 * 33 * 33];
        for (int n = 0; n < light.length; n++) {
            BlockPos at = at(middle, n);
            light[n] = (byte) (world.getLightFor(EnumSkyBlock.SKY, at) << 4 | world.getLightFor(EnumSkyBlock.BLOCK, at));
        }
        return light;
    }

    private static BlockPos section(BlockPos pos) {
        return new BlockPos(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4);
    }

    /** Pairs in turn, the same work in two equal worlds. */
    private static void speed() {
        String[] names = {"lamp in a cave", "roof over 9 x 9", "random block"};
        World[] worlds = {world(1), null};
        LightEngine.enabled = false;
        worlds[1] = world(1);
        for (World world : worlds) {
            for (int i = 0; i < 31 * 31 * 31; i++) {
                int x = i % 31 - 15, y = i / 961 + 40, z = i / 31 % 31 - 15;
                world.setBlockState(new BlockPos(x, y, z), Math.abs(x) == 15 || Math.abs(z) == 15 || y == 40 || y == 70 ? Blocks.stone.getDefaultState() : Blocks.air.getDefaultState(), 2);
            }
        }
        for (int work = 0; work < names.length; work++) {
            double[][] ms = new double[2][9];
            for (int pair = -4; pair < 9; pair++) {
                for (int half = 0; half < 2; half++) {
                    int run = pair + half & 1;
                    LightEngine.enabled = run == 0;
                    long t = System.nanoTime();
                    work(worlds[run], work, pair);
                    if (pair >= 0) {
                        ms[run][pair] = (System.nanoTime() - t) / 1e6;
                    }
                }
            }
            Arrays.sort(ms[0]);
            Arrays.sort(ms[1]);
            result("speed", true, String.format(java.util.Locale.ROOT, "%s: %.3f ms, the game alone %.3f ms, %.1f times", names[work], ms[0][4] / TIMES[work], ms[1][4] / TIMES[work], ms[1][4] / ms[0][4]));
        }
        LightEngine.enabled = true;
    }

    private static final int[] TIMES = {40, 2, 400};

    private static void work(World world, int work, int seed) {
        Random r = new Random(seed);
        if (work == 0) {
            for (int i = 0; i < 20; i++) {
                BlockPos pos = new BlockPos(r.nextInt(11) - 5, 50 + r.nextInt(10), r.nextInt(11) - 5);
                world.setBlockState(pos, Blocks.glowstone.getDefaultState(), 2);
                world.setBlockState(pos, Blocks.air.getDefaultState(), 2);
            }
        } else if (work == 1) {
            for (int i = 0; i < 162; i++) {
                world.setBlockState(new BlockPos(i % 9 - 4, 200, i / 9 % 9 - 4), i < 81 ? Blocks.stone.getDefaultState() : Blocks.air.getDefaultState(), 2);
            }
        } else {
            for (int i = 0; i < 400; i++) {
                put(world, r, new BlockPos(r.nextInt(40) - 20, 74 + r.nextInt(20), r.nextInt(40) - 20));
            }
        }
    }

    private static void result(String name, boolean ok, String more) {
        failed |= !ok;
        System.out.println("RESULT candela-" + name + (ok ? " PASS " : " FAIL ") + more);
    }

    private static final class Listener implements IWorldAccess {
        final Set<BlockPos> marked = new HashSet<>();
        int calls;

        @Override
        public void notifyLightSet(BlockPos pos) {
            calls++;
            for (int c = 0; c < 8; c++) {
                marked.add(section(pos.add((c & 1) * 2 - 1, (c >> 1 & 1) * 2 - 1, (c >> 2) * 2 - 1)));
            }
        }

        @Override
        public void markBlockForUpdate(BlockPos pos) {
        }

        @Override
        public void markBlockRangeForRenderUpdate(int x1, int y1, int z1, int x2, int y2, int z2) {
            // A new height marks its column.
            for (int x = x1 - 1 >> 4; x <= x2 + 1 >> 4; x++) {
                for (int y = y1 - 1 >> 4; y <= y2 + 1 >> 4; y++) {
                    for (int z = z1 - 1 >> 4; z <= z2 + 1 >> 4; z++) {
                        marked.add(new BlockPos(x, y, z));
                    }
                }
            }
        }

        @Override
        public void playSound(String name, double x, double y, double z, float volume, float pitch) {
        }

        @Override
        public void playSoundToNearExcept(EntityPlayer except, String name, double x, double y, double z, float volume, float pitch) {
        }

        @Override
        public void spawnParticle(int id, boolean ignoreRange, double x, double y, double z, double dx, double dy, double dz, int... args) {
        }

        @Override
        public void onEntityAdded(Entity entity) {
        }

        @Override
        public void onEntityRemoved(Entity entity) {
        }

        @Override
        public void playRecord(String name, BlockPos pos) {
        }

        @Override
        public void broadcastSound(int id, BlockPos pos, int data) {
        }

        @Override
        public void playAuxSFX(EntityPlayer player, int id, BlockPos pos, int data) {
        }

        @Override
        public void sendBlockBreakProgress(int breaker, BlockPos pos, int progress) {
        }
    }
}

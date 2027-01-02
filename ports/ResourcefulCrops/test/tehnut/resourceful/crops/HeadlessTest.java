package tehnut.resourceful.crops;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import net.minecraft.block.Block;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.profiler.Profiler;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.IProgressUpdate;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.storage.SaveHandlerMP;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import net.minecraftforge.fml.relauncher.FMLRelaunchLog;
import net.minecraftforge.fml.relauncher.Side;

/** The same checks with the game's classes only, in a world of empty chunks: no window, a few seconds. */
public final class HeadlessTest {
    private HeadlessTest() {
    }

    public static void main(String[] args) throws Exception {
        File folder = Files.createTempDirectory("crops-check").toFile();
        set(FMLInjectionData.class, null, "minecraftHome", folder);
        set(FMLRelaunchLog.class, null, "side", Side.SERVER);
        Field unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        unsafe.setAccessible(true);
        Object loader = unsafe.getType().getMethod("allocateInstance", Class.class).invoke(unsafe.get(null), Loader.class);
        set(Loader.class, null, "instance", loader);
        Bootstrap.register();

        // What preInit does, without a loader that knows whose the blocks and items are.
        block("crop", ResourcefulCrops.crop = new BlockResourcefulCrop());
        block("ore", ResourcefulCrops.ore = new BlockGaianiteOre());
        item("ore", new BlockGaianiteOre.ItemOre(ResourcefulCrops.ore));
        item("seed", ResourcefulCrops.seed = new ItemResourceful("seed", 0));
        item("pouch", ResourcefulCrops.pouch = new ItemResourceful("pouch", 1));
        item("shard", ResourcefulCrops.shard = new ItemResourceful("shard", -1));
        item("essence", ResourcefulCrops.essence = new ItemTiered("essence", false, "", ".mundane", ".magical", ".infused", ".arcane"));
        item("earth_stone", ResourcefulCrops.stone = new ItemTiered("stone", true, ".mundane", ".magical", ".infused", ".arcane", ".true"));
        TileEntity.addMapping(TileSeedContainer.class, "resourcefulcrops:seed_container");
        File seeds = new File(folder, "seeds");
        seeds.mkdirs();
        CropsChecks.writeSeeds(seeds);
        Seeds.load(seeds);
        ResourcefulCrops.registerRecipes();

        World world = new EmptyWorld();
        world.initialize(new WorldSettings(1, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT));
        EntityPlayer player = new EntityPlayer(world, new GameProfile(new UUID(0, 1), "Test")) {
            @Override
            public boolean isSpectator() {
                return false;
            }
        };
        player.capabilities.allowEdit = true;
        CropsChecks.all(world, player);
        System.out.println(CropsChecks.failed == 0 ? "RESULT crops PASS" : "RESULT crops FAIL");
        System.exit(CropsChecks.failed == 0 ? 0 : 1);
    }

    private static int id = 3000;

    private static void block(String name, Block block) {
        Block.blockRegistry.register(id++, new ResourceLocation(ResourcefulCrops.MODID, name), block);
    }

    private static void item(String name, Item item) {
        Item.itemRegistry.register(name.equals("ore") ? Block.getIdFromBlock(ResourcefulCrops.ore) : 2000 + id++, new ResourceLocation(ResourcefulCrops.MODID, name), item);
    }

    private static void set(Class<?> owner, Object on, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(on, value);
    }

    private static final class EmptyWorld extends World {
        EmptyWorld() {
            super(new SaveHandlerMP(), new WorldInfo(new WorldSettings(1, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT), "crops"),
                    new WorldProviderSurface(), new Profiler(), false);
            provider.registerWorld(this);
            chunkProvider = createChunkProvider();
            getWorldInfo().setWorldTime(6000);
            calculateInitialSkylight();
        }

        @Override
        protected int getRenderDistanceChunks() {
            return 8;
        }

        @Override
        protected IChunkProvider createChunkProvider() {
            return new EmptyChunks(this);
        }
    }

    private static final class EmptyChunks implements IChunkProvider {
        private final World world;
        private final Map<Long, Chunk> chunks = new HashMap<>();

        EmptyChunks(World world) {
            this.world = world;
        }

        @Override
        public boolean chunkExists(int x, int z) {
            return true;
        }

        @Override
        public Chunk provideChunk(int x, int z) {
            long key = (long) x << 32 | z & 0xFFFFFFFFL;
            Chunk chunk = chunks.get(key);
            if (chunk == null) {
                chunks.put(key, chunk = new Chunk(world, x, z));
                chunk.generateSkylightMap();
                chunk.setChunkLoaded(true);
            }
            return chunk;
        }

        @Override
        public Chunk provideChunk(BlockPos pos) {
            return provideChunk(pos.getX() >> 4, pos.getZ() >> 4);
        }

        @Override
        public void populate(IChunkProvider provider, int x, int z) {
        }

        @Override
        public boolean func_177460_a(IChunkProvider provider, Chunk chunk, int x, int z) {
            return false;
        }

        @Override
        public boolean saveChunks(boolean all, IProgressUpdate progress) {
            return true;
        }

        @Override
        public boolean unloadQueuedChunks() {
            return false;
        }

        @Override
        public boolean canSave() {
            return false;
        }

        @Override
        public String makeString() {
            return "empty";
        }

        @Override
        public List<BiomeGenBase.SpawnListEntry> getPossibleCreatures(EnumCreatureType type, BlockPos pos) {
            return null;
        }

        @Override
        public BlockPos getStrongholdGen(World in, String name, BlockPos pos) {
            return null;
        }

        @Override
        public int getLoadedChunkCount() {
            return chunks.size();
        }

        @Override
        public void recreateStructures(Chunk chunk, int x, int z) {
        }

        @Override
        public void saveExtraData() {
        }
    }
}

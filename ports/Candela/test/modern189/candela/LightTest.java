package modern189.candela;

import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.Callable;

import com.google.common.util.concurrent.ListenableFuture;
import modern189.ports.Turn;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.ChunkProviderGenerate;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** What the test without the game cannot show: the mod is loaded and heard, both sides agree, and what new land costs. */
@Mod(modid = "candelatest", name = "Candela test", version = "1", dependencies = "after:candela;after:findmetest;after:drawerstest;after:mousetweakstest")
public class LightTest {
    private static final int WIDE = 20, PAIRS = 6, AREA = 6;
    private int ticks;
    private int stage;
    private BlockPos middle;
    private ListenableFuture<String> work;

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        Turn.join(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Turn.of(this)) {
            return;
        }
        try {
            ticks++;
            step(Minecraft.getMinecraft());
        } catch (Throwable t) {
            result("stage-" + stage, false, t.toString());
            t.printStackTrace();
            end();
        }
    }

    private void step(final Minecraft mc) throws Exception {
        if (stage == 0 && ticks == 20) {
            mc.gameSettings.pauseOnLostFocus = false;
            if (mc.theWorld == null) { // Or the one another test left open.
                mc.launchIntegratedServer("candelatest", "candelatest", new WorldSettings(189, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT));
            }
            next();
        } else if (stage == 1 && mc.thePlayer != null && ticks > 100) {
            mc.displayGuiScreen(null);
            middle = new BlockPos(mc.thePlayer.posX, 20, mc.thePlayer.posZ);
            work = onServer(mc, new Callable<String>() {
                @Override
                public String call() {
                    return build(mc.getIntegratedServer().worldServerForDimension(0));
                }
            });
            next();
        } else if (stage == 2 && ticks > 40 && work.isDone()) {
            result("server", work.get().startsWith("0 "), work.get() + " places wrong");
            int differ = 0;
            WorldServer server = mc.getIntegratedServer().worldServerForDimension(0);
            for (BlockPos pos : box()) {
                for (EnumSkyBlock type : EnumSkyBlock.values()) {
                    differ += mc.theWorld.getLightFor(type, pos) == server.getLightFor(type, pos) ? 0 : 1;
                }
            }
            result("client", differ == 0, differ + " places differ from the server's");
            work = onServer(mc, new Callable<String>() {
                @Override
                public String call() {
                    return border(mc.getIntegratedServer().worldServerForDimension(0));
                }
            });
            next();
        } else if (stage == 3 && work.isDone()) {
            result("border", work.get().equals("remembered true, 14 then 13"), work.get());
            work = onServer(mc, new Callable<String>() {
                @Override
                public String call() {
                    return land(mc.getIntegratedServer().worldServerForDimension(0));
                }
            });
            next();
        } else if (stage == 4 && work.isDone()) {
            result("land", true, work.get());
            end();
        }
    }

    private static ListenableFuture<String> onServer(Minecraft mc, Callable<String> work) {
        IntegratedServer server = mc.getIntegratedServer();
        return server.callFromMainThread(work);
    }

    private Iterable<BlockPos> box() {
        return BlockPos.getAllInBox(middle.add(-WIDE, -16, -WIDE), middle.add(WIDE, WIDE, WIDE));
    }

    /** A roof with a hole, a wall and lamps; then the roof is half gone. */
    private String build(World world) {
        IBlockState stone = Blocks.stone.getDefaultState();
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                if (x != 0 || z != 0) {
                    world.setBlockState(middle.add(x, 0, z), stone);
                }
            }
            world.setBlockState(middle.add(x, -4, 3), stone);
        }
        world.setBlockState(middle.add(-5, -8, 5), Blocks.glowstone.getDefaultState());
        world.setBlockState(middle.add(5, -8, -5), Blocks.glowstone.getDefaultState());
        for (int x = -9; x <= 0; x++) {
            for (int z = -9; z <= 9; z++) {
                world.setBlockToAir(middle.add(x, 0, z));
            }
        }
        world.setBlockToAir(middle.add(5, -8, -5));
        int wrong = 0, lit = 0;
        for (BlockPos pos : box()) {
            for (EnumSkyBlock type : EnumSkyBlock.values()) {
                wrong += world.getLightFor(type, pos) == rule(world, type, pos) ? 0 : 1;
            }
            lit += world.getLightFor(EnumSkyBlock.BLOCK, pos) > 0 ? 1 : 0;
        }
        return wrong + " of " + lit + " lit";
    }

    private static int rule(World world, EnumSkyBlock type, BlockPos pos) {
        if (type == EnumSkyBlock.SKY && world.canSeeSky(pos)) {
            return 15;
        }
        Block block = world.getBlockState(pos).getBlock();
        int own = block.getLightValue(world, pos), thick = block.getLightOpacity(world, pos);
        thick = thick >= 15 && own > 0 ? 1 : Math.max(1, thick);
        int most = type == EnumSkyBlock.SKY || thick >= 15 ? 0 : own;
        for (EnumFacing side : EnumFacing.values()) {
            most = Math.max(most, world.getLightFor(type, pos.offset(side)) - thick);
        }
        return most;
    }

    /** A lamp beside a chunk that is not there, which then comes. */
    private static String border(WorldServer world) {
        ChunkProviderServer provider = world.theChunkProviderServer;
        Chunk chunk = provider.loadChunk(5000, 5000);
        BlockPos lamp = new BlockPos(5000 * 16 + 15, 100, 5000 * 16 + 8);
        world.setBlockState(lamp, Blocks.glowstone.getDefaultState(), 2);
        boolean there = provider.chunkExists(5001, 5000);
        NBTTagCompound data = new NBTTagCompound();
        MinecraftForge.EVENT_BUS.post(new ChunkDataEvent.Save(chunk, data));
        Chunk next = provider.loadChunk(5001, 5000);
        return "remembered " + (!there && data.hasKey("candela")) + ", " + next.getLightFor(EnumSkyBlock.BLOCK, lamp.east()) + " then "
                + next.getLightFor(EnumSkyBlock.BLOCK, lamp.east(2));
    }

    /** New land of the usual kind, with trees and caves, made with the mod and without, in pairs. */
    private static String land(WorldServer world) {
        ChunkProviderServer provider = world.theChunkProviderServer;
        IChunkProvider flat = provider.serverChunkGenerator;
        provider.serverChunkGenerator = new ChunkProviderGenerate(world, 189, true, "");
        double[][] ms = new double[2][PAIRS];
        try {
            for (int pair = -1; pair < PAIRS; pair++) {
                for (int half = 0; half < 2; half++) {
                    int run = pair + half & 1;
                    LightEngine.enabled = run == 0;
                    long t = System.nanoTime();
                    for (int i = 0; i < AREA * AREA; i++) {
                        // The same land for both of a pair would be found in memory: a different place each time.
                        provider.loadChunk(6000 + (pair * 2 + half) * 40 + i % AREA, 6000 + i / AREA);
                    }
                    if (pair >= 0) {
                        ms[run][pair] = (System.nanoTime() - t) / 1e6 / (AREA * AREA);
                    }
                }
            }
        } finally {
            LightEngine.enabled = true;
            provider.serverChunkGenerator = flat;
        }
        Arrays.sort(ms[0]);
        Arrays.sort(ms[1]);
        return String.format(Locale.ROOT, "%.2f ms for a new chunk (%.2f to %.2f), without the mod %.2f (%.2f to %.2f)", ms[0][PAIRS / 2], ms[0][0], ms[0][PAIRS - 1],
                ms[1][PAIRS / 2], ms[1][0], ms[1][PAIRS - 1]);
    }

    private void next() {
        stage++;
        ticks = 0;
    }

    private void end() {
        MinecraftForge.EVENT_BUS.unregister(this);
        Turn.done(this);
    }

    private static void result(String name, boolean ok, String more) {
        System.out.println("RESULT candela-game-" + name + (ok ? " PASS " : " FAIL ") + more);
    }
}

package tehnut.resourceful.crops;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;

import com.google.common.util.concurrent.ListenableFuture;
import modern189.ports.Turn;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.fml.client.DefaultGuiFactory;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.client.config.GuiConfig;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

/** Plays through the mod in a new world, prints "RESULT … PASS" or FAIL for each part, in its turn. */
@Mod(modid = "cropstest", name = "Crops test", version = "1", dependencies = "after:resourcefulcrops")
public class CropsTest {
    private static final BlockPos FIELD = CropsChecks.FIELD;
    private final File config = new File(Loader.instance().getConfigDir(), "resourcefulcrops");
    private int ticks;
    private int stage;
    private ListenableFuture<?> work;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) throws Exception {
        File seeds = new File(config, "seeds");
        seeds.mkdirs();
        for (File old : seeds.listFiles()) {
            old.delete();
        }
        CropsChecks.writeSeeds(seeds);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        FMLCommonHandler.instance().bus().register(this);
        Turn.join(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Turn.of(this)) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        try {
            ticks++;
            step(mc);
        } catch (Throwable t) {
            CropsChecks.result("stage-" + stage, false, t);
            t.printStackTrace();
            FMLCommonHandler.instance().bus().unregister(this);
            Turn.done(this);
        }
    }

    private void step(Minecraft mc) throws Exception {
        if (stage == 0 && ticks == 20) {
            mc.gameSettings.pauseOnLostFocus = false;
            mc.launchIntegratedServer("cropstest", "cropstest", new WorldSettings(189, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            next();
        } else if (stage == 1 && mc.thePlayer != null && ticks > 60) {
            final IntegratedServer server = mc.getIntegratedServer();
            work = server.callFromMainThread(new Callable<Object>() {
                @Override
                public Object call() throws Exception {
                    EntityPlayerMP player = (EntityPlayerMP) server.getConfigurationManager().getPlayerList().get(0);
                    WorldServer world = player.getServerForPlayer();
                    CropsChecks.all(world, player);
                    show(world, player);
                    return null;
                }
            });
            next();
        } else if (stage == 2 && work.isDone()) {
            work.get(1, TimeUnit.SECONDS);
            next();
        } else if (stage == 3 && ticks > 60) {
            colors(mc);
            mc.gameSettings.hideGUI = true;
            next();
        } else if (stage == 4 && ticks > 5) {
            ScreenShotHelper.saveScreenshot(mc.mcDataDir, "crops-field.png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            mc.gameSettings.hideGUI = false;
            mc.displayGuiScreen(screen(mc));
            next();
        } else if (stage == 5 && ticks > 10) {
            ScreenShotHelper.saveScreenshot(mc.mcDataDir, "crops-config.png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            settings(mc, (GuiConfig) mc.currentScreen);
            FMLCommonHandler.instance().bus().unregister(this);
            Turn.done(this);
        }
    }

    private void next() {
        stage++;
        ticks = 0;
    }

    /** One of each of nine seeds, grown, for the picture. */
    private static void show(WorldServer world, EntityPlayerMP player) {
        CropsChecks.soil(world);
        String[] names = {"coal", "diamond", "emerald", "golden", "redstone", "lapis", "slimy", "creepy", "blazing"};
        for (int i = 0; i < 9; i++) {
            BlockPos pos = FIELD.add(i % 3 - 1, 0, i / 3 - 1);
            ItemStack seed = ResourcefulCrops.seed.stack("resourcefulcrops:" + names[i], 1);
            seed.getItem().onItemUse(seed, player, world, pos.down(), EnumFacing.UP, 0, 0, 0);
            world.setBlockState(pos, world.getBlockState(pos).withProperty(BlockCrops.AGE, 7), 3);
            player.inventory.setInventorySlotContents(i, i < 3 ? ResourcefulCrops.seed.stack("resourcefulcrops:" + names[i], 1)
                    : i < 5 ? ResourcefulCrops.shard.stack("resourcefulcrops:" + names[i], 1) : i < 7 ? ResourcefulCrops.pouch.stack("resourcefulcrops:" + names[i], 1)
                    : i == 7 ? new ItemStack(ResourcefulCrops.ore, 1, 1) : new ItemStack(ResourcefulCrops.stone, 1, 4));
        }
        world.setWorldTime(6000);
        world.setBlockState(FIELD.add(0, -1, 3), Blocks.stone.getDefaultState());
        player.playerNetServerHandler.setPlayerLocation(FIELD.getX() + 0.5, FIELD.getY(), FIELD.getZ() + 3.5, 180, 40);
    }

    private static void colors(Minecraft mc) {
        List<String> white = new ArrayList<>();
        int shown = 0;
        for (Seed seed : Seeds.all()) {
            if (seed.color == Seed.WHITE) {
                white.add(seed.name);
            }
        }
        Collections.sort(white);
        for (int i = 0; i < 9; i++) {
            BlockPos pos = FIELD.add(i % 3 - 1, 0, i / 3 - 1);
            Block block = mc.theWorld.getBlockState(pos).getBlock();
            shown += block == ResourcefulCrops.crop && block.colorMultiplier(mc.theWorld, pos, 0) != Seed.WHITE ? 1 : 0;
        }
        CropsChecks.result("colours", white.toString().equals("[boney, feathery]") && shown == 9, "white: " + white + ", " + shown + " crops in the client's world, coal "
                + Integer.toHexString(Seeds.get("resourcefulcrops:coal").color));
    }

    private static GuiScreen screen(Minecraft mc) {
        return ((DefaultGuiFactory) FMLClientHandler.instance().getGuiFactoryFor(Loader.instance().getIndexedModList().get("resourcefulcrops"))).createConfigGui(null);
    }

    /** What a player does: flips the first setting, presses Done; then resets it the same way. */
    private void settings(Minecraft mc, GuiConfig screen) throws Exception {
        File file = new File(config, "resourcefulcrops.cfg");
        int entries = screen.entryList.listEntries.size();
        boolean before = CropsConfig.rightClickHarvest;
        press(screen);
        boolean off = !CropsConfig.rightClickHarvest && new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).contains("B:\"Harvest with right click\"=false");
        mc.displayGuiScreen(screen(mc));
        press((GuiConfig) mc.currentScreen);
        CropsChecks.result("settings-screen", before && entries == 6 && off && CropsConfig.rightClickHarvest, entries + " settings, off " + off);
    }

    private static void press(GuiConfig screen) throws Exception {
        ((net.minecraftforge.fml.client.config.GuiConfigEntries.ButtonEntry) screen.entryList.listEntries.get(0)).valueButtonPressed(0);
        ReflectionHelper.findMethod(GuiScreen.class, screen, new String[] {"func_146284_a", "actionPerformed"}, net.minecraft.client.gui.GuiButton.class)
                .invoke(screen, new net.minecraft.client.gui.GuiButton(2000, 0, 0, "Done"));
    }
}

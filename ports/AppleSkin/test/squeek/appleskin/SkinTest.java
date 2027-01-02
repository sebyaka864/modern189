package squeek.appleskin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;

import com.google.common.util.concurrent.ListenableFuture;
import modern189.ports.Turn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.FoodStats;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.DefaultGuiFactory;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.client.config.GuiConfig;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.GL11;

/** In a new world: what reaches the client, pictures of the hunger bar and tooltips, and the settings screen. */
@Mod(modid = "skintest", name = "AppleSkin test", version = "1", dependencies = "after:appleskin")
public class SkinTest {
    private final List<String> seen = new ArrayList<>();
    private int ticks;
    private int stage;
    private ListenableFuture<float[]> work;

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        Turn.join(this);
    }

    @SubscribeEvent
    public void tooltip(RenderTooltipEvent.PostText event) {
        String text = event.getStack() == null ? "none" : event.getStack().getItem().getUnlocalizedName();
        if (!seen.contains(text)) {
            seen.add(text);
        }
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

    private void step(Minecraft mc) throws Exception {
        if (stage == 0 && ticks == 20) {
            mc.gameSettings.pauseOnLostFocus = false;
            mc.launchIntegratedServer("skintest", "skintest", new WorldSettings(189, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT));
            next();
        } else if (stage == 1 && mc.thePlayer != null && ticks > 80) {
            mc.displayGuiScreen(null);
            work = onServer(mc, false);
            next();
        } else if (stage == 2 && ticks > 10 && work.isDone()) {
            compare("sync", mc);
            next();
        } else if (stage == 3) {
            if (ticks % 7 == 0) {
                shoot(mc, "skin-hud-" + ticks / 7 + ".png");
            }
            if (ticks == 28) {
                mc.gameSettings.showDebugInfo = true;
                next();
            }
        } else if (stage == 4 && ticks > 5) {
            shoot(mc, "skin-f3.png");
            mc.gameSettings.showDebugInfo = false;
            mc.displayGuiScreen(new Tooltips());
            next();
        } else if (stage == 5 && ticks > 10) {
            shoot(mc, "skin-tooltips.png");
            int error = GL11.glGetError();
            result("tooltips", mc.currentScreen instanceof Tooltips && seen.containsAll(Arrays.asList("item.beefCooked", "tile.stone", "none")) && error == 0, seen + ", OpenGL " + error);
            mc.displayGuiScreen(new GuiInventory(mc.thePlayer));
            next();
        } else if (stage == 6 && ticks > 20) {
            shoot(mc, "skin-inventory.png");
            GuiScreen screen = ((DefaultGuiFactory) FMLClientHandler.instance().getGuiFactoryFor(Loader.instance().getIndexedModList().get("appleskin"))).createConfigGui(null);
            mc.displayGuiScreen(screen);
            next();
        } else if (stage == 7 && ticks > 10) {
            shoot(mc, "skin-config.png");
            int entries = ((GuiConfig) mc.currentScreen).entryList.listEntries.size();
            result("settings-screen", entries == 5, entries + " settings");
            mc.displayGuiScreen(null);
            work = onServer(mc, true);
            next();
        } else if (stage == 8 && work.isDone() && mc.thePlayer != null && mc.thePlayer.dimension == -1 && ticks > 40) {
            compare("dimension", mc);
            end();
        } else if (stage == 8 && ticks > 600) {
            throw new IllegalStateException("not in the Nether, " + work.isDone());
        }
    }

    private static ListenableFuture<float[]> onServer(Minecraft mc, final boolean travel) {
        final IntegratedServer server = mc.getIntegratedServer();
        return server.callFromMainThread(new Callable<float[]>() {
            @Override
            public float[] call() {
                EntityPlayerMP player = (EntityPlayerMP) server.getConfigurationManager().getPlayerList().get(0);
                FoodStats stats = player.getFoodStats();
                if (travel) {
                    player.setPortal(player.getPosition());
                    player.travelToDimension(-1);
                } else {
                    NBTTagCompound tag = new NBTTagCompound();
                    tag.setInteger("foodLevel", 13);
                    tag.setFloat("foodSaturationLevel", 7.5f);
                    tag.setFloat("foodExhaustionLevel", 2.5f);
                    stats.readNBT(tag);
                    player.inventory.setInventorySlotContents(0, new ItemStack(Items.cooked_beef, 3));
                    player.inventory.setInventorySlotContents(1, new ItemStack(Items.cookie, 5));
                    player.inventory.setInventorySlotContents(2, new ItemStack(Items.rotten_flesh));
                }
                return new float[] {stats.getFoodLevel(), stats.getSaturationLevel(), stats.foodExhaustionLevel};
            }
        });
    }

    private void compare(String name, Minecraft mc) throws Exception {
        float[] server = work.get(1, TimeUnit.SECONDS);
        FoodStats stats = mc.thePlayer.getFoodStats();
        float[] client = {stats.getFoodLevel(), stats.getSaturationLevel(), stats.foodExhaustionLevel};
        boolean same = server[2] > 2;
        for (int i = 0; i < 3; i++) {
            same &= Math.abs(server[i] - client[i]) < 0.3f;
        }
        result(name, same, "server " + Arrays.toString(server) + ", client " + Arrays.toString(client));
    }

    private static void shoot(Minecraft mc, String name) {
        ScreenShotHelper.saveScreenshot(mc.mcDataDir, name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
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
        System.out.println("RESULT skin-" + name + (ok ? " PASS " : " FAIL ") + more);
    }

    /** Under, above, at the left edge, and two that get no box. */
    private static final class Tooltips extends GuiScreen {
        @Override
        public void drawScreen(int mouseX, int mouseY, float partialTicks) {
            drawDefaultBackground();
            renderToolTip(new ItemStack(Items.cooked_beef), width / 2, 30);
            renderToolTip(new ItemStack(Items.golden_apple, 1, 1), width / 2, height - 5);
            renderToolTip(new ItemStack(Items.cake), -10, 30);
            renderToolTip(new ItemStack(Items.golden_carrot), -10, 80);
            renderToolTip(new ItemStack(Blocks.stone), width / 4, 30);
            drawHoveringText(Arrays.asList("Only words"), width / 4, 80);
            renderToolTip(new ItemStack(Items.cookie), width * 3 / 4, 30);
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    }
}

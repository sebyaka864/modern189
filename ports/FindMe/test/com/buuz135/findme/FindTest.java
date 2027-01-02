package com.buuz135.findme;

import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.util.concurrent.Callable;

import com.google.common.util.concurrent.ListenableFuture;
import modern189.ports.Turn;
import net.minecraft.block.BlockChest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/** In a new world: the key with an item in hand, over a slot and over JEI's list, and pictures of the marks. */
@Mod(modid = "findmetest", name = "FindMe test", version = "1", dependencies = "after:findme")
public class FindTest {
    private final Finder finder = Finder.INSTANCE;
    private int ticks;
    private int stage;
    private int[] mouse;
    private ListenableFuture<Boolean> work;

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        Turn.join(this);
    }

    /** The window is hidden: the mouse is where the test says. */
    @SubscribeEvent
    public void frame(TickEvent.RenderTickEvent event) throws Exception {
        if (event.phase == TickEvent.Phase.START && mouse != null) {
            Minecraft mc = Minecraft.getMinecraft();
            ScaledResolution scale = new ScaledResolution(mc);
            field(Mouse.class, "x").setInt(null, mouse[0] * mc.displayWidth / scale.getScaledWidth() + 1);
            field(Mouse.class, "y").setInt(null, (scale.getScaledHeight() - mouse[1]) * mc.displayHeight / scale.getScaledHeight() - 1);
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
            if (mc.theWorld == null) { // Or the one another test left open.
                mc.launchIntegratedServer("findmetest", "findmetest", new WorldSettings(189, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT));
            }
            next();
        } else if (stage == 1 && mc.thePlayer != null && ticks > 80) {
            mc.displayGuiScreen(null);
            work = onServer(mc, false);
            next();
        } else if (stage > 1 && ticks == 20) {
            next();
            then(mc, stage - 2);
        }
    }

    private void then(Minecraft mc, int step) throws Exception {
        GuiScreen screen = mc.currentScreen;
        switch (step) {
            case 1:
                work.get();
                press();
                break;
            case 2:
                shoot(mc, "findme-world");
                result("in-hand", screen == null && finder.found.size() == 3 && finder.said.equals("Found Diamond nearby"), finder.found + ", " + finder.said);
                work = onServer(mc, true);
                break;
            case 3:
                point((GuiContainer) screen, Items.stick);
                break;
            case 4:
                shoot(mc, "findme-chest");
                press();
                break;
            case 5:
                shoot(mc, "findme-none");
                result("none", screen instanceof GuiChest && finder.found.isEmpty() && finder.said.equals("No Stick within 8 blocks"), finder.said);
                point((GuiContainer) screen, Items.diamond);
                break;
            case 6:
                press();
                break;
            case 7:
                result("over-slot", screen == null && finder.found.size() == 3, screen + ", " + finder.found.size());
                mc.displayGuiScreen(new GuiInventory(mc.thePlayer));
                mouse = new int[] {new ScaledResolution(mc).getScaledWidth() - 30, 60};
                break;
            case 8:
                shoot(mc, "findme-jei");
                ItemStack pointed = finder.pointed(screen);
                result("over-jei", pointed != null && ((GuiContainer) screen).theSlot == null, String.valueOf(pointed));
                field(Finder.class, "server").set(finder, null);
                press();
                break;
            case 9:
                int error = GL11.glGetError();
                result("without-the-mod", screen instanceof GuiInventory && finder.said.equals("This server does not have FindMe") && error == 0, finder.said + ", OpenGL " + error);
                end();
                break;
            default:
        }
    }

    /** A wall with chests behind it, or the first of them opened. */
    private static ListenableFuture<Boolean> onServer(Minecraft mc, final boolean open) {
        final IntegratedServer server = mc.getIntegratedServer();
        return server.callFromMainThread(new Callable<Boolean>() {
            @Override
            public Boolean call() {
                EntityPlayerMP player = (EntityPlayerMP) server.getConfigurationManager().getPlayerList().get(0);
                World world = player.worldObj;
                if (open) {
                    player.displayGUIChest(((BlockChest) Blocks.chest).getLockableContainer(world, new BlockPos(2, 4, 6)));
                    return true;
                }
                player.playerNetServerHandler.setPlayerLocation(0.5, 4, -1.5, 0, 12);
                for (int x = -3; x <= 4; x++) {
                    world.setBlockState(new BlockPos(x, 4, 4), Blocks.stonebrick.getDefaultState());
                }
                fill(world, new BlockPos(-2, 4, 6), Items.diamond);
                fill(world, new BlockPos(2, 4, 6), Items.diamond);
                fill(world, new BlockPos(3, 4, 6), Items.apple);
                fill(world, new BlockPos(-3, 4, 2), Items.apple);
                world.setBlockState(new BlockPos(2, 4, 2), Blocks.ender_chest.getDefaultState());
                player.getInventoryEnderChest().setInventorySlotContents(0, new ItemStack(Items.diamond));
                player.inventory.setInventorySlotContents(0, new ItemStack(Items.diamond, 5));
                player.inventory.setInventorySlotContents(1, new ItemStack(Items.stick));
                return true;
            }
        });
    }

    private static void fill(World world, BlockPos pos, Item item) {
        world.setBlockState(pos, Blocks.chest.getDefaultState());
        TileEntityChest chest = (TileEntityChest) world.getTileEntity(pos);
        chest.setInventorySlotContents(4, new ItemStack(item, 7));
        chest.setInventorySlotContents(5, new ItemStack(Items.bread));
        chest.setInventorySlotContents(22, new ItemStack(item, 2));
    }

    /** At the player's own. */
    private void point(GuiContainer screen, Item item) {
        for (Slot slot : screen.inventorySlots.inventorySlots) {
            if (slot.inventory instanceof InventoryPlayer && slot.getHasStack() && slot.getStack().getItem() == item) {
                mouse = new int[] {screen.guiLeft + slot.xDisplayPosition + 8, screen.guiTop + slot.yDisplayPosition + 8};
            }
        }
    }

    private static void press() throws Exception {
        ByteBuffer events = (ByteBuffer) field(Keyboard.class, "readBuffer").get(null);
        events.compact();
        for (int down = 1; down >= 0; down--) {
            events.putInt(Keyboard.KEY_Y).put((byte) down).putInt(down * 'y').putLong(0).put((byte) 0);
        }
        events.flip();
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void shoot(Minecraft mc, String name) {
        ScreenShotHelper.saveScreenshot(mc.mcDataDir, name + ".png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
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
        System.out.println("RESULT findme-" + name + (ok ? " PASS " : " FAIL ") + more);
    }
}

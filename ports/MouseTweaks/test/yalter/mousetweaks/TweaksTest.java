package yalter.mousetweaks;

import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.Callable;

import com.google.common.util.concurrent.ListenableFuture;
import modern189.ports.Turn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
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
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/** A chest opened in a world, with clicks and the wheel put where the window's would be. The server's side is what counts. */
@Mod(modid = "mousetweakstest", name = "Mouse Tweaks test", version = "1", dependencies = "after:MouseTweaks;after:findmetest;after:drawerstest")
public class TweaksTest {
    private final Deque<Integer> path = new ArrayDeque<>();
    private int ticks;
    private int stage;
    private int over = -1;
    private boolean shift;
    private ListenableFuture<Boolean> work;

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        Turn.join(this);
    }

    /** One slot further in each picture. Before the mod looks. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void frame(TickEvent.RenderTickEvent event) throws Exception {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.START || !(mc.currentScreen instanceof GuiChest) || !Turn.of(this)) {
            return;
        }
        if (!path.isEmpty()) {
            over = path.poll();
        }
        if (over >= 0) {
            int[] at = pixel(over);
            field(Mouse.class, "x").setInt(null, at[0]);
            field(Mouse.class, "y").setInt(null, at[1]);
        }
        ((ByteBuffer) field(Keyboard.class, "keyDownBuffer").get(null)).put(Keyboard.KEY_LSHIFT, (byte) (shift ? 1 : 0));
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
                mc.launchIntegratedServer("tweakstest", "tweakstest", new WorldSettings(189, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT));
            }
            next();
        } else if (stage == 1 && mc.thePlayer != null && ticks > 40) {
            mc.displayGuiScreen(null);
            work = open(mc);
            next();
        } else if (stage > 1 && ticks == 12) {
            next();
            then(mc, stage - 2);
        }
    }

    private void then(Minecraft mc, int step) throws Exception {
        switch (step) {
            case 1:
                work.get();
                over = 8;
                break;
            case 2:
                send(0, true, 0);
                shift = true;
                break;
            case 3:
                for (int slot = 3; slot >= 0; slot--) {
                    path.add(slot);
                }
                break;
            case 4:
                send(0, false, 0);
                shift = false;
                result("shift-drag", row().equals("0 0 0 0") && diamonds(27, 63) == 80, row() + ", " + diamonds(27, 63) + " with the player");
                over = player();
                break;
            case 5:
                send(-1, false, -120 * 5);
                break;
            case 6:
                result("wheel-away", diamonds(0, 27) == 5 && diamonds(27, 63) == 75, diamonds(0, 27) + " in the chest");
                send(-1, false, 120 * 2);
                break;
            case 7:
                result("wheel-back", diamonds(0, 27) == 3 && diamonds(27, 63) == 77, diamonds(0, 27) + " in the chest");
                send(0, true, 0);
                send(0, false, 0);
                break;
            case 8:
                over = 9;
                break;
            case 9:
                send(1, true, 0);
                break;
            case 10:
                for (int slot : new int[] {10, 11, 12, 11}) {
                    path.add(slot);
                }
                break;
            case 11:
                send(1, false, 0);
                break;
            case 12:
                shoot(mc, "tweaks-right-drag");
                String placed = size(9) + " " + size(10) + " " + size(11) + " " + size(12);
                ItemStack held = server().getItemStack(), here = mc.thePlayer.inventory.getItemStack();
                result("right-drag", placed.equals("1 1 2 1") && held != null && here != null && held.stackSize == here.stackSize, placed + ", " + held + ", " + here);
                over = 20;
                break;
            case 13:
                send(0, true, 0);
                send(0, false, 0);
                break;
            case 14:
                int error = GL11.glGetError();
                result("the-same-on-both-sides", diamonds(0, 63) == 80 && server().getItemStack() == null && same(mc) && error == 0,
                        diamonds(0, 63) + " diamonds, OpenGL " + error);
                mc.displayGuiScreen(null);
                end();
                break;
            default:
        }
    }

    private static net.minecraft.entity.player.InventoryPlayer server() {
        return ((EntityPlayerMP) Minecraft.getMinecraft().getIntegratedServer().getConfigurationManager().getPlayerList().get(0)).inventory;
    }

    private static Container chest() {
        return server().player.openContainer;
    }

    private static int size(int slot) {
        ItemStack stack = chest().getSlot(slot).getStack();
        return stack == null ? 0 : stack.stackSize;
    }

    private static String row() {
        return size(0) + " " + size(1) + " " + size(2) + " " + size(3);
    }

    private static int diamonds(int from, int to) {
        int all = 0;
        for (int i = from; i < to; i++) {
            all += size(i);
        }
        return all;
    }

    /** The player's fullest slot, as the client sees it. */
    private static int player() {
        int best = 27;
        for (int i = 27; i < 63; i++) {
            best = size(i) > size(best) ? i : best;
        }
        return best;
    }

    private static boolean same(Minecraft mc) {
        for (int i = 0; i < 63; i++) {
            if (!ItemStack.areItemStacksEqual(mc.thePlayer.openContainer.getSlot(i).getStack(), chest().getSlot(i).getStack())) {
                return false;
            }
        }
        return true;
    }

    private static ListenableFuture<Boolean> open(Minecraft mc) {
        final IntegratedServer server = mc.getIntegratedServer();
        return server.callFromMainThread(new Callable<Boolean>() {
            @Override
            public Boolean call() {
                EntityPlayerMP player = (EntityPlayerMP) server.getConfigurationManager().getPlayerList().get(0);
                World world = player.worldObj;
                player.inventory.clear();
                BlockPos pos = new BlockPos(player.posX + 2, player.posY, player.posZ + 2);
                world.setBlockState(pos, Blocks.chest.getDefaultState());
                TileEntityChest chest = (TileEntityChest) world.getTileEntity(pos);
                for (int i = 0; i < 4; i++) {
                    chest.setInventorySlotContents(i, new ItemStack((Item) Items.diamond, 20));
                }
                player.displayGUIChest(chest);
                return true;
            }
        });
    }

    private static int[] pixel(int index) {
        Minecraft mc = Minecraft.getMinecraft();
        GuiContainer screen = (GuiContainer) mc.currentScreen;
        Slot slot = screen.inventorySlots.getSlot(index);
        ScaledResolution scale = new ScaledResolution(mc);
        int left = ObfuscationReflectionHelper.<Integer, GuiContainer>getPrivateValue(GuiContainer.class, screen, "guiLeft", "field_147003_i");
        int top = ObfuscationReflectionHelper.<Integer, GuiContainer>getPrivateValue(GuiContainer.class, screen, "guiTop", "field_147009_r");
        return new int[] {(left + slot.xDisplayPosition + 8) * mc.displayWidth / scale.getScaledWidth() + 1,
                (scale.getScaledHeight() - top - slot.yDisplayPosition - 8) * mc.displayHeight / scale.getScaledHeight() - 1};
    }

    /** As the window reports it: button, pressed, x, y from the bottom, wheel, time. */
    private void send(int button, boolean down, int wheel) throws Exception {
        int[] at = pixel(over);
        ByteBuffer events = (ByteBuffer) field(Mouse.class, "readBuffer").get(null);
        events.compact();
        events.put((byte) button).put((byte) (down ? 1 : 0)).putInt(at[0]).putInt(at[1]).putInt(wheel).putLong(0);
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
        System.out.println("RESULT tweaks-game-" + name + (ok ? " PASS " : " FAIL ") + more);
    }
}

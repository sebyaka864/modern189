package mezz.jei;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import mezz.jei.gui.Focus;
import mezz.jei.gui.ItemListOverlay;
import mezz.jei.gui.RecipesGui;
import mezz.jei.gui.ingredients.GuiItemStackFast;
import mezz.jei.gui.ingredients.GuiItemStackFastList;
import mezz.jei.util.ItemStackElement;
import modern189.ports.Turn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/** JEI in the game: its list drawn in batches and item by item must be the same picture, and its screens must work. */
@Mod(modid = "jeitest", name = "JEI test", version = "1", dependencies = "after:JEI;after:cropstest")
public class JeiTest {
    private int ticks;
    private int stage;
    private boolean compare;

    private static boolean crash;
    private static int batchedItems;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        GameRegistry.registerItem(new Item() {
            @Override
            public boolean hasEffect(ItemStack stack) {
                if (crash) {
                    throw new IllegalStateException("crashes on purpose");
                }
                return false;
            }
        }.setUnlocalizedName("broken").setCreativeTab(CreativeTabs.tabMisc), "broken");
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        FMLCommonHandler.instance().bus().register(this);
        MinecraftForge.EVENT_BUS.register(this);
        Turn.join(this);
    }

    private static void result(String name, boolean pass, Object detail) {
        System.out.println("RESULT jei-" + name + (pass ? " PASS " : " FAIL ") + detail);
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
            fail(t);
        }
    }

    private void fail(Throwable t) {
        result("stage-" + stage, false, t);
        t.printStackTrace();
        end();
    }

    private void end() {
        FMLCommonHandler.instance().bus().unregister(this);
        MinecraftForge.EVENT_BUS.unregister(this);
        Turn.done(this);
    }

    private void next() {
        stage++;
        ticks = 0;
    }

    private void step(Minecraft mc) throws Exception {
        if (stage == 0 && (mc.theWorld != null || ticks == 20)) {
            mc.gameSettings.pauseOnLostFocus = false;
            if (mc.theWorld == null) {
                mc.launchIntegratedServer("jeitest", "jeitest", new WorldSettings(189, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            }
            next();
        } else if (stage == 1 && mc.thePlayer != null && ticks > 40) {
            ItemRegistry items = Internal.getItemRegistry();
            result("started", items.getItemList().size() > 500, items.getItemList().size() + " items");
            mc.displayGuiScreen(new GuiInventory(mc.thePlayer));
            next();
        } else if (stage == 2 && ticks > 20) {
            result("list", list().isOpen(), mc.currentScreen);
            picture(mc, "jei-list.png");
            compare = true;
            next();
        } else if (stage == 3 && !compare && ticks > 5) {
            pages();
            list().setFilterText("@minecraft iron|gold");
            next();
        } else if (stage == 4 && ticks > 5) {
            List<ItemStackElement> found = filter().getItemList();
            result("search", found.size() > 10 && index() == 0, found.size() + " found");
            picture(mc, "jei-search.png");
            list().setFilterText("");
            new RecipesGui().showRecipes(new Focus(new ItemStack(Blocks.crafting_table)));
            next();
        } else if (stage == 5 && ticks > 5) {
            result("recipes", mc.currentScreen instanceof RecipesGui, mc.currentScreen);
            picture(mc, "jei-recipes.png");
            new RecipesGui().showUses(new Focus(new ItemStack(Blocks.planks)));
            next();
        } else if (stage == 6 && ticks > 5) {
            picture(mc, "jei-uses.png");
            mc.displayGuiScreen(new GuiChat());
            GuiEventHandler handler = (GuiEventHandler) field(ProxyCommonClient.class, "guiEventHandler").get(JustEnoughItems.getProxy());
            result("chat", field(GuiEventHandler.class, "inputHandler").get(handler) == null && field(GuiEventHandler.class, "previousGui").get(handler) == null
                    && !list().isOpen(), "");
            JustEnoughItems.getProxy().restartJEI();
            mc.displayGuiScreen(new GuiInventory(mc.thePlayer));
            next();
        } else if (stage == 7 && ticks > 5) {
            result("restarted", list().isOpen(), "");
            mc.displayGuiScreen(null);
            end();
        }
    }

    private static void picture(Minecraft mc, String name) {
        ScreenShotHelper.saveScreenshot(mc.mcDataDir, name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static ItemListOverlay list() {
        return Internal.getRuntime().getItemListOverlay();
    }

    private static ItemFilter filter() throws Exception {
        return (ItemFilter) field(ItemListOverlay.class, "itemFilter").get(list());
    }

    private static int index() throws Exception {
        return field(ItemListOverlay.class, "firstItemIndex").getInt(list());
    }

    /** All the way around, both ways, also when the last page is full. */
    private static void pages() throws Exception {
        int size = ((GuiItemStackFastList) field(ItemListOverlay.class, "guiItemStacks").get(list())).size();
        int all = filter().size();
        int pages = (all + size - 1) / size;
        Method next = ItemListOverlay.class.getDeclaredMethod("nextPage");
        Method previous = ItemListOverlay.class.getDeclaredMethod("previousPage");
        next.setAccessible(true);
        previous.setAccessible(true);
        int start = index();
        previous.invoke(list());
        int last = index();
        next.invoke(list());
        int first = index();
        for (int i = 0; i < pages; i++) {
            next.invoke(list());
        }
        result("pages", start == 0 && last == (pages - 1) * size && first == 0 && index() == 0, pages + " pages of " + size + ", last at " + last + " of " + all);
    }

    @SubscribeEvent
    public void draw(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (compare) {
            compare = false;
            try {
                compare(event.gui);
            } catch (Throwable t) {
                fail(t);
            }
        }
    }

    private static GuiItemStackFastList grid(GuiScreen screen, final boolean batched) {
        GuiItemStackFastList list = new GuiItemStackFastList();
        for (int y = 0; y + 18 <= screen.height; y += 18) {
            for (int x = 0; x + 18 <= screen.width; x += 18) {
                list.add(new GuiItemStackFast(x, y, 1) {
                    @Override
                    public boolean addToBatch(WorldRenderer renderer, boolean gui3d) {
                        boolean fits = batched && super.addToBatch(renderer, gui3d);
                        batchedItems += fits && getItemStack() != null ? 1 : 0;
                        return fits;
                    }
                });
            }
        }
        return list;
    }

    private static void compare(GuiScreen screen) throws Exception {
        Minecraft mc = screen.mc;
        GuiItemStackFastList batched = grid(screen, true), single = grid(screen, false);
        List<ItemStackElement> items = new ArrayList<>(filter().getItemList());
        // An enchanted item's glint moves with the clock.
        for (java.util.Iterator<ItemStackElement> i = items.iterator(); i.hasNext();) {
            if (i.next().getItemStack().hasEffect()) {
                i.remove();
            }
        }

        int different = 0, most = 0, drawn = 0, pages = 0;
        for (int first = 0; first < items.size(); first += single.size(), pages++) {
            byte[] a = pixels(mc, screen, single, first, items);
            byte[] b = pixels(mc, screen, batched, first, items);
            if (first == 0) {
                picture(mc, "jei-batched.png");
            }
            for (int i = 0; i < a.length; i += 4) {
                int off = 0;
                for (int c = 0; c < 3; c++) {
                    off = Math.max(off, Math.abs((a[i + c] & 255) - (b[i + c] & 255)));
                }
                different += off > 2 ? 1 : 0;
                most = Math.max(most, off);
                drawn += a[i] != 64 || a[i + 1] != 64 || a[i + 2] != 64 ? 1 : 0;
            }
        }
        // Without many in a batch the two pictures would be the same way twice.
        result("batched", batchedItems * 2 > items.size(), batchedItems + " of " + items.size() + " items");
        result("same-picture", drawn > 10000 && different * 2000L < drawn, different + " of " + drawn + " pixels differ, by at most " + most + ", " + pages + " pages of " + single.size());

        for (boolean batch : new boolean[] {true, false}) {
            List<ItemStackElement> broken = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                broken.add(ItemStackElement.create(new ItemStack(Blocks.stone)));
                broken.add(ItemStackElement.create(new ItemStack(GameRegistry.findItem("jeitest", "broken"))));
            }
            GuiItemStackFastList list = grid(screen, batch);
            list.set(0, broken);
            crash = true;
            list.render(mc, false, 0, 0);
            list.render(mc, false, 0, 0);
            list.set(0, broken);
            crash = false;
            boolean hidden = list.getFocusUnderMouse(5, 5) != null && list.getFocusUnderMouse(5, 5).getStack() != null
                    && (list.getFocusUnderMouse(23, 5) == null || list.getFocusUnderMouse(23, 5).getStack() == null);
            result(batch ? "broken-in-batch" : "broken-alone", hidden, "");
        }

        long[][] time = new long[2][12];
        for (int round = -3; round < 12; round++) {
            for (int k = 0; k < 2; k++) {
                int way = (round & 1) == 0 ? k : 1 - k;
                GuiItemStackFastList list = way == 0 ? single : batched;
                list.set(0, items);
                GL11.glFinish();
                long start = System.nanoTime();
                for (int i = 0; i < 10; i++) {
                    list.render(mc, false, 0, 0);
                }
                GL11.glFinish();
                if (round >= 0) {
                    time[way][round] = (System.nanoTime() - start) / 10000;
                }
            }
        }
        Arrays.sort(time[0]);
        Arrays.sort(time[1]);
        result("speed", time[1][6] < time[0][6], single.size() + " items, one by one " + time[0][6] + " us (" + time[0][0] + "-" + time[0][11]
                + "), batched " + time[1][6] + " us (" + time[1][0] + "-" + time[1][11] + ")");
    }

    private static byte[] pixels(Minecraft mc, GuiScreen screen, GuiItemStackFastList list, int first, List<ItemStackElement> items) {
        list.set(first, items);
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.disableDepth();
        Gui.drawRect(0, 0, screen.width, screen.height, 0xFF404040);
        GlStateManager.enableDepth();
        list.render(mc, false, 0, 0);
        ByteBuffer buffer = BufferUtils.createByteBuffer(mc.displayWidth * mc.displayHeight * 4);
        GL11.glReadPixels(0, 0, mc.displayWidth, mc.displayHeight, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);
        byte[] pixels = new byte[buffer.remaining()];
        buffer.get(pixels);
        return pixels;
    }
}

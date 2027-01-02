package com.blamejared.controlling;

import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

import modern189.ports.Turn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiKeyBindingList;
import net.minecraft.client.gui.GuiListExtended.IGuiListEntry;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.ScreenShotHelper;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/** Keys and clicks put where the window's would be, on the game's own Controls, with pictures. */
@Mod(modid = "controlstest", name = "Controlling test", version = "1", dependencies = "after:controlling")
public class ControlsTest {
    private static final int BACKSPACE = 14, ESCAPE = 1;
    private int ticks;
    private int stage;
    private int all;
    private int[] point;
    private boolean drawing;
    private GuiControls screen;

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        Turn.join(this);
    }

    /** As if the mouse were there. */
    @SubscribeEvent
    public void draw(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (point != null && !drawing) {
            drawing = true;
            MinecraftForge.EVENT_BUS.post(new GuiScreenEvent.DrawScreenEvent.Post(event.gui, point[0], point[1], 0));
            drawing = false;
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        // Every step has 6 ticks: what it sends is read in the next one.
        if (event.phase != TickEvent.Phase.END || !Turn.of(this) || ++ticks % 6 != 0 || ticks < 24) {
            return;
        }
        try {
            step(Minecraft.getMinecraft(), stage++);
        } catch (Throwable t) {
            result("step-" + (stage - 1), false, t.toString());
            t.printStackTrace();
            end();
        }
    }

    private void step(Minecraft mc, int step) throws Exception {
        KeyBinding chat = mc.gameSettings.keyBindChat, smooth = mc.gameSettings.keyBindSmoothCamera;
        switch (step) {
            case 0:
                chat.setKeyCode(mc.gameSettings.keyBindForward.getKeyCode());
                screen = new GuiControls(null, mc.gameSettings);
                mc.displayGuiScreen(screen);
                break;
            case 1:
                all = rows().length;
                shoot(mc, "controls-all");
                result("open", all > 30 && button("Show All") != null && button("Sort: None") != null && Keyboard.areRepeatEventsEnabled(), all + " rows");
                type('s', 31, false);
                type('p', 25, false);
                type('r', 19, false);
                break;
            case 2:
                shoot(mc, "controls-search");
                result("search", names().equals("[Movement, Sprint]") || names().contains("Sprint") && rows().length < 6, names());
                screen.setWorldAndResolution(mc, screen.width, screen.height);
                result("resize", rows().length < 6, names());
                type('\b', BACKSPACE, false);
                type('\b', BACKSPACE, true);
                type('\b', BACKSPACE, true);
                break;
            case 3:
                result("held-backspace", rows().length == all, rows().length + " rows");
                click(button("Show All"), 0);
                break;
            case 4:
                result("conflicts", names().contains("Walk Forwards") && names().contains("Open Chat") && !names().contains("Sneak"), names());
                GuiKeyBindingList list = screen.keyBindingList;
                point = new int[] {screen.width / 2 - 20, list.top + 4 + list.slotHeight * 3 / 2};
                break;
            case 5:
                shoot(mc, "controls-conflicts");
                point = null;
                click(button("Show Conflicts"), 0);
                break;
            case 6:
                result("unbound", names().contains("Toggle Cinematic Camera") && !names().contains("Sneak"), names());
                click(button("Show Unbound"), 0);
                click(button("Sort: None"), 0);
                break;
            case 7:
                shoot(mc, "controls-sorted");
                result("sorted", rows().length < all && rows().length > 25 && names().startsWith("[A") && !names().contains("-,"), names());
                click(button("Sort: A->Z"), 0);
                break;
            case 8:
                click(button("Sort: Z->A"), 0);
                break;
            case 9:
                screen.buttonId = smooth;
                type('g', 34, false);
                type('g', 34, true);
                break;
            case 10:
                result("bind", smooth.getKeyCode() == 34 && rows().length == all, "key " + smooth.getKeyCode() + ", " + rows().length + " rows");
                click(button("Reset Keys"), 0);
                break;
            case 11:
                shoot(mc, "controls-reset");
                result("reset-asks", smooth.getKeyCode() == 34 && button("Reset Keys") == null, "key " + smooth.getKeyCode());
                click(reset(), 0);
                break;
            case 12:
                result("reset", smooth.getKeyCode() == 0 && chat.getKeyCode() == 20 && button("Reset Keys") != null, "keys " + smooth.getKeyCode() + ", " + chat.getKeyCode());
                clickAt(screen.width / 2 - 100, reset().yPosition - 14, 0);
                type('z', 44, false);
                type('q', 16, false);
                break;
            case 13:
                shoot(mc, "controls-nothing");
                result("nothing", rows().length == 0, names());
                clickAt(screen.width / 2 - 100, reset().yPosition - 14, 1);
                break;
            case 14:
                result("right-click", rows().length == all, rows().length + " rows");
                type('x', 45, false);
                type('\0', ESCAPE, false);
                type('\0', ESCAPE, true);
                break;
            case 15:
                result("escape-clears", mc.currentScreen == screen && rows().length == all, rows().length + " rows");
                type('\0', ESCAPE, false);
                break;
            case 16:
                int error = GL11.glGetError();
                result("escape-closes", mc.currentScreen != screen && !Keyboard.areRepeatEventsEnabled() && error == 0, mc.currentScreen + ", OpenGL " + error);
                end();
                break;
            default:
        }
    }

    private IGuiListEntry[] rows() {
        return screen.keyBindingList.listEntries;
    }

    private String names() {
        List<String> names = new ArrayList<>();
        for (IGuiListEntry entry : rows()) {
            names.add(entry instanceof GuiKeyBindingList.KeyEntry ? ((GuiKeyBindingList.KeyEntry) entry).keyDesc : "-");
        }
        return names.toString();
    }

    private List<GuiButton> buttons() {
        return ObfuscationReflectionHelper.getPrivateValue(net.minecraft.client.gui.GuiScreen.class, screen, "buttonList", "field_146292_n");
    }

    private GuiButton button(String text) {
        for (GuiButton button : buttons()) {
            if (button.displayString.equals(text)) {
                return button;
            }
        }
        return null;
    }

    private GuiButton reset() {
        for (GuiButton button : buttons()) {
            if (button.id == 201) {
                return button;
            }
        }
        return null;
    }

    private void click(GuiButton button, int which) throws Exception {
        clickAt(button.xPosition + 10, button.yPosition + 10, which);
    }

    /** As the window reports it: button, pressed, x, y from the bottom, wheel, time. */
    private void clickAt(int x, int y, int which) throws Exception {
        Minecraft mc = Minecraft.getMinecraft();
        for (int down = 1; down >= 0; down--) {
            ByteBuffer events = events(Mouse.class);
            events.compact();
            events.put((byte) which).put((byte) down).putInt(x * mc.displayWidth / screen.width + 1)
                    .putInt((screen.height - y) * mc.displayHeight / screen.height - 1).putInt(0).putLong(0);
            events.flip();
        }
    }

    private static void type(char character, int key, boolean repeat) throws Exception {
        ByteBuffer events = events(Keyboard.class);
        events.compact();
        events.putInt(key).put((byte) 1).putInt(character).putLong(0).put((byte) (repeat ? 1 : 0));
        events.flip();
    }

    private static ByteBuffer events(Class<?> from) throws Exception {
        Field buffer = from.getDeclaredField("readBuffer");
        buffer.setAccessible(true);
        return (ByteBuffer) buffer.get(null);
    }

    private static void shoot(Minecraft mc, String name) {
        ScreenShotHelper.saveScreenshot(mc.mcDataDir, name + ".png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
    }

    private void end() {
        MinecraftForge.EVENT_BUS.unregister(this);
        Turn.done(this);
    }

    private static void result(String name, boolean ok, String more) {
        System.out.println("RESULT controls-" + name + (ok ? " PASS " : " FAIL ") + more);
    }
}

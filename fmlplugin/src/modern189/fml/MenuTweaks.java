package modern189.fml;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Iterator;
import java.util.List;

import org.lwjgl.opengl.Display;

import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Realms for 1.8.9 has been shut down, so its main menu button, its notifications (the main menu contacts
 * the Realms servers while they are on) and their switch in Options go away.
 * Minecraft classes are reached through their SRG names, the names they have at runtime.
 */
public class MenuTweaks {
    private static final int REALMS_BUTTON = 14;
    private static final int MODS_BUTTON = 6;
    private static final int SUPER_SECRET_BUTTON = 8675309;
    private static final int BROADCAST_BUTTON = 107;
    /** Skin, Sounds, Video, Controls, Language, Chat, Resource Packs, Snooper: row by row, left then right. */
    private static final int[] OPTIONS_GRID = {110, 106, 101, 100, 102, 103, 105, 104};

    private Field buttonId, buttonX, buttonY, buttonWidth, screenWidth;

    void setWindowTitle() {
        if ("Minecraft 1.8.9".equals(Display.getTitle())) {
            Display.setTitle("Minecraft 1.8.9 (modern189)");
        }
    }

    void disableRealmsNotifications() {
        try {
            Object settings = gameSettings();
            Object option = realmsNotificationsOption();
            Class<?> optionClass = option.getClass();
            Method get = settings.getClass().getMethod("func_74308_b", optionClass);
            if ((Boolean) get.invoke(settings, option)) {
                settings.getClass().getMethod("func_74306_a", optionClass, int.class).invoke(settings, option, 1);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("modern189: Realms notifications", e);
        }
    }

    @SubscribeEvent
    public void onInitGui(GuiScreenEvent.InitGuiEvent.Post event) {
        String screen = event.gui.getClass().getName();
        try {
            if (screen.equals("net.minecraft.client.gui.GuiMainMenu")) {
                if (removeButton(event.buttonList, REALMS_BUTTON)) {
                    widenModsButton(event.gui, event.buttonList);
                }
            } else if (screen.equals("net.minecraft.client.gui.GuiOptions")) {
                Object option = realmsNotificationsOption();
                int id = (Integer) option.getClass().getMethod("func_74381_c").invoke(option);
                removeButton(event.buttonList, id);
                if (removeButton(event.buttonList, SUPER_SECRET_BUTTON) & removeButton(event.buttonList, BROADCAST_BUTTON)) {
                    regridOptions(event.gui, event.buttonList);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("modern189: " + screen, e);
        }
    }

    private boolean removeButton(List<?> buttons, int id) throws ReflectiveOperationException {
        initFields();
        boolean removed = false;
        for (Iterator<?> it = buttons.iterator(); it.hasNext(); ) {
            if (buttonId.getInt(it.next()) == id) {
                it.remove();
                removed = true;
            }
        }
        return removed;
    }

    /**
     * With Super Secret Settings (shader toy) and Broadcast Settings (Twitch, shut down in 2016) gone, the
     * eight screen buttons fill four rows of two again. Left as is if another mod changed the screen.
     */
    private void regridOptions(Object gui, List<?> buttons) throws ReflectiveOperationException {
        Object[] grid = new Object[OPTIONS_GRID.length];
        for (Object b : buttons) {
            int id = buttonId.getInt(b);
            for (int i = 0; i < OPTIONS_GRID.length; i++) {
                if (OPTIONS_GRID[i] == id) {
                    grid[i] = b;
                }
            }
        }
        for (Object b : grid) {
            if (b == null) {
                return;
            }
        }
        int top = buttonY.getInt(grid[0]);
        int center = screenWidth.getInt(gui) / 2;
        for (int i = 0; i < grid.length; i++) {
            buttonX.setInt(grid[i], i % 2 == 0 ? center - 155 : center + 5);
            buttonY.setInt(grid[i], top + (i / 2) * 24);
        }
    }

    private void widenModsButton(Object gui, List<?> buttons) throws ReflectiveOperationException {
        for (Object b : buttons) {
            if (buttonId.getInt(b) == MODS_BUTTON) {
                buttonX.setInt(b, screenWidth.getInt(gui) / 2 - 100);
                buttonWidth.setInt(b, 200);
            }
        }
    }

    private void initFields() throws ReflectiveOperationException {
        if (buttonId == null) {
            Class<?> button = Class.forName("net.minecraft.client.gui.GuiButton");
            buttonId = field(button, "field_146127_k");
            buttonX = field(button, "field_146128_h");
            buttonY = field(button, "field_146129_i");
            buttonWidth = field(button, "field_146120_f");
            screenWidth = field(Class.forName("net.minecraft.client.gui.GuiScreen"), "field_146294_l");
        }
    }

    private static Object gameSettings() throws ReflectiveOperationException {
        Class<?> mc = Class.forName("net.minecraft.client.Minecraft");
        Object minecraft = mc.getMethod("func_71410_x").invoke(null);
        return field(mc, "field_71474_y").get(minecraft);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object realmsNotificationsOption() throws ClassNotFoundException {
        Class options = Class.forName("net.minecraft.client.settings.GameSettings$Options");
        return Enum.valueOf(options, "REALMS_NOTIFICATIONS");
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}

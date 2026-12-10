package modern189.fml;

import java.lang.reflect.Field;
import java.util.Iterator;
import java.util.List;

import org.lwjgl.opengl.Display;

import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Minecraft classes are reached through their SRG field names, the names they have at runtime. */
public class MenuTweaks {
    private static final int REALMS_BUTTON = 14;
    private static final int MODS_BUTTON = 6;

    private Field buttonId, buttonX, buttonWidth, screenWidth;

    void setWindowTitle() {
        if ("Minecraft 1.8.9".equals(Display.getTitle())) {
            Display.setTitle("Minecraft 1.8.9 (modern189)");
        }
    }

    /** Realms for 1.8.9 has been shut down: drop its button and give the Mods button the whole row. */
    @SubscribeEvent
    public void onInitGui(GuiScreenEvent.InitGuiEvent.Post event) {
        Object gui = event.gui;
        if (!gui.getClass().getName().equals("net.minecraft.client.gui.GuiMainMenu")) {
            return;
        }
        List<?> buttons = event.buttonList;
        try {
            if (buttonId == null) {
                Class<?> button = Class.forName("net.minecraft.client.gui.GuiButton");
                buttonId = field(button, "field_146127_k");
                buttonX = field(button, "field_146128_h");
                buttonWidth = field(button, "field_146120_f");
                screenWidth = field(Class.forName("net.minecraft.client.gui.GuiScreen"), "field_146294_l");
            }
            boolean removed = false;
            for (Iterator<?> it = buttons.iterator(); it.hasNext(); ) {
                if (buttonId.getInt(it.next()) == REALMS_BUTTON) {
                    it.remove();
                    removed = true;
                }
            }
            if (!removed) {
                return;
            }
            for (Object b : buttons) {
                if (buttonId.getInt(b) == MODS_BUTTON) {
                    buttonX.setInt(b, screenWidth.getInt(gui) / 2 - 100);
                    buttonWidth.setInt(b, 200);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("modern189: main menu layout", e);
        }
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}

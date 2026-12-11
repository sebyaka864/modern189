package modern189.fml;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.ForgeVersion;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * When Forge's version check finds a newer modern189 and the game runs from a Prism/MultiMC instance, the main menu
 * gets an "Update to ..." button next to Mods: the boot agent's Updater downloads the release's Prism zip and puts
 * its files into the instance, and the next start runs the new version. Worlds, options and Java settings stay.
 */
public class UpdateButton {
    private static final String MENU = "net.minecraft.client.gui.GuiMainMenu";
    private static final int ID = 0x6d189010, MODS_BUTTON = 6;

    private Method instanceDir, start, status;
    private Field buttonId, buttonX, buttonY, buttonWidth, buttonText, buttonEnabled, buttonList, screenWidth;
    private Constructor<?> newButton;
    private boolean unavailable;
    private String target;

    @SubscribeEvent
    public void onDraw(GuiScreenEvent.DrawScreenEvent.Pre event) {
        if (unavailable || !MENU.equals(event.gui.getClass().getName())) {
            return;
        }
        try {
            if (!init()) {
                return;
            }
            String version = outdatedVersion();
            if (version == null) {
                return;
            }
            List<Object> buttons = buttons(event.gui);
            Object button = find(buttons, ID);
            Object mods = find(buttons, MODS_BUTTON);
            if (button == null && mods != null) {
                int center = screenWidth.getInt(event.gui) / 2;
                buttonX.setInt(mods, center - 100);
                buttonWidth.setInt(mods, 98);
                button = newButton.newInstance(ID, center + 2, buttonY.getInt(mods), 98, 20, "");
                buttons.add(button);
            }
            if (button != null) {
                String s = (String) status.invoke(null);
                buttonText.set(button, s.startsWith("downloading:") ? "Downloading " + s.substring(12) + "%"
                        : s.equals("ready") ? "Restart to update" : s.startsWith("failed") ? "Update failed, retry"
                        : "Update to " + version);
                buttonEnabled.setBoolean(button, !s.equals("ready") && !s.startsWith("downloading"));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            unavailable = true;
            System.out.println("[modern189] update button off: " + e);
        }
    }

    @SubscribeEvent
    public void onAction(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (unavailable || target == null || !MENU.equals(event.gui.getClass().getName())) {
            return;
        }
        try {
            if (buttonId.getInt(event.button) == ID) {
                start.invoke(null, target);
                event.setCanceled(true);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            unavailable = true;
            System.out.println("[modern189] update button off: " + e);
        }
    }

    /** Only from a launcher instance made from a modern189 zip, with the boot agent's updater present. */
    private boolean init() throws ReflectiveOperationException {
        if (start != null) {
            return true;
        }
        Class<?> updater;
        try {
            updater = Class.forName("dev.modern189.boot.Updater");
        } catch (ClassNotFoundException e) {
            unavailable = true;
            return false;
        }
        instanceDir = updater.getMethod("instanceDir");
        if (instanceDir.invoke(null) == null) {
            unavailable = true;
            return false;
        }
        status = updater.getMethod("status");
        Class<?> button = Class.forName("net.minecraft.client.gui.GuiButton");
        buttonId = field(button, "field_146127_k");
        buttonX = field(button, "field_146128_h");
        buttonY = field(button, "field_146129_i");
        buttonWidth = field(button, "field_146120_f");
        buttonText = field(button, "field_146126_j");
        buttonEnabled = field(button, "field_146124_l");
        Class<?> screen = Class.forName("net.minecraft.client.gui.GuiScreen");
        buttonList = field(screen, "field_146292_n");
        screenWidth = field(screen, "field_146294_l");
        newButton = button.getConstructor(int.class, int.class, int.class, int.class, int.class, String.class);
        start = updater.getMethod("start", String.class);
        return true;
    }

    private String outdatedVersion() {
        if (target != null) {
            return target;
        }
        ModContainer mod = Loader.instance().getIndexedModList().get("modern189");
        ForgeVersion.CheckResult result = mod == null ? null : ForgeVersion.getResult(mod);
        if (result != null && result.target != null
                && (result.status == ForgeVersion.Status.OUTDATED || result.status == ForgeVersion.Status.BETA_OUTDATED)) {
            target = result.target.toString();
        }
        return target;
    }

    @SuppressWarnings("unchecked")
    private List<Object> buttons(Object gui) throws IllegalAccessException {
        return (List<Object>) buttonList.get(gui);
    }

    private Object find(List<Object> buttons, int id) throws IllegalAccessException {
        for (Object b : buttons) {
            if (buttonId.getInt(b) == id) {
                return b;
            }
        }
        return null;
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}

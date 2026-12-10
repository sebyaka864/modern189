package modern189.fml;

import java.awt.Desktop;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Cleanroom-style extras for Forge's Mods screen: Website, Report Bug, favorites (kept on top of the list and
 * starred) and a switch that hides libraries. The screen's own list is filtered after Forge rebuilds it, so search
 * and sorting keep working.
 */
public class ModListTweaks {
    private static final String SCREEN = "net.minecraftforge.fml.client.GuiModList";
    private static final int WEBSITE = 0x6d189001, ISSUES = 0x6d189002, FAVORITE = 0x6d189003, LIBRARIES = 0x6d189004;
    private static final Set<String> CORE = new HashSet<String>(Arrays.asList("mcp", "FML", "Forge"));
    /** Forge itself, FML and MCP: always loaded and never configured here, so modern189's own entry stands for them. */
    static final Set<String> LOADER = new HashSet<String>(Arrays.asList("mcp", "FML", "Forge"));
    private static final String STAR = "★";

    private final File file = new File(Loader.instance().getConfigDir(), "modern189-modlist.properties");
    private final Set<String> favorites = new TreeSet<String>();
    private boolean hideLibraries;

    private Field buttonId, buttonEnabled, buttonText, buttonList, mods, selectedMod, selected, sorted, modList, slotSelected;
    private Field listTop, listBottom, listRight, listScroll, fontRenderer;
    private Method selectModIndex, drawString;
    private Constructor<?> newButton;
    private List<ModContainer> lastShown;

    public ModListTweaks() {
        load();
    }

    @SubscribeEvent
    public void onInit(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!SCREEN.equals(event.gui.getClass().getName())) {
            return;
        }
        try {
            init(event.gui.getClass());
            int width = intField(event.gui, "field_146294_l");
            int height = intField(event.gui, "field_146295_m");
            int left = listRight.getInt(modList.get(event.gui)) + 10;
            int row = Math.min(width - left - 10, 320);
            int x = (left + width) / 2 - row / 2;
            int w = (row - 6) / 4;
            List<Object> buttons = cast(event.buttonList);
            buttons.add(newButton.newInstance(WEBSITE, x, height - 62, w, 20, "Website"));
            buttons.add(newButton.newInstance(ISSUES, x + (w + 2), height - 62, w, 20, "Report Bug"));
            buttons.add(newButton.newInstance(FAVORITE, x + 2 * (w + 2), height - 62, w, 20, STAR + " Favorite"));
            buttons.add(newButton.newInstance(LIBRARIES, x + 3 * (w + 2), height - 62, w, 20, ""));
            lastShown = null;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("modern189: Mods screen", e);
        }
    }

    @SubscribeEvent
    public void onAction(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (!SCREEN.equals(event.gui.getClass().getName())) {
            return;
        }
        try {
            ModContainer mod = (ModContainer) selectedMod.get(event.gui);
            int id = buttonId.getInt(event.button);
            if (id == WEBSITE && mod != null) {
                open(website(mod));
            } else if (id == ISSUES && mod != null) {
                open(issues(mod));
            } else if (id == FAVORITE && mod != null) {
                if (!favorites.remove(mod.getModId())) {
                    favorites.add(mod.getModId());
                }
                save();
                sorted.setBoolean(event.gui, false);
                lastShown = null;
            } else if (id == LIBRARIES) {
                hideLibraries = !hideLibraries;
                save();
                sorted.setBoolean(event.gui, false);
                lastShown = null;
            } else {
                return;
            }
            event.setCanceled(true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("modern189: Mods screen", e);
        }
    }

    @SubscribeEvent
    public void onDrawPre(GuiScreenEvent.DrawScreenEvent.Pre event) {
        if (!SCREEN.equals(event.gui.getClass().getName()) || modList == null) {
            return;
        }
        try {
            List<ModContainer> list = cast(mods.get(event.gui));
            if (!list.equals(lastShown)) {
                arrange(list);
                ModContainer mod = (ModContainer) selectedMod.get(event.gui);
                int index = list.indexOf(mod);
                if (mod != null && index < 0) {
                    selectModIndex.invoke(event.gui, -1);
                } else {
                    selected.setInt(event.gui, index);
                    slotSelected.setInt(modList.get(event.gui), index);
                }
                lastShown = new ArrayList<ModContainer>(list);
            }
            ModContainer mod = (ModContainer) selectedMod.get(event.gui);
            for (Object b : cast(buttonList.get(event.gui))) {
                int id = buttonId.getInt(b);
                if (id == WEBSITE) {
                    buttonEnabled.setBoolean(b, mod != null && website(mod) != null);
                } else if (id == ISSUES) {
                    buttonEnabled.setBoolean(b, mod != null && issues(mod) != null);
                } else if (id == FAVORITE) {
                    buttonEnabled.setBoolean(b, mod != null);
                    buttonText.set(b, mod != null && favorites.contains(mod.getModId()) ? "Unfavorite" : STAR + " Favorite");
                } else if (id == LIBRARIES) {
                    buttonText.set(b, hideLibraries ? "Show Libs" : "Hide Libs");
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("modern189: Mods screen", e);
        }
    }

    @SubscribeEvent
    public void onDrawPost(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!SCREEN.equals(event.gui.getClass().getName()) || modList == null || favorites.isEmpty()) {
            return;
        }
        try {
            Object slots = modList.get(event.gui);
            int top = listTop.getInt(slots), bottom = listBottom.getInt(slots), right = listRight.getInt(slots);
            float scroll = listScroll.getFloat(slots);
            Object font = fontRenderer.get(Class.forName("net.minecraft.client.Minecraft").getMethod("func_71410_x").invoke(null));
            List<ModContainer> list = cast(mods.get(event.gui));
            for (int i = 0; i < list.size(); i++) {
                int y = (int) (top + 4 + i * 35 - scroll) + 2;
                if (y >= top && y + 9 <= bottom && favorites.contains(list.get(i).getModId())) {
                    drawString.invoke(font, STAR, (float) (right - 16), (float) y, 0xFFD700);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("modern189: Mods screen", e);
        }
    }

    private void arrange(List<ModContainer> list) {
        for (int i = list.size() - 1; i >= 0; i--) {
            if (LOADER.contains(list.get(i).getModId())) {
                list.remove(i);
            }
        }
        if (hideLibraries) {
            for (int i = list.size() - 1; i >= 0; i--) {
                if (isLibrary(list.get(i)) && !favorites.contains(list.get(i).getModId())) {
                    list.remove(i);
                }
            }
        }
        List<ModContainer> favored = new ArrayList<ModContainer>();
        for (int i = 0; i < list.size(); ) {
            if (favorites.contains(list.get(i).getModId())) {
                favored.add(list.remove(i));
            } else {
                i++;
            }
        }
        list.addAll(0, favored);
    }

    static boolean isLibrary(ModContainer mod) {
        if (CORE.contains(mod.getModId())) {
            return true;
        }
        String id = (mod.getModId() + " " + mod.getName()).toLowerCase(Locale.ROOT);
        return id.contains("lib") || id.contains("core") || id.contains("api");
    }

    private static String website(ModContainer mod) {
        String url = mod.getMetadata().url;
        if (url == null || url.trim().isEmpty()) {
            return null;
        }
        url = url.trim();
        return url.startsWith("http://") || url.startsWith("https://") ? url : "https://" + url;
    }

    /** GitHub projects get their issue tracker; 1.8.9 mod metadata has no field for it. */
    private static String issues(ModContainer mod) {
        String url = website(mod);
        if (url == null) {
            return null;
        }
        String[] parts = url.replaceFirst("^https?://(www\\.)?", "").split("[/?#]");
        if (parts.length >= 3 && parts[0].equalsIgnoreCase("github.com") && !parts[1].isEmpty() && !parts[2].isEmpty()) {
            return "https://github.com/" + parts[1] + "/" + parts[2] + "/issues";
        }
        return null;
    }

    private static void open(String url) {
        if (url == null) {
            return;
        }
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
                return;
            }
        } catch (Exception ignored) {
        }
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        String[] cmd = os.contains("win") ? new String[] {"rundll32", "url.dll,FileProtocolHandler", url}
                : os.contains("mac") ? new String[] {"open", url} : new String[] {"xdg-open", url};
        try {
            new ProcessBuilder(cmd).start();
        } catch (IOException e) {
            System.err.println("[modern189] cannot open " + url + ": " + e);
        }
    }

    private void load() {
        if (!file.isFile()) {
            return;
        }
        Properties p = new Properties();
        InputStream in = null;
        try {
            in = new FileInputStream(file);
            p.load(in);
        } catch (IOException e) {
            System.err.println("[modern189] cannot read " + file + ": " + e);
        } finally {
            close(in);
        }
        hideLibraries = Boolean.parseBoolean(p.getProperty("hideLibraries", "false"));
        for (String id : p.getProperty("favorites", "").split(",")) {
            if (!id.trim().isEmpty()) {
                favorites.add(id.trim());
            }
        }
    }

    private void save() {
        Properties p = new Properties();
        p.setProperty("hideLibraries", String.valueOf(hideLibraries));
        StringBuilder ids = new StringBuilder();
        for (String id : favorites) {
            ids.append(ids.length() == 0 ? "" : ",").append(id);
        }
        p.setProperty("favorites", ids.toString());
        OutputStream out = null;
        try {
            out = new FileOutputStream(file);
            p.store(out, "modern189 Mods screen");
        } catch (IOException e) {
            System.err.println("[modern189] cannot write " + file + ": " + e);
        } finally {
            close(out);
        }
    }

    private static void close(java.io.Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (IOException ignored) {
            }
        }
    }

    private void init(Class<?> screen) throws ReflectiveOperationException {
        if (modList != null) {
            return;
        }
        Class<?> button = Class.forName("net.minecraft.client.gui.GuiButton");
        buttonId = makeAccessible(button.getDeclaredField("field_146127_k"));
        buttonEnabled = makeAccessible(button.getDeclaredField("field_146124_l"));
        buttonText = makeAccessible(button.getDeclaredField("field_146126_j"));
        newButton = button.getConstructor(int.class, int.class, int.class, int.class, int.class, String.class);
        mods = makeAccessible(screen.getDeclaredField("mods"));
        selectedMod = makeAccessible(screen.getDeclaredField("selectedMod"));
        selected = makeAccessible(screen.getDeclaredField("selected"));
        sorted = makeAccessible(screen.getDeclaredField("sorted"));
        buttonList = makeAccessible(Class.forName("net.minecraft.client.gui.GuiScreen").getDeclaredField("field_146292_n"));
        selectModIndex = screen.getMethod("selectModIndex", int.class);
        Class<?> scrolling = Class.forName("net.minecraftforge.fml.client.GuiScrollingList");
        slotSelected = makeAccessible(scrolling.getDeclaredField("selectedIndex"));
        listTop = makeAccessible(scrolling.getDeclaredField("top"));
        listBottom = makeAccessible(scrolling.getDeclaredField("bottom"));
        listRight = makeAccessible(scrolling.getDeclaredField("right"));
        listScroll = makeAccessible(scrolling.getDeclaredField("scrollDistance"));
        Class<?> mc = Class.forName("net.minecraft.client.Minecraft");
        fontRenderer = makeAccessible(mc.getDeclaredField("field_71466_p"));
        drawString = Class.forName("net.minecraft.client.gui.FontRenderer")
                .getMethod("func_175063_a", String.class, float.class, float.class, int.class);
        modList = makeAccessible(screen.getDeclaredField("modList"));
    }

    private static int intField(Object gui, String name) throws ReflectiveOperationException {
        return makeAccessible(Class.forName("net.minecraft.client.gui.GuiScreen").getDeclaredField(name)).getInt(gui);
    }

    private static Field makeAccessible(Field f) {
        f.setAccessible(true);
        return f;
    }

    @SuppressWarnings("unchecked")
    private static <T> List<T> cast(Object list) {
        return (List<T>) list;
    }
}

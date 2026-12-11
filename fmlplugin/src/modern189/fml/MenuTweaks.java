package modern189.fml;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Iterator;
import java.util.List;

import org.lwjgl.opengl.Display;

import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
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
    private static final int SNOOPER_BUTTON = 104;
    static final int SETTINGS_BUTTON = 0x6d189011, NINEFIX_BUTTON = 0x6d189012;
    /** Skin, Sounds, Video, Controls, Language, Chat, Resource Packs, modern189: row by row, left then right. */
    private static final int[] OPTIONS_GRID = {110, 106, 101, 100, 102, 103, 105, SETTINGS_BUTTON};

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
        } catch (ReflectiveOperationException | RuntimeException e) {
            Failures.report("Realms notifications", e);
        }
    }

    /** Twitch's stream keys (start/stop, pause, commercial, microphone): off Controls, unbound, never pressed. */
    static final String[] TWITCH_KEYS = {"field_152396_an", "field_152397_ao", "field_152398_ap", "field_152399_aq"};

    void disableTwitchKeys() {
        try {
            Object settings = gameSettings();
            Class<?> keyBinding = Class.forName("net.minecraft.client.settings.KeyBinding");
            Field all = field(settings.getClass(), "field_74324_K");
            List<Object> kept = new java.util.ArrayList<Object>(java.util.Arrays.asList((Object[]) all.get(settings)));
            @SuppressWarnings("unchecked")
            List<Object> registry = (List<Object>) field(keyBinding, "field_74516_a").get(null);
            Method setKey = keyBinding.getMethod("func_151462_b", int.class);
            for (String name : TWITCH_KEYS) {
                Object key = field(settings.getClass(), name).get(settings);
                setKey.invoke(key, 0);
                kept.remove(key);
                registry.remove(key);
            }
            Object array = java.lang.reflect.Array.newInstance(keyBinding, kept.size());
            all.set(settings, kept.toArray((Object[]) array));
            // Controls sizes its list by keys plus categories: a category left with no keys is an empty last row,
            // which crashed the screen when scrolled to the bottom.
            Method category = keyBinding.getMethod("func_151466_e");
            java.util.Set<String> used = new java.util.HashSet<String>();
            for (Object key : kept) {
                used.add((String) category.invoke(key));
            }
            @SuppressWarnings("unchecked")
            java.util.Set<String> categories = (java.util.Set<String>) field(keyBinding, "field_151473_c").get(null);
            if (!used.contains("key.categories.stream")) {
                categories.remove("key.categories.stream");
            }
            keyBinding.getMethod("func_74508_b").invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Failures.report("Twitch keys", e);
        }
    }

    /**
     * The snooper sent hardware and play statistics to Mojang every 15 minutes, from the client and from the
     * singleplayer server; both ask this setting before each send. Its server is gone, and the switch leaves Options.
     */
    void disableSnooper() {
        try {
            Object settings = gameSettings();
            field(settings.getClass(), "field_74355_t").setBoolean(settings, false);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Failures.report("snooper", e);
        }
    }

    @SuppressWarnings("unchecked")
    @SubscribeEvent
    public void onInitGui(GuiScreenEvent.InitGuiEvent.Post event) {
        String screen = event.gui.getClass().getName();
        try {
            if (screen.equals("net.minecraft.client.gui.GuiMainMenu")) {
                reportStartup();
                if (removeButton(event.buttonList, REALMS_BUTTON)) {
                    widenModsButton(event.gui, event.buttonList);
                }
            } else if (screen.contains("Settings")) {
                removeAnaglyph(event.gui, event.buttonList);
            } else if (screen.equals("net.minecraft.client.gui.GuiOptions")) {
                Object option = realmsNotificationsOption();
                int id = (Integer) option.getClass().getMethod("func_74381_c").invoke(option);
                removeButton(event.buttonList, id);
                replaceSnooper(event.buttonList);
                if (removeButton(event.buttonList, SUPER_SECRET_BUTTON) & removeButton(event.buttonList, BROADCAST_BUTTON)) {
                    regridOptions(event.gui, event.buttonList);
                }
            } else if (screen.equals("modern189.fml.ConfigGui") && Loader.isModLoaded("ninefix")) {
                initFields();
                ((List<Object>) (List<?>) event.buttonList).add(Class.forName("net.minecraft.client.gui.GuiButton")
                        .getConstructor(int.class, int.class, int.class, int.class, int.class, String.class)
                        .newInstance(NINEFIX_BUTTON, screenWidth.getInt(event.gui) - 105, 5, 100, 20, "NineFix Settings..."));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            Failures.report("screen tweaks for " + screen, e);
        }
    }

    /** The modern189 button opens its settings; from there, NineFix's settings open on top. */
    @SubscribeEvent
    public void onAction(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        try {
            initFields();
            int id = buttonId.getInt(event.button);
            Object next = null;
            if (id == SETTINGS_BUTTON && event.gui.getClass().getName().equals("net.minecraft.client.gui.GuiOptions")) {
                next = configScreen("modern189", event.gui);
            } else if (id == NINEFIX_BUTTON && event.gui.getClass().getName().equals("modern189.fml.ConfigGui")) {
                next = configScreen("ninefix", event.gui);
            }
            if (next != null) {
                Class<?> mc = Class.forName("net.minecraft.client.Minecraft");
                mc.getMethod("func_147108_a", Class.forName("net.minecraft.client.gui.GuiScreen"))
                        .invoke(mc.getMethod("func_71410_x").invoke(null), next);
                event.setCanceled(true);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            Failures.report("settings button", e);
        }
    }

    /** A mod's config screen, the same one its Config button in the Mods list opens. */
    static Object configScreen(String modId, Object parent) throws ReflectiveOperationException {
        ModContainer mod = Loader.instance().getIndexedModList().get(modId);
        Object factory = mod == null ? null : FMLClientHandler.instance().getGuiFactoryFor(mod);
        if (factory == null) {
            return null;
        }
        Class<?> screen = (Class<?>) factory.getClass().getMethod("mainConfigGuiClass").invoke(factory);
        return screen.getConstructor(Class.forName("net.minecraft.client.gui.GuiScreen")).newInstance(parent);
    }

    /** The snooper button's place goes to modern189's settings. */
    private void replaceSnooper(List<?> buttons) throws ReflectiveOperationException {
        initFields();
        for (Object b : buttons) {
            if (buttonId.getInt(b) == SNOOPER_BUTTON) {
                buttonId.setInt(b, SETTINGS_BUTTON);
                Class.forName("net.minecraft.client.gui.GuiButton").getField("field_146126_j").set(b, "modern189 Settings...");
                return;
            }
        }
    }

    /** 3D Anaglyph (red/cyan glasses) is forced off at start, so its switch leaves the video settings. */
    void disableAnaglyph() {
        try {
            Object settings = gameSettings();
            field(settings.getClass(), "field_74337_g").setBoolean(settings, false);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Failures.report("anaglyph", e);
        }
    }

    /**
     * Vanilla's video settings keep their buttons in a two-column row list; OptiFine's screens keep them in the
     * button list. Either way the switch goes and every later option moves up one place, so no gap is left.
     */
    @SuppressWarnings("unchecked")
    private void removeAnaglyph(Object gui, List<?> buttons) throws ReflectiveOperationException {
        initFields();
        Object anaglyph = Enum.valueOf((Class) Class.forName("net.minecraft.client.settings.GameSettings$Options"), "ANAGLYPH");
        Class<?> optionButton = Class.forName("net.minecraft.client.gui.GuiOptionButton");
        Class<?> optionSlider = Class.forName("net.minecraft.client.gui.GuiOptionSlider");
        Method option = optionButton.getMethod("func_146136_c");
        for (int i = 0; i < buttons.size(); i++) {
            Object b = buttons.get(i);
            if (optionButton.isInstance(b) && option.invoke(b) == anaglyph) {
                int x = buttonX.getInt(b), y = buttonY.getInt(b);
                for (int j = i + 1; j < buttons.size(); j++) {
                    Object next = buttons.get(j);
                    if (!optionButton.isInstance(next) && !optionSlider.isInstance(next)) {
                        break;
                    }
                    int nx = buttonX.getInt(next), ny = buttonY.getInt(next);
                    buttonX.setInt(next, x);
                    buttonY.setInt(next, y);
                    x = nx;
                    y = ny;
                }
                buttons.remove(i);
                return;
            }
        }
        Field rowList;
        try {
            rowList = field(gui.getClass(), "field_146501_h");
        } catch (NoSuchFieldException e) {
            return;
        }
        Object list = rowList.get(gui);
        Class<?> rowClass = Class.forName("net.minecraft.client.gui.GuiOptionsRowList$Row");
        Field rows = field(list.getClass(), "field_148184_k"), left = field(rowClass, "field_148323_b"),
                right = field(rowClass, "field_148324_c");
        List<Object> rowObjects = (List<Object>) rows.get(list);
        List<Object> inOrder = new java.util.ArrayList<Object>();
        boolean found = false;
        for (Object row : rowObjects) {
            for (Field side : new Field[] {left, right}) {
                Object b = side.get(row);
                if (b != null && optionButton.isInstance(b) && option.invoke(b) == anaglyph) {
                    found = true;
                } else if (b != null) {
                    inOrder.add(b);
                }
            }
        }
        if (!found) {
            return;
        }
        int needed = (inOrder.size() + 1) / 2;
        for (int r = 0; r < rowObjects.size(); r++) {
            left.set(rowObjects.get(r), 2 * r < inOrder.size() ? inOrder.get(2 * r) : null);
            right.set(rowObjects.get(r), 2 * r + 1 < inOrder.size() ? inOrder.get(2 * r + 1) : null);
        }
        while (rowObjects.size() > needed) {
            rowObjects.remove(rowObjects.size() - 1);
        }
    }

    private boolean startupReported;

    /** Once, when the main menu first opens: time since the JVM started and heap in use, for bug reports. */
    private void reportStartup() {
        if (startupReported) {
            return;
        }
        startupReported = true;
        long millis = System.currentTimeMillis() - java.lang.management.ManagementFactory.getRuntimeMXBean().getStartTime();
        Runtime runtime = Runtime.getRuntime();
        long used = (runtime.totalMemory() - runtime.freeMemory()) >> 20;
        System.out.println(String.format(java.util.Locale.ROOT, "[modern189] main menu %.1f s after start, heap %d MB used of %d MB",
                millis / 1000.0, used, runtime.maxMemory() >> 20));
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

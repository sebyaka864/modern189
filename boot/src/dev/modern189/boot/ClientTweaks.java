package dev.modern189.boot;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Small client behaviour fixes, each switchable in config/modern189.properties (created with the
 * defaults on first start). Called from Minecraft code patched by the agent; Minecraft is reached by
 * reflection with SRG names, since this class lives outside the game class loader.
 */
public final class ClientTweaks {
    private ClientTweaks() {}

    private static final Path FILE = Path.of("config", "modern189.properties");
    private static final Properties DEFAULTS = new Properties();
    private static final Properties CONFIG = new Properties();

    static {
        DEFAULTS.setProperty("noHitDelay", "true");
        DEFAULTS.setProperty("betterKeybinds", "true");
        DEFAULTS.setProperty("windowTheme", "true");
        DEFAULTS.setProperty("asyncScreenshots", "true");
        DEFAULTS.setProperty("menuFramerate", "60");
        CONFIG.putAll(DEFAULTS);
        try {
            Properties fromFile = new Properties();
            if (Files.exists(FILE)) {
                try (Reader r = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
                    fromFile.load(r);
                }
            }
            CONFIG.putAll(fromFile);
            if (!fromFile.keySet().containsAll(DEFAULTS.keySet())) {
                Files.createDirectories(FILE.getParent());
                try (Writer w = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
                    CONFIG.store(w, "modern189 client tweaks (true/false)\n"
                            + " noHitDelay     - no 10-tick attack cooldown after a swing that hits nothing\n"
                            + " betterKeybinds - keys held while a GUI closes take effect at once, like 1.12+\n"
                            + " windowTheme    - window title bar follows the Windows light/dark setting\n"
                            + " asyncScreenshots - F2 writes the PNG on a background thread instead of freezing the game\n"
                            + " menuFramerate  - frame cap in menus outside a world (vanilla: 30); the video setting still applies if lower");
                }
            }
        } catch (IOException e) {
            System.err.println("[modern189] could not read/write " + FILE.toAbsolutePath() + ": " + e);
        }
    }

    public static boolean config(String key, boolean def) {
        String v = CONFIG.getProperty(key);
        return v == null ? def : Boolean.parseBoolean(v.trim());
    }

    public static final String VERSION = readVersion();

    private static String readVersion() {
        try (java.io.InputStream in = ClientTweaks.class.getResourceAsStream("/modern189.version")) {
            return in == null ? "dev" : new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            return "dev";
        }
    }

    /** End of FMLCommonHandler.computeBranding: the "Powered by Forge" line names modern189, as Cleanroom does. */
    public static void rebrand(Object handler) {
        try {
            for (String name : new String[] {"brandings", "brandingsNoMC"}) {
                Field f = handler.getClass().getDeclaredField(name);
                f.setAccessible(true);
                java.util.List<?> old = (java.util.List<?>) f.get(handler);
                if (old == null) {
                    continue;
                }
                java.util.List<String> out = new java.util.ArrayList<>(old.size());
                for (Object line : old) {
                    String s = String.valueOf(line);
                    out.add(s.startsWith("Powered by Forge") ? "modern189 " + VERSION : s);
                }
                f.set(handler, java.util.Collections.unmodifiableList(out));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.err.println("[modern189] branding unchanged: " + e);
        }
    }

    public static String unescapeLang(String s) {
        return s.indexOf('\\') < 0 ? s : s.replace("\\:", ":").replace("\\=", "=");
    }

    private static final boolean ASYNC_SCREENSHOTS = config("asyncScreenshots", true);
    private static final int MENU_FRAMERATE = menuFramerateConfig();

    private static int menuFramerateConfig() {
        try {
            return Math.max(10, Integer.parseInt(CONFIG.getProperty("menuFramerate", "60").trim()));
        } catch (NumberFormatException e) {
            return 60;
        }
    }

    private static Field settingsField, limitFramerate;

    /** Minecraft.getLimitFramerate in menus; the player's own limit wins when it is lower (260 means unlimited). */
    public static int menuFramerate(Object minecraft) {
        try {
            if (limitFramerate == null) {
                settingsField = minecraft.getClass().getDeclaredField("field_71474_y");
                settingsField.setAccessible(true);
                limitFramerate = settingsField.getType().getDeclaredField("field_74350_i");
                limitFramerate.setAccessible(true);
            }
            return Math.min(MENU_FRAMERATE, limitFramerate.getInt(settingsField.get(minecraft)));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return MENU_FRAMERATE;
        }
    }
    private static final boolean NO_HIT_DELAY = config("noHitDelay", true);
    private static final boolean BETTER_KEYBINDS = config("betterKeybinds", true);

    // No hit delay: Minecraft.clickMouse() sets leftClickCounter = 10 after a swing that hits nothing,
    // blocking attacks for half a second (MC-2178-style "hit delay"). Every write to that field inside
    // clickMouse goes through here.

    public static int missPenalty(int ticks) {
        return NO_HIT_DELAY ? 0 : ticks;
    }

    // Better keybind handling (as in 1.12+ / Patcher): when a GUI closes, keys that are physically held
    // become pressed at once, instead of having to be released and pressed again.

    private static volatile boolean keybindsBroken;
    private static Field currentScreen, gameSettings, keyBindings;
    private static Method getKeyCode, setKeyBindState, isKeyDown;

    public static void afterDisplayGuiScreen(Object minecraft) {
        if (!BETTER_KEYBINDS || keybindsBroken) {
            return;
        }
        try {
            Class<?> mc = minecraft.getClass();
            if (currentScreen == null) {
                ClassLoader cl = mc.getClassLoader();
                currentScreen = mc.getField("field_71462_r");
                gameSettings = mc.getField("field_71474_y");
                keyBindings = gameSettings.getType().getField("field_74324_K");
                Class<?> kb = keyBindings.getType().getComponentType();
                getKeyCode = kb.getMethod("func_151463_i");
                setKeyBindState = kb.getMethod("func_74510_a", int.class, boolean.class);
                isKeyDown = Class.forName("org.lwjgl.input.Keyboard", true, cl).getMethod("isKeyDown", int.class);
            }
            if (currentScreen.get(minecraft) != null) {
                return;
            }
            Object[] binds = (Object[]) keyBindings.get(gameSettings.get(minecraft));
            for (Object b : binds) {
                int code = (int) getKeyCode.invoke(b);
                if (code > 0 && code < 256) { // keyboard keys only, like 1.12's updateKeyBindState
                    setKeyBindState.invoke(null, code, (boolean) isKeyDown.invoke(null, code));
                }
            }
        } catch (Throwable t) {
            keybindsBroken = true;
            System.err.println("[modern189] betterKeybinds disabled: " + t);
        }
    }
}

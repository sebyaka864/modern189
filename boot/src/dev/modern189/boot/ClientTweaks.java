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
    private static final Path NINEFIX = Path.of("config", "ninefix.properties");
    private static final Properties DEFAULTS = new Properties();
    private static final Properties CONFIG = new Properties();

    static {
        DEFAULTS.setProperty("noHitDelay", "true");
        DEFAULTS.setProperty("noHitDelayMultiplayer", "false");
        DEFAULTS.setProperty("betterKeybinds", "true");
        DEFAULTS.setProperty("windowTheme", "true");
        DEFAULTS.setProperty("asyncScreenshots", "true");
        DEFAULTS.setProperty("rawMouseInput", "true");
        DEFAULTS.setProperty("borderlessFullscreen", "true");
        DEFAULTS.setProperty("shiftDrag", "true");
        DEFAULTS.setProperty("menuFramerate", "60");
        DEFAULTS.setProperty("backgroundFramerate", "60");
        DEFAULTS.setProperty("muteInBackground", "false");
        DEFAULTS.setProperty("reconnectButton", "true");
        DEFAULTS.setProperty("darkLoadingScreen", "true");
        DEFAULTS.setProperty("rememberWindow", "true");
        DEFAULTS.setProperty("fastDebugScreen", "true");
        // The fixes in fmlplugin's FixesTransformer.
        for (String fix : ("fastWorkbench fastFurnace fastWorldLoading fastLanguageSwitch xpOrbClumping entityNaN localeFix "
                + "keepSentMessages enchantmentLevels potionLevels noPotionShift noNightVisionFlash "
                + "hideOwnPotionParticles pingNumbers noPanoramaOverlay").split(" ")) {
            DEFAULTS.setProperty(fix, "true");
        }
        DEFAULTS.setProperty("chatLines", "500");
        CONFIG.putAll(DEFAULTS);
        try {
            Properties fromFile = load(FILE);
            // The fixes were a mod of their own, NineFix, until 1.0.13: what was chosen in it stays.
            Properties nineFix = load(NINEFIX);
            for (String key : DEFAULTS.stringPropertyNames()) {
                if (nineFix.containsKey(key)) {
                    CONFIG.setProperty(key, nineFix.getProperty(key));
                }
            }
            CONFIG.putAll(fromFile);
            if (!fromFile.keySet().containsAll(DEFAULTS.keySet())) {
                Files.createDirectories(FILE.getParent());
                try (Writer w = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
                    CONFIG.store(w, "modern189 client tweaks (true/false)\n"
                            + " noHitDelay     - no 10-tick attack cooldown after a swing that hits nothing (singleplayer)\n"
                            + " noHitDelayMultiplayer - also on servers; some anti-cheats flag it, so off by default\n"
                            + " betterKeybinds - keys held while a GUI closes take effect at once, like 1.12+\n"
                            + " windowTheme    - window title bar follows the Windows light/dark setting\n"
                            + " asyncScreenshots - F2 writes the PNG on a background thread instead of freezing the game\n"
                            + " rawMouseInput  - mouse movement in the game without the system's pointer acceleration, like 1.15+\n"
                            + " borderlessFullscreen - F11 at the desktop resolution makes a borderless window: quick alt-tab, no black flash\n"
                            + " shiftDrag      - in inventories, shift + held left button moves every slot the mouse passes over\n"
                            + " menuFramerate  - frame cap in menus outside a world (vanilla: 30); the video setting still applies if lower\n"
                            + " backgroundFramerate - frame cap while another window has the focus (10 when minimized); 0 = off\n"
                            + " muteInBackground - no sound while another window has the focus\n"
                            + " reconnectButton - Reconnect on the screen shown after losing a server connection\n"
                            + " darkLoadingScreen - the loading screens are dark instead of white\n"
                            + " rememberWindow - the window opens where and as large as it was when the game closed\n"
                            + " fastDebugScreen - the F3 text is drawn at most 20 times a second instead of every frame\n"
                            + " fastWorkbench - making the same thing again skips the search through every recipe\n"
                            + " fastFurnace - furnaces remember smelting results per item\n"
                            + " fastWorldLoading - no forced garbage collection when a world loads or unloads\n"
                            + " fastLanguageSwitch - picking a language reloads only the language files, not every resource\n"
                            + " xpOrbClumping - XP orbs within 4 blocks merge into one with the same total XP, in singleplayer: fewer entities at mob farms\n"
                            + " entityNaN - NaN health or damage, usually from a mod bug, is ignored instead of corrupting the entity\n"
                            + " localeFix - Turkish and Azerbaijani systems lowercase like English, avoiding the dotless i crashes\n"
                            + " keepSentMessages - the chat input history (up arrow) survives leaving a world\n"
                            + " enchantmentLevels - levels above X show as roman numerals instead of enchantment.level.N\n"
                            + " potionLevels - potion levels above IV show as V, VI... in tooltips and the inventory\n"
                            + " noPotionShift - the inventory stays centered with potion effects active, if their list still fits on the left\n"
                            + " noNightVisionFlash - no flashing when night vision is about to run out\n"
                            + " hideOwnPotionParticles - in first person, your own potion swirls do not spawn around the camera\n"
                            + " pingNumbers - the tab list shows ping in milliseconds instead of bars\n"
                            + " noPanoramaOverlay - the main menu panorama shows clear, without the white wash and dark gradient over it\n"
                            + " chatLines - chat history kept for scrolling, 100 in vanilla (100-32767)");
                }
            }
        } catch (IOException e) {
            System.err.println("[modern189] could not read/write " + FILE.toAbsolutePath() + ": " + e);
        }
    }

    private static Properties load(Path file) throws IOException {
        Properties p = new Properties();
        if (Files.exists(file)) {
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                p.load(r);
            }
        }
        return p;
    }

    public static int config(String key, int def) {
        try {
            return Integer.parseInt(CONFIG.getProperty(key, "").trim());
        } catch (NumberFormatException e) {
            return def;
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

    /**
     * End of FMLCommonHandler.computeBranding: the "Powered by Forge" line names modern189, as Cleanroom does, and the
     * mod count leaves out MCP, FML and Forge, which the Mods list no longer shows either.
     */
    public static void rebrand(Object handler) {
        try {
            int[] loader = loaderCount(handler, "getModList"), active = loaderCount(handler, "getActiveModList");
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
                    java.util.regex.Matcher count = java.util.regex.Pattern.compile("(\\d+) mods? loaded, (\\d+) mods? active").matcher(s);
                    if (s.startsWith("Powered by Forge")) {
                        s = "modern189 " + VERSION;
                    } else if (count.matches() && loader[0] >= 0 && active[0] >= 0) {
                        int all = loader[1] - loader[0], on = active[1] - active[0];
                        s = all + " mod" + (all != 1 ? "s" : "") + " loaded, " + on + " mod" + (on != 1 ? "s" : "") + " active";
                    }
                    out.add(s);
                }
                f.set(handler, java.util.Collections.unmodifiableList(out));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.err.println("[modern189] branding unchanged: " + e);
        }
    }

    /** {loader entries (mcp, FML, Forge), all entries} in one of Loader's mod lists; {-1, -1} if unreadable. */
    private static int[] loaderCount(Object handler, String list) {
        try {
            Class<?> loader = Class.forName("net.minecraftforge.fml.common.Loader", false, handler.getClass().getClassLoader());
            java.util.List<?> mods = (java.util.List<?>) loader.getMethod(list).invoke(loader.getMethod("instance").invoke(null));
            java.lang.reflect.Method modId = Class.forName("net.minecraftforge.fml.common.ModContainer", false,
                    handler.getClass().getClassLoader()).getMethod("getModId");
            int core = 0;
            for (Object mod : mods) {
                String id = (String) modId.invoke(mod);
                if (id.equals("mcp") || id.equals("FML") || id.equals("Forge")) {
                    core++;
                }
            }
            return new int[] {core, mods.size()};
        } catch (ReflectiveOperationException | RuntimeException e) {
            return new int[] {-1, -1};
        }
    }

    /** The loading screens' background in dark mode; the modern189 Forge's loading screen uses the same. */
    static final int DARK_BACKGROUND = 0x18181B;

    /**
     * Minecraft.drawSplashScreen reads the Mojang logo, which sits on white, and fills the screen with its corner pixel:
     * in dark mode the white of the image becomes the dark background, so the logo keeps its colours.
     */
    public static java.awt.image.BufferedImage loadingLogo(java.io.InputStream in) throws IOException {
        java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(in);
        return image == null || !config("darkLoadingScreen", true) ? image : onBackground(image, DARK_BACKGROUND);
    }

    /** An image drawn for a white background, moved onto a dark one: the white becomes the background. */
    static java.awt.image.BufferedImage onBackground(java.awt.image.BufferedImage image, int background) {
        java.awt.image.BufferedImage out = new java.awt.image.BufferedImage(image.getWidth(), image.getHeight(),
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        int[] bg = {(background >> 16) & 0xFF, (background >> 8) & 0xFF, background & 0xFF};
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getRGB(x, y);
                int[] c = {(argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF};
                int white = Math.min(c[0], Math.min(c[1], c[2]));
                float cover = 1 - white / 255f;
                float strongest = 0;
                for (int i = 0; i < 3; i++) {
                    strongest = Math.max(strongest, cover <= 0 ? 0 : (c[i] - white) / cover);
                }
                // Grey and black ink (the Mojang lettering) turns light; coloured ink keeps its colour.
                float keep = Math.min(1, strongest / 255f * 3);
                int rgb = 0;
                for (int i = 0; i < 3; i++) {
                    float ink = cover <= 0 ? 0 : (c[i] - white) / cover;
                    ink = ink * keep + (255 - ink) * (1 - keep);
                    rgb = rgb << 8 | Math.round(cover * ink + (1 - cover) * bg[i]);
                }
                out.setRGB(x, y, (argb & 0xFF000000) | rgb);
            }
        }
        return out;
    }

    public static String unescapeLang(String s) {
        return s.indexOf('\\') < 0 ? s : s.replace("\\:", ":").replace("\\=", "=");
    }

    private static final boolean ASYNC_SCREENSHOTS = config("asyncScreenshots", true);
    private static java.util.concurrent.ExecutorService screenshotWriter;

    /** Replaces ImageIO.write in ScreenShotHelper.saveScreenshot. The image is a copy, so it can be encoded later. */
    public static synchronized boolean writeScreenshot(java.awt.image.RenderedImage image, String format, java.io.File file)
            throws IOException {
        if (!ASYNC_SCREENSHOTS) {
            return javax.imageio.ImageIO.write(image, format, file);
        }
        file.createNewFile();
        if (screenshotWriter == null) {
            screenshotWriter = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "modern189 screenshot writer");
                t.setDaemon(true);
                return t;
            });
            // One taken right before quitting is still written.
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                screenshotWriter.shutdown();
                try {
                    screenshotWriter.awaitTermination(10, java.util.concurrent.TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    // the system is shutting down
                }
            }));
        }
        screenshotWriter.execute(() -> {
            try {
                javax.imageio.ImageIO.write(image, format, file);
            } catch (IOException | RuntimeException e) {
                System.err.println("[modern189] screenshot " + file + " not saved: " + e);
            }
        });
        return true;
    }

    /**
     * The brand in F3's first line. Only the screen: the brand sent to servers stays "fml,forge", which servers and
     * their anticheats rely on to recognise a Forge client.
     */
    public static String debugBrand() {
        return "modern189";
    }

    private static final int MENU_FRAMERATE = Math.max(10, config("menuFramerate", 60));

    private static final int BACKGROUND_FRAMERATE = backgroundFramerateConfig();
    private static java.lang.invoke.MethodHandle displayActive, displayVisible;

    private static int backgroundFramerateConfig() {
        int fps = config("backgroundFramerate", 60);
        return fps <= 0 ? 0 : Math.max(10, fps);
    }

    /** Minecraft.getLimitFramerate: lower while the window is in the background, lowest while minimized. */
    public static int backgroundFramerate(int fps) {
        if (BACKGROUND_FRAMERATE == 0) {
            return fps;
        }
        try {
            if (displayActive == null) {
                Class<?> display = Class.forName("org.lwjgl.opengl.Display", true,
                        Thread.currentThread().getContextClassLoader());
                java.lang.invoke.MethodType type = java.lang.invoke.MethodType.methodType(boolean.class);
                displayVisible = java.lang.invoke.MethodHandles.publicLookup().findStatic(display, "isVisible", type);
                displayActive = java.lang.invoke.MethodHandles.publicLookup().findStatic(display, "isActive", type);
            }
            if (!(boolean) displayVisible.invokeExact()) {
                return Math.min(fps, 10);
            }
            if (!(boolean) displayActive.invokeExact()) {
                return Math.min(fps, BACKGROUND_FRAMERATE);
            }
        } catch (Throwable t) {
            if (!backgroundFramerateOff) {
                backgroundFramerateOff = true;
                System.err.println("[modern189] background framerate cap off: " + t);
            }
        }
        return fps;
    }

    private static boolean backgroundFramerateOff;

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
    private static final boolean NO_HIT_DELAY_MULTIPLAYER = config("noHitDelayMultiplayer", false);
    private static volatile Object minecraft;
    private static Method isSingleplayer;
    private static final boolean BETTER_KEYBINDS = config("betterKeybinds", true);

    // No hit delay: Minecraft.clickMouse() sets leftClickCounter = 10 after a swing that hits nothing,
    // blocking attacks for half a second (MC-2178-style "hit delay"). Every write to that field inside
    // clickMouse goes through here.

    // Servers see when the attack packets arrive, and some anti-cheats count a swing right after a miss as a hack,
    // so on servers the vanilla delay stays unless noHitDelayMultiplayer says otherwise.

    public static int missPenalty(int ticks) {
        if (!NO_HIT_DELAY) {
            return ticks;
        }
        return NO_HIT_DELAY_MULTIPLAYER || singleplayer() ? 0 : ticks;
    }

    private static boolean singleplayer() {
        Object mc = minecraft;
        try {
            if (mc == null) {
                return false;
            }
            if (isSingleplayer == null) {
                isSingleplayer = mc.getClass().getMethod("func_71356_B");
            }
            return (Boolean) isSingleplayer.invoke(mc);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    // Better keybind handling (as in 1.12+ / Patcher): when a GUI closes, keys that are physically held
    // become pressed at once, instead of having to be released and pressed again.

    private static volatile boolean keybindsBroken;
    private static Field currentScreen, gameSettings, keyBindings;
    private static Method getKeyCode, setKeyBindState, isKeyDown;

    public static void afterDisplayGuiScreen(Object minecraft) {
        ClientTweaks.minecraft = minecraft;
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

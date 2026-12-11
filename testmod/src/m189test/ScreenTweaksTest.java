package m189test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * 3D Anaglyph is gone from the video settings (vanilla's screen and OptiFine's Other screen when present), and
 * letting go of the mouse, as Esc or the inventory do, puts the cursor in the middle of the window.
 */
public final class ScreenTweaksTest {
    private int ticks;

    static void register() {
        FMLCommonHandler.instance().bus().register(new ScreenTweaksTest());
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++ticks < 3) {
            return;
        }
        FMLCommonHandler.instance().bus().unregister(this);
        try {
            anaglyph();
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT anaglyph-removed FAIL " + t);
            t.printStackTrace();
        }
        try {
            showWindow();
        } catch (Throwable t) {
            t.printStackTrace();
        }
        try {
            cursor();
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT cursor-centered FAIL " + t);
            t.printStackTrace();
        }
        try {
            settingsButtons();
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT settings-button FAIL " + t);
            t.printStackTrace();
        }
        try {
            noForgeNames();
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT no-forge-names FAIL " + t);
            t.printStackTrace();
        }
        try {
            darkLoadingScreen();
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT dark-loading-screen FAIL " + t);
            t.printStackTrace();
        }
        try {
            screenshotClipboard();
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT screenshot-clipboard FAIL " + t);
            t.printStackTrace();
        }
        try {
            reconnect();
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT reconnect-button FAIL " + t);
            t.printStackTrace();
        }
        try {
            twitch();
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT twitch-removed FAIL " + t);
            t.printStackTrace();
        }
        try {
            final Method gl = Class.forName("dev.modern189.boot.Hooks").getMethod("glGetString", int.class);
            String vendor = (String) gl.invoke(null, 0x1F00);
            final String[] noContext = new String[1];
            Thread other = new Thread(new Runnable() {
                public void run() {
                    try {
                        noContext[0] = (String) gl.invoke(null, 0x1F00);
                    } catch (Exception e) {
                        noContext[0] = String.valueOf(e);
                    }
                }
            });
            other.setContextClassLoader(Thread.currentThread().getContextClassLoader());
            other.start();
            other.join();
            boolean ok = vendor != null && !vendor.startsWith("(no OpenGL") && "(no OpenGL context)".equals(noContext[0]);
            System.out.println("[m189test] RESULT crash-report-gl " + (ok ? "PASS" : "FAIL") + " the crash report's OpenGL lines read " + vendor
                    + " on the game thread, " + noContext[0] + " on a thread without a context");
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT crash-report-gl FAIL " + t);
        }
        try {
            Class<?> crash = Class.forName("net.minecraft.crash.CrashReport");
            Object report = crash.getConstructor(String.class, Throwable.class).newInstance("modern189 test", new Throwable());
            String text = (String) crash.getMethod("func_71502_e").invoke(report);
            String line = null;
            for (String l : text.split("\n")) {
                if (l.trim().startsWith("modern189:")) {
                    line = l.trim();
                }
            }
            boolean fork = Boolean.getBoolean("m189test.officialForge") ? line != null && line.contains("official Forge jar")
                    : line != null && line.contains("modern189 Forge build");
            System.out.println("[m189test] RESULT crash-report-details " + (fork ? "PASS" : "FAIL") + " " + line);
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT crash-report-details FAIL " + t);
        }
        try {
            minimizedFramerate();
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT background-framerate FAIL " + t);
            t.printStackTrace();
        }
        try {
            showWindow();
        } catch (Throwable t) {
            t.printStackTrace();
        }
        try {
            fullscreen();
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT borderless-fullscreen FAIL " + t);
            t.printStackTrace();
        }
        try {
            windowPlacement();
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT window-placement FAIL " + t);
            t.printStackTrace();
        }
    }

    /**
     * F11 twice, the way Minecraft does it, from whichever state the game is in: fullscreen must be a borderless
     * window over the whole monitor, windowed must have its border, and the game ends where it started.
     */
    private static void fullscreen() throws Exception {
        Class<?> minecraft = Class.forName("net.minecraft.client.Minecraft");
        Object mc = minecraft.getMethod("func_71410_x").invoke(null);
        Method toggle = minecraft.getMethod("func_71352_k");
        Class<?> display = Class.forName("org.lwjgl.opengl.Display");
        long window = (Long) display.getMethod("getHandle").invoke(null);
        Object desktop = display.getMethod("getDesktopDisplayMode").invoke(null);
        int dw = (Integer) desktop.getClass().getMethod("getWidth").invoke(desktop);
        int dh = (Integer) desktop.getClass().getMethod("getHeight").invoke(desktop);
        int[] start = windowState(window);
        toggle.invoke(mc);
        int[] other = windowState(window);
        toggle.invoke(mc);
        int[] back = windowState(window);
        int[] full = (Boolean) display.getMethod("isFullscreen").invoke(null) ? back : other;
        int[] windowed = full == back ? other : back;
        boolean ok = full[2] == 0 && full[3] == 0 && full[0] == dw && full[1] == dh && windowed[3] == 1
                && back[0] == start[0] && back[1] == start[1];
        System.out.println("[m189test] RESULT borderless-fullscreen " + (ok ? "PASS" : "FAIL") + " fullscreen " + describe(full)
                + " (desktop " + dw + "x" + dh + "), windowed " + describe(windowed) + ", back to " + back[0] + "x" + back[1]
                + " (started " + start[0] + "x" + start[1] + ")");
    }

    /** Width, height, whether GLFW holds the window on a monitor (exclusive), whether it has a border. */
    private static int[] windowState(long window) throws Exception {
        Class<?> glfw = Class.forName("org.lwjgl.glfw.GLFW");
        int[] w = new int[1], h = new int[1];
        glfw.getMethod("glfwGetWindowSize", long.class, int[].class, int[].class).invoke(null, window, w, h);
        long monitor = (Long) glfw.getMethod("glfwGetWindowMonitor", long.class).invoke(null, window);
        int decorated = (Integer) glfw.getMethod("glfwGetWindowAttrib", long.class, int.class)
                .invoke(null, window, glfw.getField("GLFW_DECORATED").getInt(null));
        return new int[] {w[0], h[0], monitor == 0 ? 0 : 1, decorated};
    }

    private static String describe(int[] s) {
        return s[0] + "x" + s[1] + (s[2] == 1 ? " exclusive" : " window") + (s[3] == 1 ? " with border" : " without border");
    }
    private static void anaglyph() throws Exception {
        Class<?> minecraft = Class.forName("net.minecraft.client.Minecraft");
        Class<?> guiScreen = Class.forName("net.minecraft.client.gui.GuiScreen");
        Class<?> settingsClass = Class.forName("net.minecraft.client.settings.GameSettings");
        Object mc = minecraft.getMethod("func_71410_x").invoke(null);
        Object settings = minecraft.getField("field_71474_y").get(mc);
        Method display = minecraft.getMethod("func_147108_a", guiScreen);
        List<String> screens = new ArrayList<String>();
        List<String> found = new ArrayList<String>();
        String[] names = {"net.minecraft.client.gui.GuiVideoSettings", "net.optifine.gui.GuiOtherSettingsOF"};
        for (String name : names) {
            Class<?> screenClass;
            try {
                screenClass = Class.forName(name);
            } catch (ClassNotFoundException e) {
                continue;
            }
            Object screen = screenClass.getConstructor(guiScreen, settingsClass).newInstance(null, settings);
            display.invoke(mc, screen);
            screens.add(screenClass.getSimpleName());
            if (mentionsAnaglyph(screen)) {
                found.add(screenClass.getSimpleName());
            }
        }
        display.invoke(mc, (Object) null);
        Field field = settingsClass.getDeclaredField("field_74337_g");
        field.setAccessible(true);
        boolean off = !field.getBoolean(settings);
        boolean ok = !screens.isEmpty() && found.isEmpty() && off;
        System.out.println("[m189test] RESULT anaglyph-removed " + (ok ? "PASS" : "FAIL") + " checked " + screens
                + ", still there in " + found + ", setting off: " + off);
    }

    /**
     * Options has no Snooper button and the snooper is off; its place holds modern189 Settings, which opens
     * modern189's config, whose NineFix Settings button opens NineFix's. Clicked the way the mouse does.
     */
    private static void settingsButtons() throws Exception {
        Class<?> minecraft = Class.forName("net.minecraft.client.Minecraft");
        Class<?> guiScreen = Class.forName("net.minecraft.client.gui.GuiScreen");
        Class<?> settingsClass = Class.forName("net.minecraft.client.settings.GameSettings");
        Object mc = minecraft.getMethod("func_71410_x").invoke(null);
        Object settings = minecraft.getField("field_71474_y").get(mc);
        Field current = minecraft.getField("field_71462_r");
        Method display = minecraft.getMethod("func_147108_a", guiScreen);
        display.invoke(mc, Class.forName("net.minecraft.client.gui.GuiOptions").getConstructor(guiScreen, settingsClass)
                .newInstance(null, settings));
        Object options = current.get(mc);
        boolean snooperButton = findButton(options, 104) != null;
        Field snooper = settingsClass.getDeclaredField("field_74355_t");
        snooper.setAccessible(true);
        boolean snooperOn = snooper.getBoolean(settings);
        String first = click(options, 0x6d189011);
        String second = click(current.get(mc), 0x6d189012);
        String last = current.get(mc) == null ? "none" : current.get(mc).getClass().getName();
        display.invoke(mc, (Object) null);
        boolean ok = !snooperButton && !snooperOn && "modern189.fml.ConfigGui".equals(first) && "ninefix.ConfigGui".equals(last);
        System.out.println("[m189test] RESULT settings-button " + (ok ? "PASS" : "FAIL") + " snooper button "
                + (snooperButton ? "still there" : "gone") + ", snooper " + (snooperOn ? "on" : "off") + "; modern189 Settings opened "
                + first + " (\"" + second + "\" clicked there), then " + last);
    }

    private static Object findButton(Object screen, int id) throws Exception {
        Field list = Class.forName("net.minecraft.client.gui.GuiScreen").getDeclaredField("field_146292_n");
        list.setAccessible(true);
        Class<?> button = Class.forName("net.minecraft.client.gui.GuiButton");
        for (Object b : (List<?>) list.get(screen)) {
            if (button.getField("field_146127_k").getInt(b) == id) {
                return b;
            }
        }
        return null;
    }

    /** Clicks the button through the screen's mouse handler; returns the screen open afterwards, or the label clicked. */
    private static String click(Object screen, int id) throws Exception {
        Object b = findButton(screen, id);
        if (b == null) {
            return "no button " + Integer.toHexString(id);
        }
        Class<?> button = Class.forName("net.minecraft.client.gui.GuiButton");
        String label = (String) button.getField("field_146126_j").get(b);
        Method mouse = Class.forName("net.minecraft.client.gui.GuiScreen").getDeclaredMethod("func_73864_a", int.class, int.class, int.class);
        mouse.setAccessible(true);
        mouse.invoke(screen, button.getField("field_146128_h").getInt(b) + 5, button.getField("field_146129_i").getInt(b) + 5, 0);
        Class<?> minecraft = Class.forName("net.minecraft.client.Minecraft");
        Object now = minecraft.getField("field_71462_r").get(minecraft.getMethod("func_71410_x").invoke(null));
        return id == 0x6d189011 ? (now == null ? "none" : now.getClass().getName()) : label;
    }

    /**
     * Forge stays loaded for mods and servers, but the player sees modern189: no MCP, FML or Forge in the Mods list,
     * no "Forge" on the main menu, a mod count without them, and modern189's logo on the loading screen.
     */
    private static void noForgeNames() throws Exception {
        Class<?> minecraft = Class.forName("net.minecraft.client.Minecraft");
        Class<?> guiScreen = Class.forName("net.minecraft.client.gui.GuiScreen");
        Object mc = minecraft.getMethod("func_71410_x").invoke(null);
        Class<?> modList = Class.forName("net.minecraftforge.fml.client.GuiModList");
        Object screen = modList.getConstructor(guiScreen).newInstance((Object) null);
        minecraft.getMethod("func_147108_a", guiScreen).invoke(mc, screen);
        for (java.lang.reflect.Constructor<?> c : Class.forName("net.minecraftforge.client.event.GuiScreenEvent$DrawScreenEvent$Pre").getConstructors()) {
            if (c.getParameterTypes().length == 4) {
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.post((net.minecraftforge.fml.common.eventhandler.Event) c.newInstance(screen, 0, 0, 0f));
            }
        }
        Field modsField = modList.getDeclaredField("mods");
        modsField.setAccessible(true);
        StringBuilder shown = new StringBuilder();
        boolean listOk = true, ours = false;
        for (Object mod : (List<?>) modsField.get(screen)) {
            String id = ((net.minecraftforge.fml.common.ModContainer) mod).getModId();
            shown.append(id).append(' ');
            listOk &= !id.equals("mcp") && !id.equals("FML") && !id.equals("Forge");
            ours |= id.equals("modern189");
        }
        minecraft.getMethod("func_147108_a", guiScreen).invoke(mc, (Object) null);
        int core = 0;
        for (net.minecraftforge.fml.common.ModContainer mod : net.minecraftforge.fml.common.Loader.instance().getModList()) {
            if (mod.getModId().equals("mcp") || mod.getModId().equals("FML") || mod.getModId().equals("Forge")) {
                core++;
            }
        }
        int real = net.minecraftforge.fml.common.Loader.instance().getModList().size() - core;
        List<String> brandings = FMLCommonHandler.instance().getBrandings(true);
        boolean menuOk = brandings.contains("modern189 " + Class.forName("modern189.fml.Modern189Container").getField("VERSION").get(null))
                && brandings.get(brandings.size() - 1).startsWith(real + " mod");
        for (String line : brandings) {
            menuOk &= !line.contains("Forge");
        }
        boolean logoOk = true;
        String logo = "official Forge jar, its logo kept";
        if (!Boolean.getBoolean("m189test.officialForge")) {
            java.io.InputStream in = FMLCommonHandler.class.getResourceAsStream("/assets/fml/textures/gui/forge.gif");
            javax.imageio.stream.ImageInputStream stream = javax.imageio.ImageIO.createImageInputStream(in);
            javax.imageio.ImageReader reader = javax.imageio.ImageIO.getImageReaders(stream).next();
            reader.setInput(stream);
            int frames = reader.getNumImages(true);
            logoOk = frames == 1;
            logo = frames == 1 ? "modern189 logo" : "Forge's animated logo (" + frames + " frames)";
            in.close();
        }
        boolean ok = listOk && ours && menuOk && logoOk;
        System.out.println("[m189test] RESULT no-forge-names " + (ok ? "PASS" : "FAIL") + " Mods list: " + shown.toString().trim()
                + "; main menu: " + brandings + "; loading screen: " + logo);
    }

    /**
     * Mojang's logo, read the way Minecraft's own loading screen reads it: its white (and so the screen, filled with
     * the corner pixel) is the dark background, its grey lettering light. With the modern189 Forge, Forge's loading
     * screen is dark too.
     */
    private static void darkLoadingScreen() throws Exception {
        java.io.InputStream in = Class.forName("net.minecraft.client.Minecraft")
                .getResourceAsStream("/assets/minecraft/textures/gui/title/mojang.png");
        java.awt.image.BufferedImage logo = (java.awt.image.BufferedImage) Class.forName("dev.modern189.boot.ClientTweaks")
                .getMethod("loadingLogo", java.io.InputStream.class).invoke(null, in);
        in.close();
        int corner = logo.getRGB(0, 0) & 0xFFFFFF;
        int brightest = 0;
        for (int y = 0; y < logo.getHeight(); y += 2) {
            for (int x = 0; x < logo.getWidth(); x += 2) {
                int rgb = logo.getRGB(x, y);
                brightest = Math.max(brightest, Math.min((rgb >> 16) & 0xFF, Math.min((rgb >> 8) & 0xFF, rgb & 0xFF)));
            }
        }
        String splash = "official Forge jar, Forge's own colors";
        boolean splashOk = true;
        if (!Boolean.getBoolean("m189test.officialForge")) {
            Class<?> progress = Class.forName("net.minecraftforge.fml.client.SplashProgress");
            Field dark = progress.getDeclaredField("dark");
            Field background = progress.getDeclaredField("backgroundColor");
            dark.setAccessible(true);
            background.setAccessible(true);
            splashOk = dark.getBoolean(null) && background.getInt(null) == 0x18181B;
            splash = "Forge's dark=" + dark.getBoolean(null) + ", background " + Integer.toHexString(background.getInt(null));
        }
        boolean ok = corner == 0x18181B && brightest > 200 && splashOk;
        System.out.println("[m189test] RESULT dark-loading-screen " + (ok ? "PASS" : "FAIL") + " Mojang screen background "
                + Integer.toHexString(corner) + ", lettering up to " + brightest + "; " + splash);
    }

    /** copyScreenshots on: the picture lands on the clipboard. Whatever was on the clipboard is put back afterwards. */
    private static void screenshotClipboard() throws Exception {
        java.awt.datatransfer.Clipboard clipboard = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard();
        java.awt.datatransfer.Transferable before = clipboard.getContents(null);
        Class<?> tweaks = Class.forName("dev.modern189.boot.ClientTweaks");
        Field configField = tweaks.getDeclaredField("CONFIG");
        configField.setAccessible(true);
        java.util.Properties config = (java.util.Properties) configField.get(null);
        String old = config.getProperty("copyScreenshots");
        java.awt.image.BufferedImage shot = new java.awt.image.BufferedImage(37, 21, java.awt.image.BufferedImage.TYPE_INT_RGB);
        Object pasted;
        try {
            config.setProperty("copyScreenshots", "true");
            Method copy = tweaks.getDeclaredMethod("copyToClipboard", java.awt.image.RenderedImage.class);
            copy.setAccessible(true);
            copy.invoke(null, shot);
            pasted = clipboard.getData(java.awt.datatransfer.DataFlavor.imageFlavor);
        } finally {
            if (old == null) {
                config.remove("copyScreenshots");
            } else {
                config.setProperty("copyScreenshots", old);
            }
            if (before != null) {
                clipboard.setContents(before, null);
            }
        }
        java.awt.Image image = (java.awt.Image) pasted;
        boolean ok = image != null && image.getWidth(null) == 37 && image.getHeight(null) == 21;
        System.out.println("[m189test] RESULT screenshot-clipboard " + (ok ? "PASS" : "FAIL") + " pasted "
                + (image == null ? "nothing" : image.getWidth(null) + "x" + image.getHeight(null)) + ", clipboard restored");
    }

    /** The window's last windowed place, written at exit and read at the next start, survives the round trip. */
    private static void windowPlacement() throws Exception {
        Class<?> display = Class.forName("org.lwjgl.opengl.Display");
        Method save = display.getDeclaredMethod("savePlacement");
        Method read = display.getDeclaredMethod("readPlacement");
        save.setAccessible(true);
        read.setAccessible(true);
        int[] now = new int[4];
        String[] names = {"normalX", "normalY", "normalW", "normalH"};
        for (int i = 0; i < 4; i++) {
            Field f = display.getDeclaredField(names[i]);
            f.setAccessible(true);
            now[i] = f.getInt(null);
        }
        save.invoke(null);
        int[] back = (int[]) read.invoke(null);
        boolean ok = back != null && back[0] == now[0] && back[1] == now[1] && back[2] == now[2] && back[3] == now[3];
        System.out.println("[m189test] RESULT window-placement " + (ok ? "PASS" : "FAIL") + " window at " + now[0] + "," + now[1]
                + " " + now[2] + "x" + now[3] + ", read back " + (back == null ? "nothing" : back[0] + "," + back[1] + " "
                + back[2] + "x" + back[3]));
    }

    /** The disconnected screen after a server connection: Reconnect under Back to server list, for that server. */
    private static void reconnect() throws Exception {
        Class<?> minecraft = Class.forName("net.minecraft.client.Minecraft");
        Class<?> guiScreen = Class.forName("net.minecraft.client.gui.GuiScreen");
        Object mc = minecraft.getMethod("func_71410_x").invoke(null);
        Field last = Class.forName("modern189.fml.ClientExtras").getDeclaredField("lastServer");
        last.setAccessible(true);
        last.set(null, Class.forName("net.minecraft.client.multiplayer.ServerData")
                .getConstructor(String.class, String.class, boolean.class).newInstance("m189test", "127.0.0.1:1", false));
        Object disconnected = Class.forName("net.minecraft.client.gui.GuiDisconnected")
                .getConstructor(guiScreen, String.class, Class.forName("net.minecraft.util.IChatComponent"))
                .newInstance(null, "disconnect.lost", Class.forName("net.minecraft.util.ChatComponentText")
                        .getConstructor(String.class).newInstance("m189test"));
        Method display = minecraft.getMethod("func_147108_a", guiScreen);
        display.invoke(mc, disconnected);
        Object back = findButton(disconnected, 0);
        Object again = findButton(disconnected, 0x6d189013);
        Class<?> button = Class.forName("net.minecraft.client.gui.GuiButton");
        Field y = button.getField("field_146129_i");
        String label = again == null ? null : (String) button.getField("field_146126_j").get(again);
        boolean ok = back != null && again != null && "Reconnect".equals(label) && y.getInt(again) > y.getInt(back);
        last.set(null, null);
        display.invoke(mc, (Object) null);
        System.out.println("[m189test] RESULT reconnect-button " + (ok ? "PASS" : "FAIL") + " "
                + (again == null ? "no Reconnect button" : "\"" + label + "\" under Back to server list"));
    }

    /** No stream key in the key list or bound to a key, and the stream is the game's NullStream (no Twitch SDK). */
    private static void twitch() throws Exception {
        Class<?> minecraft = Class.forName("net.minecraft.client.Minecraft");
        Object mc = minecraft.getMethod("func_71410_x").invoke(null);
        Object settings = minecraft.getField("field_71474_y").get(mc);
        Field all = settings.getClass().getDeclaredField("field_74324_K");
        all.setAccessible(true);
        List<Object> keys = java.util.Arrays.asList((Object[]) all.get(settings));
        int listed = 0, bound = 0;
        for (String name : new String[] {"field_152396_an", "field_152397_ao", "field_152398_ap", "field_152399_aq"}) {
            Field f = settings.getClass().getDeclaredField(name);
            f.setAccessible(true);
            Object key = f.get(settings);
            listed += keys.contains(key) ? 1 : 0;
            bound += (Integer) key.getClass().getMethod("func_151463_i").invoke(key) != 0 ? 1 : 0;
        }
        Object stream = minecraft.getMethod("func_152346_Z").invoke(mc);
        boolean sdk = isLoaded("tv.twitch.Core");
        String streamClass = stream.getClass().getName();
        boolean ok = listed == 0 && bound == 0 && streamClass.equals("net.minecraft.client.stream.NullStream") && !sdk;
        System.out.println("[m189test] RESULT twitch-removed " + (ok ? "PASS" : "FAIL") + " stream keys in Controls: " + listed
                + ", bound: " + bound + "; stream " + streamClass + ", Twitch SDK " + (sdk ? "loaded" : "not loaded"));
    }

    private static boolean isLoaded(String name) throws Exception {
        Method find = ClassLoader.class.getDeclaredMethod("findLoadedClass", String.class);
        find.setAccessible(true);
        return find.invoke(ClassLoader.getSystemClassLoader(), name) != null
                || find.invoke(Class.forName("net.minecraft.client.Minecraft").getClassLoader(), name) != null;
    }

    /** Minimized, the frame cap drops to 10; restored, it is back to what it was. Waits for the window to follow. */
    private static void minimizedFramerate() throws Exception {
        Class<?> minecraft = Class.forName("net.minecraft.client.Minecraft");
        Object mc = minecraft.getMethod("func_71410_x").invoke(null);
        Method limit = minecraft.getMethod("func_90020_K");
        Class<?> glfw = Class.forName("org.lwjgl.glfw.GLFW");
        long window = (Long) Class.forName("org.lwjgl.opengl.Display").getMethod("getHandle").invoke(null);
        setMinimized(glfw, window, false);
        int before = (Integer) limit.invoke(mc);
        boolean wentDown = setMinimized(glfw, window, true);
        int minimized = (Integer) limit.invoke(mc);
        boolean cameBack = setMinimized(glfw, window, false);
        int after = (Integer) limit.invoke(mc);
        boolean ok = wentDown && cameBack && minimized == Math.min(before, 10) && after == before;
        System.out.println("[m189test] RESULT background-framerate " + (ok ? "PASS" : "FAIL") + " frame cap " + before
                + ", minimized " + minimized + (wentDown ? "" : " (window did not minimize)") + ", restored " + after
                + (cameBack ? "" : " (window did not come back)"));
    }

    private static boolean setMinimized(Class<?> glfw, long window, boolean minimized) throws Exception {
        glfw.getMethod(minimized ? "glfwIconifyWindow" : "glfwRestoreWindow", long.class).invoke(null, window);
        if (!minimized) {
            glfw.getMethod("glfwFocusWindow", long.class).invoke(null, window);
        }
        Method visible = Class.forName("org.lwjgl.opengl.Display").getMethod("isVisible");
        for (int i = 0; i < 40; i++) {
            glfw.getMethod("glfwPollEvents").invoke(null);
            if ((Boolean) visible.invoke(null) != minimized) {
                return true;
            }
            Thread.sleep(50);
        }
        return false;
    }

    /**
     * The window checks read the real window; someone using the computer during the run can minimize it or take the
     * focus, so it is restored and focused first.
     */
    private static void showWindow() throws Exception {
        Class<?> glfw = Class.forName("org.lwjgl.glfw.GLFW");
        long window = (Long) Class.forName("org.lwjgl.opengl.Display").getMethod("getHandle").invoke(null);
        setMinimized(glfw, window, false);
    }

    /** Looks at the button list and, for vanilla's screen, the two-column option rows. */
    private static boolean mentionsAnaglyph(Object screen) throws Exception {
        Class<?> optionButton = Class.forName("net.minecraft.client.gui.GuiOptionButton");
        Method option = optionButton.getMethod("func_146136_c");
        List<Object> buttons = new ArrayList<Object>();
        Field list = Class.forName("net.minecraft.client.gui.GuiScreen").getDeclaredField("field_146292_n");
        list.setAccessible(true);
        buttons.addAll((List<?>) list.get(screen));
        try {
            Field rowList = screen.getClass().getDeclaredField("field_146501_h");
            rowList.setAccessible(true);
            Object rows = rowList.get(screen);
            Field rowsField = rows.getClass().getDeclaredField("field_148184_k");
            rowsField.setAccessible(true);
            Class<?> rowClass = Class.forName("net.minecraft.client.gui.GuiOptionsRowList$Row");
            for (Object row : (List<?>) rowsField.get(rows)) {
                for (String side : new String[] {"field_148323_b", "field_148324_c"}) {
                    Field f = rowClass.getDeclaredField(side);
                    f.setAccessible(true);
                    buttons.add(f.get(row));
                }
            }
        } catch (NoSuchFieldException ignored) {
        }
        for (Object b : buttons) {
            if (b != null && optionButton.isInstance(b) && String.valueOf(option.invoke(b)).equals("ANAGLYPH")) {
                return true;
            }
        }
        return false;
    }

    /**
     * The cursor is read back from the system, so someone using the computer during the run can move it in between;
     * the window takes the focus first and the check gets three tries.
     */
    private static void cursor() throws Exception {
        Class<?> minecraft = Class.forName("net.minecraft.client.Minecraft");
        Object mc = minecraft.getMethod("func_71410_x").invoke(null);
        Object helper = minecraft.getField("field_71417_B").get(mc);
        long window = (Long) Class.forName("org.lwjgl.opengl.Display").getMethod("getHandle").invoke(null);
        Class<?> glfw = Class.forName("org.lwjgl.glfw.GLFW");
        Method inputMode = glfw.getMethod("glfwGetInputMode", long.class, int.class);
        boolean rawSupported = (Boolean) glfw.getMethod("glfwRawMouseMotionSupported").invoke(null);
        int[] w = new int[1], h = new int[1];
        glfw.getMethod("glfwGetWindowSize", long.class, int[].class, int[].class).invoke(null, window, w, h);
        double[] x = new double[1], y = new double[1];
        int raw = 0;
        boolean ok = false;
        for (int attempt = 0; attempt < 3 && !ok; attempt++) {
            glfw.getMethod("glfwFocusWindow", long.class).invoke(null, window);
            glfw.getMethod("glfwPollEvents").invoke(null);
            glfw.getMethod("glfwSetCursorPos", long.class, double.class, double.class).invoke(null, window, 5.0, 5.0);
            helper.getClass().getMethod("func_74372_a").invoke(helper);
            raw = (Integer) inputMode.invoke(null, window, glfw.getField("GLFW_RAW_MOUSE_MOTION").getInt(null));
            helper.getClass().getMethod("func_74373_b").invoke(helper);
            glfw.getMethod("glfwGetCursorPos", long.class, double[].class, double[].class).invoke(null, window, x, y);
            ok = Math.abs(x[0] - w[0] / 2.0) <= 2 && Math.abs(y[0] - h[0] / 2.0) <= 2;
        }
        System.out.println("[m189test] RESULT raw-mouse " + (!rawSupported || raw == 1 ? "PASS" : "FAIL")
                + " raw motion " + (rawSupported ? (raw == 1 ? "on" : "off") : "not supported here") + " while the mouse is captured");
        System.out.println("[m189test] RESULT cursor-centered " + (ok ? "PASS" : "FAIL") + " cursor at " + (int) x[0] + ","
                + (int) y[0] + " after grab and release, window " + w[0] + "x" + h[0]);
    }
}

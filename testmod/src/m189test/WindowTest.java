package m189test;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Properties;
import org.lwjgl.LWJGLUtil;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWCursorPosCallback;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.legacy.implementation.glfw.GLFWKeyboardImplementation;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.DisplayMode;
import org.lwjgl.opengl.PixelFormat;

/**
 * The window, the mouse and the keys without the game: called in the order Minecraft does, in an empty folder, with boot.jar,
 * lwjgl2shim.jar and LWJGL 3 on the class path.
 */
public final class WindowTest {
    private static int failed;

    public static void main(String[] args) throws Exception {
        new File("config").mkdirs();
        File placement = new File("config", "modern189-window.properties");
        placement.delete();
        FileWriter config = new FileWriter("config/modern189.properties");
        config.write("rawMouseInput=true\n");
        config.close();

        // --fullscreen: asked for before there is a window.
        Display.setFullscreen(true);
        DisplayMode desktop = Display.getDesktopDisplayMode();
        int[] screen = {desktop.getWidth(), desktop.getHeight()};
        same("mode when started in fullscreen", screen, Display.getDisplayMode().getWidth(), Display.getDisplayMode().getHeight());
        Display.create(new PixelFormat().withDepthBits(24));
        same("started in fullscreen", screen, size());
        f11(false);
        same("window after starting in fullscreen", new int[] {854, 480}, size());

        long window = GLFW.glfwGetCurrentContext();
        if (LWJGLUtil.getPlatform() == LWJGLUtil.PLATFORM_WINDOWS) {
            // As mods for LWJGL 2 look it up (Windows Keyboard Fixes); without it no world opened.
            Field impl = Display.class.getDeclaredField("display_impl");
            impl.setAccessible(true);
            Field hwnd = Class.forName("org.lwjgl.opengl.WindowsDisplay").getDeclaredField("hwnd");
            hwnd.setAccessible(true);
            if ((Long) hwnd.get(impl.get(null)) != GLFWNativeWin32.glfwGetWin32Window(window)) {
                failed++;
                System.out.println("FAIL the window's Windows handle");
            }
        }
        GLFW.glfwSetWindowSize(window, 700, 400);
        GLFW.glfwSetWindowPos(window, 123, 145);
        Display.processMessages();
        f11(true);
        same("fullscreen", screen, size());
        Display.processMessages();
        f11(false);
        same("window after F11 twice", new int[] {123, 145, 700, 400}, bounds());

        GLFW.glfwMaximizeWindow(window);
        Display.processMessages();
        int[] maximized = bounds();
        f11(true);
        same("fullscreen from a maximized window", screen, size());
        Display.processMessages();
        f11(false);
        same("maximized window after F11 twice", maximized, bounds());
        GLFW.glfwRestoreWindow(window);
        same("restored after that", new int[] {123, 145, 700, 400}, bounds());

        Mouse.setGrabbed(true);
        same("raw input", new int[] {1}, GLFW.glfwGetInputMode(window, GLFW.GLFW_RAW_MOUSE_MOTION));
        GLFW.glfwSetInputMode(window, GLFW.GLFW_RAW_MOUSE_MOTION, GLFW.GLFW_FALSE);
        Mouse.setGrabbed(false);
        Mouse.setGrabbed(true);
        same("raw input after a mod switched it off", new int[] {0}, GLFW.glfwGetInputMode(window, GLFW.GLFW_RAW_MOUSE_MOTION));
        move(1000, 1000);
        turned();
        f11(true);
        move(1000, 1000);
        same("view turned by F11", new int[] {0, 0}, turned());
        move(1003, 998);
        same("view turned by the mouse", new int[] {3, 2}, turned());
        same("the grabbed mouse is in the window", new int[] {1}, Mouse.isInsideWindow() ? 1 : 0);

        Mouse.setGrabbed(false);
        move(10, 20);
        Mouse.poll();
        same("pointer in fullscreen", new int[] {10, screen[1] - 21}, Mouse.getX(), Mouse.getY());
        f11(false);
        Mouse.poll();
        same("pointer not moved since F11", new int[] {10, 400 - 21}, Mouse.getX(), Mouse.getY());

        f11(true);
        Display.destroy();
        Properties saved = new Properties();
        InputStream in = new FileInputStream(placement);
        saved.load(in);
        in.close();
        same("window saved when closed in fullscreen", new int[] {123, 145, 700, 400}, number(saved, "x"), number(saved, "y"),
                number(saved, "width"), number(saved, "height"));

        // Saved by modern189 1.0.16 after F11: a window as large as the monitor.
        FileWriter old = new FileWriter(placement);
        old.write("x=0\ny=30\nwidth=" + screen[0] + "\nheight=" + (screen[1] - 19) + "\nmaximized=false\n");
        old.close();
        Display.setFullscreen(false);
        Display.setDisplayMode(new DisplayMode(854, 480));
        Display.create(new PixelFormat().withDepthBits(24));
        window = GLFW.glfwGetCurrentContext();
        same("the old window is maximized", new int[] {1}, GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_MAXIMIZED));
        GLFW.glfwRestoreWindow(window);
        same("and can be made smaller", new int[] {854, 480}, size());
        Display.destroy();
        letterKey();
        System.out.println("[m189test] RESULT window " + (failed == 0 ? "PASS" : "FAIL " + failed));
    }

    /** Minecraft.toggleFullscreen. */
    /** The / of a Brazilian keyboard, which GLFW has no name for: pressed and let go under its letter. */
    private static void letterKey() throws Exception {
        GLFWKeyboardImplementation keyboard = new GLFWKeyboardImplementation();
        Method key = GLFWKeyboardImplementation.class.getDeclaredMethod("key", int.class, int.class, int.class);
        Method character = GLFWKeyboardImplementation.class.getDeclaredMethod("character", int.class);
        key.setAccessible(true);
        character.setAccessible(true);
        ByteBuffer events = ByteBuffer.allocate(Keyboard.EVENT_SIZE * 4), down = ByteBuffer.allocate(512);
        key.invoke(keyboard, GLFW.GLFW_KEY_UNKNOWN, 0x73, GLFW.GLFW_PRESS);
        character.invoke(keyboard, (int) '/');
        // Held on, now with Shift.
        key.invoke(keyboard, GLFW.GLFW_KEY_UNKNOWN, 0x73, GLFW.GLFW_REPEAT);
        character.invoke(keyboard, (int) '?');
        keyboard.pollKeyboard(down);
        same("a key known by its letter is down", new int[] {1}, down.get(256 + '/'));
        key.invoke(keyboard, GLFW.GLFW_KEY_UNKNOWN, 0x73, GLFW.GLFW_RELEASE);
        keyboard.pollKeyboard(down);
        same("and up", new int[] {0}, down.get(256 + '/'));
        keyboard.readKeyboard(events);
        int n = Keyboard.EVENT_SIZE;
        same("its letter when pressed, held and let go", new int[] {'/', '?', '/'}, events.getInt(5), events.getInt(n + 5), events.getInt(2 * n + 5));
        events.clear();
        character.invoke(keyboard, 0x1F600);
        keyboard.readKeyboard(events);
        same("both halves of an emoji", new int[] {0xD83D, 0xDE00}, events.getInt(5), events.getInt(n + 5));
        same("its state", new int[] {1, 1, 0}, events.get(4), events.get(n + 4), events.get(2 * n + 4));
    }

    private static void f11(boolean on) throws Exception {
        Display.setDisplayMode(on ? Display.getDesktopDisplayMode() : new DisplayMode(854, 480));
        Display.setFullscreen(on);
        Display.setVSyncEnabled(false);
    }

    private static int[] bounds() {
        int[] x = new int[1], y = new int[1], w = new int[1], h = new int[1];
        GLFW.glfwGetWindowPos(GLFW.glfwGetCurrentContext(), x, y);
        GLFW.glfwGetWindowSize(GLFW.glfwGetCurrentContext(), w, h);
        return new int[] {x[0], y[0], w[0], h[0]};
    }

    private static int[] size() {
        return Arrays.copyOfRange(bounds(), 2, 4);
    }

    /** A motion as GLFW reports it. */
    private static void move(double x, double y) {
        GLFWCursorPosCallback callback = GLFW.glfwSetCursorPosCallback(GLFW.glfwGetCurrentContext(), null);
        GLFW.glfwSetCursorPosCallback(GLFW.glfwGetCurrentContext(), callback);
        callback.invoke(GLFW.glfwGetCurrentContext(), x, y);
    }

    private static int[] turned() {
        Mouse.poll();
        return new int[] {Mouse.getDX(), Mouse.getDY()};
    }

    private static int number(Properties p, String key) {
        return Integer.parseInt(p.getProperty(key));
    }

    private static void same(String what, int[] wanted, int... got) {
        boolean ok = Arrays.equals(wanted, got);
        failed += ok ? 0 : 1;
        System.out.println("[m189test] " + (ok ? "ok    " : "WRONG ") + what + ": " + Arrays.toString(got)
                + (ok ? "" : ", not " + Arrays.toString(wanted)));
    }
}

package m189test;

import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/**
 * The modern189 PvP client, when its jar is in the mods folder: every module on at once, the HUD drawn, the HUD editor,
 * menu and a settings screen open (each with a screenshot to look at), toggle sprint, zoom and the config file.
 */
final class PvpTest {
    private int step;
    private Class<?> modules;
    private Object mc;

    static boolean present() {
        try {
            Class.forName("m189pvp.Modules", false, PvpTest.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private int failures() throws Exception {
        return Class.forName("m189pvp.Failures").getField("count").getInt(null);
    }

    private void show(String screen, Object... args) throws Exception {
        Class<?> guiScreen = Class.forName("net.minecraft.client.gui.GuiScreen");
        Object gui = null;
        if (screen != null) {
            Constructor<?> c = Class.forName(screen).getConstructors()[0];
            gui = c.newInstance(args);
        }
        mc.getClass().getMethod("func_147108_a", guiScreen).invoke(mc, gui);
    }

    private Object settings() throws Exception {
        return mc.getClass().getField("field_71474_y").get(mc);
    }

    boolean tick(Object mc) throws Exception {
        this.mc = mc;
        step++;
        if (step == 1) {
            modules = Class.forName("m189pvp.Modules");
            List<?> all = (List<?>) modules.getField("all").get(null);
            for (Object module : all) {
                module.getClass().getMethod("setEnabled", boolean.class).invoke(module, true);
            }
            System.out.println("[m189test] RESULT pvp-loaded " + (all.size() >= 20 ? "PASS" : "FAIL") + " " + all.size()
                    + " modules, all switched on");
            return false;
        }
        if (step == 20) {
            WorldExtrasTest.screenshot(mc, "m189test-pvp.png");
            int frames = Class.forName("m189pvp.Events").getField("hudFrames").getInt(null);
            System.out.println("[m189test] RESULT pvp-hud " + (frames > 5 && failures() == 0 ? "PASS" : "FAIL") + " HUD drawn in "
                    + frames + " frames with every module on, " + failures() + " failures");
            show("m189pvp.gui.HudEditorScreen", (Object) null);
            return false;
        }
        if (step == 30) {
            WorldExtrasTest.screenshot(mc, "m189test-pvp-editor.png");
            show("m189pvp.gui.MenuScreen", (Object) null);
            return false;
        }
        if (step == 38) {
            WorldExtrasTest.screenshot(mc, "m189test-pvp-menu.png");
            Object keystrokes = modules.getMethod("get", String.class).invoke(null, "keystrokes");
            show("m189pvp.gui.SettingsScreen", null, keystrokes);
            return false;
        }
        if (step == 46) {
            WorldExtrasTest.screenshot(mc, "m189test-pvp-settings.png");
            show(null);
            System.out.println("[m189test] RESULT pvp-screens " + (failures() == 0 ? "PASS" : "FAIL")
                    + " HUD editor, menu and settings drawn, " + failures() + " failures");
            return false;
        }
        if (step == 50) {
            Object toggle = modules.getField("toggleSprint").get(null);
            Object key = settings().getClass().getField("field_151444_V").get(settings());
            int code = (Integer) key.getClass().getMethod("func_151463_i").invoke(key);
            java.lang.reflect.Method down = key.getClass().getMethod("func_151470_d");
            toggle.getClass().getMethod("pressed", int.class).invoke(toggle, code);
            toggle.getClass().getMethod("apply").invoke(toggle);
            boolean held = (Boolean) down.invoke(key);
            toggle.getClass().getMethod("pressed", int.class).invoke(toggle, code);
            toggle.getClass().getMethod("apply").invoke(toggle);
            boolean released = !(Boolean) down.invoke(key);
            System.out.println("[m189test] RESULT pvp-toggle-sprint " + (held && released ? "PASS" : "FAIL")
                    + " sprint key held after one press: " + held + ", released after the second: " + released);
            Class.forName("m189pvp.feature.Zoom").getField("testZoom").setBoolean(null, true);
            return false;
        }
        if (step == 60) {
            Object zoom = modules.getField("zoom").get(null);
            float fov = (Float) zoom.getClass().getMethod("fov", float.class).invoke(zoom, 70f);
            Class.forName("m189pvp.feature.Zoom").getField("testZoom").setBoolean(null, false);
            System.out.println("[m189test] RESULT pvp-zoom " + (fov < 30 ? "PASS" : "FAIL") + " field of view 70 -> "
                    + String.format("%.1f", fov) + " while zooming");
            return false;
        }
        if (step == 62) {
            Class.forName("m189pvp.Config").getMethod("save").invoke(null);
            File file = new File((File) mc.getClass().getField("field_71412_D").get(mc), "config/m189pvp.json");
            String json = file.isFile() ? new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8) : "";
            System.out.println("[m189test] RESULT pvp-config " + (json.contains("\"keystrokes\"") ? "PASS" : "FAIL") + " "
                    + file.getName() + " " + json.length() + " bytes");
            return false;
        }
        if (step == 64) {
            Object chat = modules.getField("compactChat").get(null);
            Object ingame = mc.getClass().getField("field_71456_v").get(mc);
            Object gui = ingame.getClass().getMethod("func_146158_b").invoke(ingame);
            Field lines = gui.getClass().getDeclaredField("field_146252_h");
            lines.setAccessible(true);
            int before = ((List<?>) lines.get(gui)).size();
            Object text = Class.forName("net.minecraft.util.ChatComponentText").getConstructor(String.class)
                    .newInstance("m189test compact chat");
            java.lang.reflect.Method print = chat.getClass().getMethod("print",
                    Class.forName("net.minecraft.util.IChatComponent"));
            for (int i = 0; i < 3; i++) {
                print.invoke(chat, text);
            }
            int added = ((List<?>) lines.get(gui)).size() - before;
            System.out.println("[m189test] RESULT pvp-compact-chat " + (added == 1 ? "PASS" : "FAIL")
                    + " the same message 3 times added " + added + " line(s)");
            return false;
        }
        if (step == 66) {
            Field gamma = settings().getClass().getField("field_74333_Y");
            float bright = gamma.getFloat(settings());
            List<?> all = (List<?>) modules.getField("all").get(null);
            for (Object module : all) {
                module.getClass().getMethod("setEnabled", boolean.class).invoke(module, false);
            }
            float back = gamma.getFloat(settings());
            System.out.println("[m189test] RESULT pvp-fullbright " + (bright >= 100 && back <= 1 ? "PASS" : "FAIL")
                    + " gamma " + bright + " on, " + back + " off");
            System.out.println("[m189test] RESULT pvp-no-failures " + (failures() == 0 ? "PASS" : "FAIL") + " "
                    + failures() + " module failures");
            return true;
        }
        return false;
    }
}

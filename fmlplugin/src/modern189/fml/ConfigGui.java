package modern189.fml;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Scanner;

import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.client.config.ConfigGuiType;
import net.minecraftforge.fml.client.config.DummyConfigElement;
import net.minecraftforge.fml.client.config.GuiConfig;
import net.minecraftforge.fml.client.config.IConfigElement;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Mods > modern189 > Config: the client tweaks in config/modern189.properties, which the boot agent reads at start. */
public class ConfigGui extends GuiConfig {
    private static final String[][] OPTIONS = {
        {"noHitDelay", "true", "No hit delay", "No 10-tick attack cooldown after a swing that hits nothing, in singleplayer"},
        {"noHitDelayMultiplayer", "false", "No hit delay on servers", "Also on servers; some anti-cheats flag it, so off by default"},
        {"betterKeybinds", "true", "Better keybinds", "Keys held while a screen closes take effect at once, like 1.12+"},
        {"windowTheme", "true", "Window theme", "The window title bar follows the Windows light/dark setting"},
        {"asyncScreenshots", "true", "Async screenshots", "F2 writes the PNG on a background thread instead of freezing the game"},
        {"rawMouseInput", "true", "Raw mouse input", "Mouse movement in the game without the system's pointer acceleration, like 1.15+"},
        {"borderlessFullscreen", "true", "Borderless fullscreen", "F11 at the desktop resolution makes a borderless window: quick alt-tab, no black flash"},
        {"shiftDrag", "true", "Shift-drag in inventories", "Shift + held left button moves every slot the mouse passes over (off with Mouse Tweaks)"},
        {"muteInBackground", "false", "Mute in background", "No sound while another window has the focus"},
        {"reconnectButton", "true", "Reconnect button", "Reconnect on the screen shown after losing a server connection"},
        {"darkLoadingScreen", "true", "Dark loading screen", "The loading screens are dark instead of white"},
        {"copyScreenshots", "false", "Copy screenshots", "F2 also copies the screenshot to the clipboard"},
        {"rememberWindow", "true", "Remember window", "The window opens where and as large as it was when the game closed"},
        {"toggleSprint", "false", "Toggle sprint", "The sprint key switches sprinting on and off instead of being held"},
        {"toggleSneak", "false", "Toggle sneak", "The sneak key switches sneaking on and off instead of being held"},
        {"zoomKey", "true", "Zoom key", "A Zoom key (C) in Controls, when OptiFine (which has its own) is not installed"},
        {"durabilityTooltip", "true", "Durability in tooltips", "Damaged tools and armour show the durability left"},
        {"chatTimestamps", "false", "Chat timestamps", "Chat messages start with the time they arrived"},
        {"showFps", "false", "Show FPS", "Frames per second in the top left corner"},
        {"fastDebugScreen", "true", "Fast F3 screen", "The F3 text is drawn at most 20 times a second instead of every frame, which costs far fewer FPS"},
    };
    private static volatile List<Option> shown = new ArrayList<Option>();

    public ConfigGui(GuiScreen parent) {
        super(parent, elements(), "modern189", false, true, "modern189", "Changes apply after restarting the game");
    }

    static File file() {
        return new File(Loader.instance().getConfigDir(), "modern189.properties");
    }

    private static List<IConfigElement> elements() {
        Properties current = read();
        List<Option> options = new ArrayList<Option>();
        for (String[] option : OPTIONS) {
            Boolean def = Boolean.valueOf(option[1]);
            options.add(new Option(option[0], option[2], option[3], ConfigGuiType.BOOLEAN, def,
                    Boolean.valueOf(current.getProperty(option[0], option[1]).trim()), null, null));
        }
        options.add(new Option("menuFramerate", "Menu framerate", "Frame cap in menus outside a world (vanilla: 30); "
                + "the video setting still applies if lower", ConfigGuiType.INTEGER, Integer.valueOf(60),
                Integer.valueOf(number(current, "menuFramerate", 60, 10, 260)), Integer.valueOf(10), Integer.valueOf(260)));
        options.add(new Option("backgroundFramerate", "Background framerate", "Frame cap while another window has the "
                + "focus (10 when minimized); 0 turns it off", ConfigGuiType.INTEGER, Integer.valueOf(60),
                Integer.valueOf(number(current, "backgroundFramerate", 60, 0, 260)), Integer.valueOf(0), Integer.valueOf(260)));
        shown = options;
        return new ArrayList<IConfigElement>(options);
    }

    private static int number(Properties current, String key, int def, int min, int max) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(current.getProperty(key, String.valueOf(def)).trim())));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static Properties read() {
        Properties props = new Properties();
        try {
            InputStream in = new FileInputStream(file());
            try {
                props.load(in);
            } finally {
                in.close();
            }
        } catch (IOException ignored) {
        }
        return props;
    }

    /** Rewrites only the key=value lines, so the boot agent's comments in the file stay. */
    static void save() throws IOException {
        Map<String, String> values = new LinkedHashMap<String, String>();
        for (Option option : shown) {
            values.put(option.key, String.valueOf(option.get()));
        }
        StringBuilder out = new StringBuilder();
        File file = file();
        if (file.isFile()) {
            Scanner lines = new Scanner(file, "ISO-8859-1");
            try {
                while (lines.hasNextLine()) {
                    String line = lines.nextLine();
                    int eq = line.indexOf('=');
                    String key = eq > 0 && !line.startsWith("#") ? line.substring(0, eq).trim() : null;
                    if (key != null && values.containsKey(key)) {
                        line = key + "=" + values.remove(key);
                    }
                    out.append(line).append('\n');
                }
            } finally {
                lines.close();
            }
        }
        for (Map.Entry<String, String> left : values.entrySet()) {
            out.append(left.getKey()).append('=').append(left.getValue()).append('\n');
        }
        file.getParentFile().mkdirs();
        Writer writer = new OutputStreamWriter(new FileOutputStream(file), Charset.forName("ISO-8859-1"));
        try {
            writer.write(out.toString());
        } finally {
            writer.close();
        }
    }

    static int shownCount() {
        return shown.size();
    }

    static void setForTest(String key, Object value) {
        for (Option option : shown) {
            if (option.key.equals(key)) {
                option.set(value);
            }
        }
    }

    public static final class Saver {
        @SubscribeEvent
        public void changed(ConfigChangedEvent.OnConfigChangedEvent event) {
            if ("modern189".equals(event.modID)) {
                try {
                    save();
                } catch (IOException e) {
                    System.out.println("[modern189] cannot write " + file() + ": " + e);
                }
            }
        }
    }

    static final class Option extends DummyConfigElement {
        final String key;
        private final String label, description;

        Option(String key, String label, String description, ConfigGuiType type, Object defaultValue, Object value,
                Object min, Object max) {
            super(key, defaultValue, type, label, min, max);
            this.key = key;
            this.label = label;
            this.description = description;
            this.value = value;
        }

        /** Forge shows the name when the language key has no translation. */
        @Override
        public String getName() {
            return label;
        }

        /** Forge 1.8.9 stores the new value in defaultValue here, so the Done button would save nothing. */
        @Override
        public void set(Object value) {
            this.value = value;
        }

        @Override
        public String getComment() {
            return description;
        }
    }
}
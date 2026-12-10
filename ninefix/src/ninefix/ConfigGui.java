package ninefix;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.client.config.ConfigGuiType;
import net.minecraftforge.fml.client.config.DummyConfigElement;
import net.minecraftforge.fml.client.config.GuiConfig;
import net.minecraftforge.fml.client.config.IConfigElement;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Mods > NineFix > Config: Forge's own config screen over config/ninefix.properties. */
public class ConfigGui extends GuiConfig {
    private static volatile List<Option> shown = new ArrayList<Option>();

    public ConfigGui(GuiScreen parent) {
        super(parent, elements(), "ninefix", false, true, "NineFix", "Changes apply after restarting the game");
    }

    private static List<IConfigElement> elements() {
        List<Option> options = new ArrayList<Option>();
        for (String[] option : Config.OPTIONS) {
            options.add(new Option(option[0], option[1], option[2], ConfigGuiType.BOOLEAN, Boolean.TRUE,
                    Boolean.valueOf(Config.get(option[0])), null, null));
        }
        options.add(new Option(Config.CHAT_LINES_KEY, "Chat lines", "Chat history kept for scrolling, 100 in vanilla",
                ConfigGuiType.INTEGER, Integer.valueOf(Config.CHAT_LINES_DEFAULT), Integer.valueOf(Config.chatLines()),
                Integer.valueOf(Config.CHAT_LINES_MIN), Integer.valueOf(Config.CHAT_LINES_MAX)));
        shown = options;
        return new ArrayList<IConfigElement>(options);
    }

    static void save() {
        Map<String, String> values = new HashMap<String, String>();
        for (Option option : shown) {
            values.put(option.key, String.valueOf(option.get()));
        }
        Config.save(values);
    }

    static int shownCount() {
        return shown.size();
    }

    /** Sets one option and saves through the same event the Done button posts; returns what the file then holds. */
    static String saveForTest(String key, Object value) throws java.io.IOException {
        for (Option option : shown) {
            if (option.key.equals(key)) {
                option.set(value);
            }
        }
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                new ConfigChangedEvent.OnConfigChangedEvent("ninefix", null, false, true));
        java.util.Properties props = new java.util.Properties();
        java.io.InputStream in = new java.io.FileInputStream(new java.io.File("config", "ninefix.properties"));
        try {
            props.load(in);
        } finally {
            in.close();
        }
        return props.getProperty(key);
    }

    public static final class Saver {
        @SubscribeEvent
        public void changed(ConfigChangedEvent.OnConfigChangedEvent event) {
            if ("ninefix".equals(event.modID)) {
                save();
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
package ninefix;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Properties;

/** config/ninefix.properties, written with the defaults on first start. */
final class Config {
    private Config() {}

    private static final Properties PROPS = load();

    static final boolean FAST_WORKBENCH = get("fastWorkbench");
    static final boolean FAST_FURNACE = get("fastFurnace");
    static final boolean ENCHANTMENT_LEVELS = get("enchantmentLevels");
    static final boolean KEEP_SENT_MESSAGES = get("keepSentMessages");
    static final boolean FAST_WORLD_LOADING = get("fastWorldLoading");
    static final boolean ENTITY_NAN = get("entityNaN");

    private static boolean get(String key) {
        return Boolean.parseBoolean(PROPS.getProperty(key, "true").trim());
    }

    private static Properties load() {
        Properties defaults = new Properties();
        defaults.setProperty("fastWorkbench", "true");
        defaults.setProperty("fastFurnace", "true");
        defaults.setProperty("enchantmentLevels", "true");
        defaults.setProperty("keepSentMessages", "true");
        defaults.setProperty("fastWorldLoading", "true");
        defaults.setProperty("entityNaN", "true");
        Properties props = new Properties();
        props.putAll(defaults);
        File file = new File("config", "ninefix.properties");
        try {
            if (file.isFile()) {
                InputStream in = new FileInputStream(file);
                try {
                    props.load(in);
                } finally {
                    in.close();
                }
            }
            if (!props.keySet().containsAll(defaults.keySet()) || !file.isFile()) {
                file.getParentFile().mkdirs();
                OutputStream out = new FileOutputStream(file);
                try {
                    props.store(out, "NineFix (true/false)\n"
                            + " fastWorkbench - crafting tries the last matching recipe first\n"
                            + " fastFurnace   - furnaces remember smelting results per item\n"
                            + " enchantmentLevels - levels above X show as roman numerals instead of enchantment.level.N\n"
                            + " keepSentMessages  - the chat input history (up arrow) survives leaving a world\n"
                            + " fastWorldLoading  - no forced garbage collection when a world loads or unloads\n"
                            + " entityNaN     - NaN health or damage, usually from a mod bug, is ignored instead of corrupting the entity");
                } finally {
                    out.close();
                }
            }
        } catch (IOException e) {
            NineFix.LOG.warn("cannot read or write {}: {}", file.getAbsolutePath(), e);
        }
        return props;
    }
}

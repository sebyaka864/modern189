package ninefix;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;
import java.util.Properties;

/** config/ninefix.properties, written with the defaults on first start. Changes apply on the next start. */
final class Config {
    private Config() {}

    /** Key, label in the config screen, description. All default to true. */
    static final String[][] OPTIONS = {
        {"fastWorkbench", "Fast workbench", "Crafting tries the last matching recipe first"},
        {"fastFurnace", "Fast furnace", "Furnaces remember smelting results per item"},
        {"enchantmentLevels", "Enchantment levels", "Levels above X show as roman numerals instead of enchantment.level.N"},
        {"keepSentMessages", "Keep sent messages", "The chat input history (up arrow) survives leaving a world"},
        {"fastWorldLoading", "Fast world loading", "No forced garbage collection when a world loads or unloads"},
        {"entityNaN", "Entity NaN guard", "NaN health or damage, usually from a mod bug, is ignored instead of corrupting the entity"},
        {"noPotionShift", "No potion shift", "The inventory stays centered when potion effects are active, if they still fit on the left"},
        {"noNightVisionFlash", "No night vision flash", "No flashing when night vision is about to run out"},
        {"localeFix", "Turkish locale fix", "Turkish and Azerbaijani systems lowercase like English, avoiding the dotless i crashes"},
        {"xpOrbClumping", "XP orb clumping", "XP orbs within 4 blocks merge into one (same total XP), fewer entities at mob farms"},
        {"pingNumbers", "Ping numbers", "The tab list shows ping in milliseconds instead of bars"},
        {"fastLanguageSwitch", "Fast language switch", "Picking a language reloads only the language files, not every resource"},
        {"smoothScrolling", "Smooth scrolling", "Lists (servers, worlds, resource packs) scroll smoothly with the mouse wheel"},
        {"potionLevels", "Potion levels", "Potion levels above IV show as V, VI... in tooltips and the inventory"},
        {"hideOwnPotionParticles", "Hide own potion particles", "In first person, your own potion swirls do not spawn around the camera"},
        {"noPanoramaOverlay", "No panorama overlay", "The main menu panorama shows clear, without the white wash and dark gradient over it"},
    };
    static final String CHAT_LINES_KEY = "chatLines";
    static final int CHAT_LINES_DEFAULT = 500, CHAT_LINES_MIN = 100, CHAT_LINES_MAX = 32767;

    private static final File FILE = new File("config", "ninefix.properties");
    private static final Properties PROPS = load();

    static final boolean FAST_WORKBENCH = get("fastWorkbench");
    static final boolean FAST_FURNACE = get("fastFurnace");
    static final boolean ENCHANTMENT_LEVELS = get("enchantmentLevels");
    static final boolean KEEP_SENT_MESSAGES = get("keepSentMessages");
    static final boolean FAST_WORLD_LOADING = get("fastWorldLoading");
    static final boolean ENTITY_NAN = get("entityNaN");
    static final int CHAT_LINES = chatLines();
    static final boolean NO_POTION_SHIFT = get("noPotionShift");
    static final boolean NO_NIGHT_VISION_FLASH = get("noNightVisionFlash");
    static final boolean LOCALE_FIX = get("localeFix");
    static final boolean XP_ORB_CLUMPING = get("xpOrbClumping");
    static final boolean PING_NUMBERS = get("pingNumbers");
    static final boolean FAST_LANGUAGE_SWITCH = get("fastLanguageSwitch");
    static final boolean SMOOTH_SCROLLING = get("smoothScrolling");
    static final boolean POTION_LEVELS = get("potionLevels");
    static final boolean HIDE_OWN_POTION_PARTICLES = get("hideOwnPotionParticles");
    static final boolean NO_PANORAMA_OVERLAY = get("noPanoramaOverlay");

    static boolean get(String key) {
        return Boolean.parseBoolean(PROPS.getProperty(key, "true").trim());
    }

    static int chatLines() {
        try {
            return Math.max(CHAT_LINES_MIN, Math.min(CHAT_LINES_MAX, Integer.parseInt(PROPS.getProperty(CHAT_LINES_KEY).trim())));
        } catch (RuntimeException e) {
            return CHAT_LINES_MIN;
        }
    }

    static synchronized void save(Map<String, String> values) {
        PROPS.putAll(values);
        write(PROPS);
    }

    private static Properties load() {
        Properties defaults = new Properties();
        for (String[] option : OPTIONS) {
            defaults.setProperty(option[0], "true");
        }
        defaults.setProperty(CHAT_LINES_KEY, String.valueOf(CHAT_LINES_DEFAULT));
        Properties props = new Properties();
        props.putAll(defaults);
        try {
            if (FILE.isFile()) {
                InputStream in = new FileInputStream(FILE);
                try {
                    props.load(in);
                } finally {
                    in.close();
                }
            }
        } catch (IOException e) {
            NineFix.LOG.warn("cannot read {}: {}", FILE.getAbsolutePath(), e);
        }
        if (!props.keySet().containsAll(defaults.keySet()) || !FILE.isFile()) {
            write(props);
        }
        return props;
    }

    private static void write(Properties props) {
        StringBuilder header = new StringBuilder("NineFix (true/false, chatLines is a number), also editable in Mods > NineFix > Config");
        for (String[] option : OPTIONS) {
            header.append("\n ").append(option[0]).append(" - ").append(option[2]);
        }
        header.append("\n ").append(CHAT_LINES_KEY).append(" - chat history kept for scrolling, 100 in vanilla (")
                .append(CHAT_LINES_MIN).append('-').append(CHAT_LINES_MAX).append(')');
        try {
            FILE.getParentFile().mkdirs();
            OutputStream out = new FileOutputStream(FILE);
            try {
                props.store(out, header.toString());
            } finally {
                out.close();
            }
        } catch (IOException e) {
            NineFix.LOG.warn("cannot write {}: {}", FILE.getAbsolutePath(), e);
        }
    }
}
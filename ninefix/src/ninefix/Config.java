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
    static final boolean COMPACT_CHAT = get("compactChat");
    static final int CHAT_LINES = number("chatLines", 100, 32767);
    static final boolean NO_POTION_SHIFT = get("noPotionShift");
    static final boolean NO_NIGHT_VISION_FLASH = get("noNightVisionFlash");
    static final boolean LOCALE_FIX = get("localeFix");
    static final boolean XP_ORB_CLUMPING = get("xpOrbClumping");
    static final boolean PING_NUMBERS = get("pingNumbers");
    static final boolean FAST_LANGUAGE_SWITCH = get("fastLanguageSwitch");
    static final boolean SMOOTH_SCROLLING = get("smoothScrolling");
    static final boolean POTION_LEVELS = get("potionLevels");
    static final boolean HIDE_OWN_POTION_PARTICLES = get("hideOwnPotionParticles");

    private static boolean get(String key) {
        return Boolean.parseBoolean(PROPS.getProperty(key, "true").trim());
    }

    private static int number(String key, int min, int max) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(PROPS.getProperty(key).trim())));
        } catch (RuntimeException e) {
            return min;
        }
    }

    private static Properties load() {
        Properties defaults = new Properties();
        defaults.setProperty("fastWorkbench", "true");
        defaults.setProperty("fastFurnace", "true");
        defaults.setProperty("enchantmentLevels", "true");
        defaults.setProperty("keepSentMessages", "true");
        defaults.setProperty("fastWorldLoading", "true");
        defaults.setProperty("entityNaN", "true");
        defaults.setProperty("compactChat", "true");
        defaults.setProperty("chatLines", "500");
        defaults.setProperty("noPotionShift", "true");
        defaults.setProperty("noNightVisionFlash", "true");
        defaults.setProperty("localeFix", "true");
        defaults.setProperty("xpOrbClumping", "true");
        defaults.setProperty("pingNumbers", "true");
        defaults.setProperty("fastLanguageSwitch", "true");
        defaults.setProperty("smoothScrolling", "true");
        defaults.setProperty("potionLevels", "true");
        defaults.setProperty("hideOwnPotionParticles", "true");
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
                    props.store(out, "NineFix (true/false, chatLines is a number)\n"
                            + " fastWorkbench - crafting tries the last matching recipe first\n"
                            + " fastFurnace   - furnaces remember smelting results per item\n"
                            + " enchantmentLevels - levels above X show as roman numerals instead of enchantment.level.N\n"
                            + " keepSentMessages  - the chat input history (up arrow) survives leaving a world\n"
                            + " fastWorldLoading  - no forced garbage collection when a world loads or unloads\n"
                            + " entityNaN     - NaN health or damage, usually from a mod bug, is ignored instead of corrupting the entity\n"
                            + " compactChat   - a repeated chat message replaces the previous one with a (2), (3)... counter\n"
                            + " chatLines     - chat history kept for scrolling, 100 in vanilla (100-32767)\n"
                            + " noPotionShift - the inventory stays centered when potion effects are active, if they still fit on the left\n"
                            + " noNightVisionFlash - no flashing when night vision is about to run out\n"
                            + " localeFix     - Turkish and Azerbaijani systems lowercase like English, avoiding the dotless i crashes\n"
                            + " xpOrbClumping - nearby XP orbs merge into one (same total XP), fewer entities at mob farms\n"
                            + " pingNumbers   - the tab list shows ping in milliseconds instead of bars\n"
                            + " fastLanguageSwitch - picking a language reloads only the language files, not every resource\n"
                            + " smoothScrolling - lists (servers, worlds, resource packs) scroll smoothly with the mouse wheel\n"
                            + " potionLevels  - potion levels above IV show as V, VI... in tooltips and the inventory\n"
                            + " hideOwnPotionParticles - in first person, your own potion swirls do not spawn around the camera");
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

package ninefix;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;

/** Called from CraftingManager and FurnaceRecipes as patched by {@link NineFixTransformer}. */
public final class Hooks {
    private Hooks() {}

    /** Switched off by the self test to get vanilla answers to compare with. */
    public static volatile boolean enabled = true;

    // Fast Workbench: the recipe that matched last is tried before the full scan of every registered recipe.
    // Crafting the same thing again (shift-click, refilling the grid) then costs one match instead of thousands.

    private static volatile IRecipe lastRecipe;

    public static ItemStack craft(InventoryCrafting inv, World world) {
        IRecipe recipe = lastRecipe;
        return enabled && recipe != null && recipe.func_77569_a(inv, world) ? recipe.func_77572_b(inv) : null;
    }

    public static ItemStack[] remaining(InventoryCrafting inv, World world) {
        IRecipe recipe = lastRecipe;
        return enabled && recipe != null && recipe.func_77569_a(inv, world) ? recipe.func_179532_b(inv) : null;
    }

    public static boolean matches(IRecipe recipe, InventoryCrafting inv, World world) {
        boolean matches = recipe.func_77569_a(inv, world);
        if (matches && enabled) {
            lastRecipe = recipe;
        }
        return matches;
    }

    // Fast Furnace: getSmeltingResult compares the input with every smelting recipe, for every furnace, every tick.
    // Its answer only depends on the input's item and metadata, so it is remembered per (item, metadata) until the
    // recipe map changes size or is replaced.

    public static final Object MISS = new Object();
    private static final Object NONE = new Object();
    private static final ConcurrentHashMap<Item, Map<Integer, Object>> smelting = new ConcurrentHashMap<Item, Map<Integer, Object>>();
    private static volatile Map<?, ?> smeltingList;
    private static volatile int smeltingSize = -1;

    public static Object smeltLookup(FurnaceRecipes recipes, ItemStack input) {
        Item item = input == null ? null : input.func_77973_b();
        if (!enabled || item == null) {
            return MISS;
        }
        Map<?, ?> list = recipes.func_77599_b();
        if (list != smeltingList || list.size() != smeltingSize) {
            smelting.clear();
            smeltingList = list;
            smeltingSize = list.size();
            return MISS;
        }
        Map<Integer, Object> byMeta = smelting.get(item);
        Object result = byMeta == null ? null : byMeta.get(input.func_77960_j());
        return result == null ? MISS : result == NONE ? null : result;
    }

    public static ItemStack smeltStore(ItemStack result, ItemStack input) {
        Item item = input == null ? null : input.func_77973_b();
        if (enabled && item != null && smeltingList != null) {
            Map<Integer, Object> byMeta = smelting.get(item);
            if (byMeta == null) {
                byMeta = new ConcurrentHashMap<Integer, Object>();
                Map<Integer, Object> raced = smelting.putIfAbsent(item, byMeta);
                if (raced != null) {
                    byMeta = raced;
                }
            }
            byMeta.put(input.func_77960_j(), result == null ? NONE : result);
        }
        return result;
    }

    // Enchantment levels: the language files stop at enchantment.level.10, so higher levels showed the raw key.

    private static final int[] ROMAN_VALUES = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
    private static final String[] ROMAN_DIGITS = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
    private static final String LEVEL_KEY = "enchantment.level.";

    private static final String POTENCY_KEY = "potion.potency.";

    /** Also covers potion levels: potion.potency.N stops at 3 (IV), so stronger effects showed the raw key. */
    public static String enchantmentLevel(String translated) {
        if (translated == null) {
            return null;
        }
        int offset;
        String number;
        if (translated.startsWith(LEVEL_KEY)) {
            offset = 0;
            number = translated.substring(LEVEL_KEY.length());
        } else if (translated.startsWith(POTENCY_KEY)) {
            offset = 1;
            number = translated.substring(POTENCY_KEY.length());
        } else {
            return translated;
        }
        try {
            return roman(Integer.parseInt(number) + offset);
        } catch (NumberFormatException e) {
            return translated;
        }
    }

    static String roman(int level) {
        if (level <= 0 || level >= 4000) {
            return String.valueOf(level);
        }
        StringBuilder roman = new StringBuilder();
        for (int i = 0; i < ROMAN_VALUES.length; i++) {
            while (level >= ROMAN_VALUES[i]) {
                roman.append(ROMAN_DIGITS[i]);
                level -= ROMAN_VALUES[i];
            }
        }
        return roman.toString();
    }

    // The inventory's effect list names levels II to IV only; amplifier 4 and up showed no level at all.

    public static String potionLevel(String name, int amplifier) {
        return amplifier >= 4 ? name + " " + roman(amplifier + 1) : name;
    }

    // Own potion particles: in first person the swirls of your own effects spawn around the camera.

    public static void potionParticle(net.minecraft.world.World world, net.minecraft.util.EnumParticleTypes type,
            double x, double y, double z, double dx, double dy, double dz, int[] args, Object entity) {
        if (world.field_72995_K && isFirstPersonPlayer(entity)) {
            hiddenPotionParticles++;
            return;
        }
        world.func_175688_a(type, x, y, z, dx, dy, dz, args);
    }

    private static boolean isFirstPersonPlayer(Object entity) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.func_71410_x();
        return mc != null && entity == mc.field_71439_g && mc.field_71474_y.field_74320_O == 0;
    }
    // Compact chat: a repeated message takes the previous one's line id, so GuiNewChat deletes the old line itself.
    // Every other message gets its own id from a range vanilla and mods leave alone (they use 0 or small ids).

    private static final int CHAT_ID_BASE = 0x6D180000;
    private static String lastChat;
    private static int lastChatId, chatRepeats, nextChatId;
    private static net.minecraft.util.IChatComponent repeatedChat;

    public static int compactChatId(net.minecraft.util.IChatComponent message, int id) {
        repeatedChat = null;
        if (id != 0 || message == null) {
            return id;
        }
        String text = message.func_150254_d();
        if (text.equals(lastChat)) {
            chatRepeats++;
            repeatedChat = message.func_150259_f().func_150258_a(" §7(" + chatRepeats + ")");
            return lastChatId;
        }
        lastChat = text;
        chatRepeats = 1;
        lastChatId = CHAT_ID_BASE + (nextChatId++ & 0xffff);
        return lastChatId;
    }

    public static net.minecraft.util.IChatComponent compactChatMessage(net.minecraft.util.IChatComponent message) {
        net.minecraft.util.IChatComponent repeated = repeatedChat;
        repeatedChat = null;
        return repeated != null ? repeated : message;
    }

    // No potion shift: the effect list is drawn 124 px left of the inventory, so only center when that still fits.

    public static int inventoryLeft(int shiftedLeft, int screenWidth, int inventoryWidth) {
        int centered = (screenWidth - inventoryWidth) / 2;
        return centered >= 124 ? centered : shiftedLeft;
    }

    // Locale fix: String.toLowerCase() without a locale turns "I" into a dotless i on Turkish and Azerbaijani systems,
    // which breaks registry names, resource paths and enum lookups. Number and date formats keep the user's locale.

    static void fixLocale() {
        java.util.Locale original = java.util.Locale.getDefault();
        String language = original.getLanguage();
        if (!Config.LOCALE_FIX || !("tr".equals(language) || "az".equals(language))) {
            return;
        }
        java.util.Locale format = java.util.Locale.getDefault(java.util.Locale.Category.FORMAT);
        java.util.Locale display = java.util.Locale.getDefault(java.util.Locale.Category.DISPLAY);
        java.util.Locale.setDefault(java.util.Locale.ROOT);
        java.util.Locale.setDefault(java.util.Locale.Category.FORMAT, format);
        java.util.Locale.setDefault(java.util.Locale.Category.DISPLAY, display);
        NineFix.LOG.info("default locale {} lowercases with dotless i; using the root locale for case mapping", original);
    }

    // XP orb clumping (as in Clumps/Fixeroo): every second an orb absorbs the orbs around it, so mob farms do not
    // leave hundreds of entities. The total XP is unchanged; only the server side merges, clients just see orbs vanish.

    private static final double CLUMP_RADIUS = 4.0;

    /** Counted for the in-world self test. */
    static int hiddenPotionParticles, pingsDrawn;

    public static void clumpXp(net.minecraft.entity.item.EntityXPOrb orb) {
        if (orb.field_70128_L || orb.field_70170_p == null || orb.field_70170_p.field_72995_K || orb.field_70173_aa % 20 != 0) {
            return;
        }
        java.util.List<net.minecraft.entity.item.EntityXPOrb> near = orb.field_70170_p.func_72872_a(
                net.minecraft.entity.item.EntityXPOrb.class, orb.func_174813_aQ().func_72314_b(CLUMP_RADIUS, CLUMP_RADIUS, CLUMP_RADIUS));
        for (net.minecraft.entity.item.EntityXPOrb other : near) {
            if (other == orb || other.field_70128_L || other.getClass() != orb.getClass()) {
                continue;
            }
            long sum = (long) orb.field_70530_e + other.field_70530_e;
            if (sum > Integer.MAX_VALUE) {
                continue;
            }
            orb.field_70530_e = (int) sum;
            orb.field_70531_b = Math.min(orb.field_70531_b, other.field_70531_b);
            other.func_70106_y();
        }
    }

    // Ping numbers: the tab list shows the ping in milliseconds instead of the five bars; its column is made wider.

    public static int pingColumn(int vanilla) {
        return Config.PING_NUMBERS ? 26 : vanilla;
    }

    public static boolean drawPing(int width, int x, int y, net.minecraft.client.network.NetworkPlayerInfo player) {
        int ping = player.func_178853_c();
        if (!Config.PING_NUMBERS || ping < 0) {
            return false;
        }
        int color = ping < 150 ? 0x55FF55 : ping < 300 ? 0xFFFF55 : ping < 600 ? 0xFFAA00 : 0xFF5555;
        String text = String.valueOf(Math.min(ping, 9999));
        net.minecraft.client.gui.FontRenderer font = net.minecraft.client.Minecraft.func_71410_x().field_71466_p;
        font.func_175063_a(text, x + width - 1 - font.func_78256_a(text), y, color);
        pingsDrawn++;
        return true;
    }

    // Fast language switching: picking a language reloaded every resource (textures, models, sounds), which takes
    // seconds with mods. Only the language files change, so only the language manager reloads.

    // Mods can also add strings from their own full-reload listeners (OptiFine does, for every "of.*" key): OptiFine
    // is asked to reload its strings, and any other key that the language reload dropped is put back.

    public static void reloadLanguage(Object minecraft) {
        try {
            Class<?> mc = minecraft.getClass();
            Object languages = mc.getMethod("func_135016_M").invoke(minecraft);
            Object resources = mc.getMethod("func_110442_L").invoke(minecraft);
            java.util.Map<String, String> strings = localeStrings();
            java.util.Map<String, String> before = new java.util.HashMap<String, String>(strings);
            languages.getClass().getMethod("func_110549_a", Class.forName("net.minecraft.client.resources.IResourceManager"))
                    .invoke(languages, resources);
            try {
                Class.forName("net.optifine.Lang", false, Hooks.class.getClassLoader()).getMethod("resourcesReloaded").invoke(null);
            } catch (ClassNotFoundException e) {
                // no OptiFine
            }
            for (java.util.Map.Entry<String, String> entry : before.entrySet()) {
                if (!strings.containsKey(entry.getKey())) {
                    strings.put(entry.getKey(), entry.getValue());
                }
            }
        } catch (ReflectiveOperationException e) {
            NineFix.LOG.warn("fast language reload failed, reloading all resources", e);
            try {
                minecraft.getClass().getMethod("func_110436_a").invoke(minecraft);
            } catch (ReflectiveOperationException e2) {
                throw new RuntimeException(e2);
            }
        }
    }

    @SuppressWarnings("unchecked")
    static java.util.Map<String, String> localeStrings() throws ReflectiveOperationException {
        java.lang.reflect.Field locale = Class.forName("net.minecraft.client.resources.I18n").getDeclaredField("field_135054_a");
        locale.setAccessible(true);
        Object current = locale.get(null);
        java.lang.reflect.Field strings = current.getClass().getDeclaredField("field_135032_a");
        strings.setAccessible(true);
        return (java.util.Map<String, String>) strings.get(current);
    }

    // Smooth scrolling for GuiSlot lists (servers, worlds, resource packs, languages...): the mouse wheel sets a
    // target and each frame moves part of the way there. Dragging or clamping cancels the animation.

    private static final class Scroll {
        float target, shown;
        long lastFrame;
        boolean active;
    }

    private static final java.util.Map<Object, Scroll> SCROLLS = new java.util.WeakHashMap<Object, Scroll>();

    public static float scrollWheel(Object slot, float wanted, float current) {
        Scroll s = SCROLLS.get(slot);
        if (s == null) {
            s = new Scroll();
            SCROLLS.put(slot, s);
        }
        s.target = (s.active ? s.target : current) + (wanted - current);
        s.shown = current;
        if (!s.active) {
            s.active = true;
            s.lastFrame = System.nanoTime();
        }
        return current;
    }

    public static float scrollFrame(Object slot, float amount) {
        Scroll s = SCROLLS.get(slot);
        if (s == null || !s.active) {
            return amount;
        }
        if (amount != s.shown) {
            s.active = false;
            return amount;
        }
        long now = System.nanoTime();
        float seconds = Math.min(0.1F, (now - s.lastFrame) / 1.0E9F);
        s.lastFrame = now;
        float step = (s.target - s.shown) * (1.0F - (float) Math.exp(-seconds * 18.0F));
        s.shown = Math.abs(s.target - s.shown - step) < 0.5F ? s.target : s.shown + step;
        if (s.shown == s.target) {
            s.active = false;
        }
        return s.shown;
    }
}
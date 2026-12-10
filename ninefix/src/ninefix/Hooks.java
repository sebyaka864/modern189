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

    public static String enchantmentLevel(String translated) {
        if (translated == null || !translated.startsWith(LEVEL_KEY)) {
            return translated;
        }
        int level;
        try {
            level = Integer.parseInt(translated.substring(LEVEL_KEY.length()));
        } catch (NumberFormatException e) {
            return translated;
        }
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
}
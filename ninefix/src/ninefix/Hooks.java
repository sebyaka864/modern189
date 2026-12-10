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
}

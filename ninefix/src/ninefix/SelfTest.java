package ninefix;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;

/** With -Dninefix.selftest=true: every cached answer must equal the vanilla answer, for every recipe. */
final class SelfTest {
    private SelfTest() {}

    static void run() {
        try {
            furnace();
            crafting();
            enchantmentLevels();
            entityNaN();
        } catch (Throwable t) {
            System.out.println("[ninefix] RESULT selftest FAIL " + t);
            t.printStackTrace();
        } finally {
            Hooks.enabled = true;
        }
    }

    private static void furnace() {
        FurnaceRecipes recipes = FurnaceRecipes.func_77602_a();
        List<ItemStack> inputs = new ArrayList<ItemStack>(recipes.func_77599_b().keySet());
        int bad = 0;
        for (ItemStack input : inputs) {
            Hooks.enabled = false;
            ItemStack vanilla = recipes.func_151395_a(input);
            Hooks.enabled = true;
            if (recipes.func_151395_a(input) != vanilla || recipes.func_151395_a(input) != vanilla) {
                bad++;
            }
        }
        ItemStack last = inputs.get(inputs.size() - 1);
        long off = time(recipes, last, false), on = time(recipes, last, true);
        System.out.println("[ninefix] RESULT furnace-cache " + (bad == 0 ? "PASS" : "FAIL") + " " + inputs.size()
                + " recipes, " + bad + " different; lookup " + off + " ns -> " + on + " ns");
    }

    private static long time(FurnaceRecipes recipes, ItemStack input, boolean cache) {
        Hooks.enabled = cache;
        recipes.func_151395_a(input);
        long start = System.nanoTime();
        for (int i = 0; i < 20000; i++) {
            recipes.func_151395_a(input);
        }
        return (System.nanoTime() - start) / 20000;
    }

    private static void crafting() throws ReflectiveOperationException {
        CraftingManager manager = CraftingManager.func_77594_a();
        Field grid = field(InventoryCrafting.class, "field_70466_a");
        Field width = field(ShapedRecipes.class, "field_77576_b");
        Field height = field(ShapedRecipes.class, "field_77577_c");
        Field items = field(ShapedRecipes.class, "field_77574_d");
        int checked = 0, bad = 0;
        InventoryCrafting lastInv = null;
        for (IRecipe recipe : new ArrayList<IRecipe>(manager.func_77592_b())) {
            if (!(recipe instanceof ShapedRecipes)) {
                continue;
            }
            InventoryCrafting inv = new InventoryCrafting(null, 3, 3);
            ItemStack[] cells = (ItemStack[]) grid.get(inv);
            ItemStack[] pattern = (ItemStack[]) items.get(recipe);
            int w = width.getInt(recipe), h = height.getInt(recipe);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    cells[x + y * 3] = pattern[x + y * w];
                }
            }
            Hooks.enabled = false;
            ItemStack vanilla = manager.func_82787_a(inv, null);
            Hooks.enabled = true;
            ItemStack first = manager.func_82787_a(inv, null), second = manager.func_82787_a(inv, null);
            if (!ItemStack.func_77989_b(vanilla, first) || !ItemStack.func_77989_b(vanilla, second)) {
                bad++;
            }
            checked++;
            lastInv = inv;
        }
        long off = time(manager, lastInv, false), on = time(manager, lastInv, true);
        System.out.println("[ninefix] RESULT crafting-cache " + (bad == 0 && checked > 0 ? "PASS" : "FAIL") + " "
                + checked + " shaped recipes, " + bad + " different; lookup " + off + " ns -> " + on + " ns");
    }

    private static long time(CraftingManager manager, InventoryCrafting inv, boolean cache) {
        Hooks.enabled = cache;
        manager.func_82787_a(inv, null);
        long start = System.nanoTime();
        for (int i = 0; i < 5000; i++) {
            manager.func_82787_a(inv, null);
        }
        return (System.nanoTime() - start) / 5000;
    }

    private static void enchantmentLevels() {
        net.minecraft.enchantment.Enchantment sharpness = net.minecraft.enchantment.Enchantment.func_180305_b("sharpness");
        String five = sharpness.func_77316_c(5), fifteen = sharpness.func_77316_c(15);
        boolean ok = !Config.ENCHANTMENT_LEVELS || five.endsWith(" V") && fifteen.endsWith(" XV");
        System.out.println("[ninefix] RESULT enchantment-levels " + (ok ? "PASS" : "FAIL") + " \"" + five + "\", \"" + fifteen + "\"");
    }

    private static void entityNaN() throws ReflectiveOperationException {
        if (!Config.ENTITY_NAN) {
            return;
        }
        Class<?> world = Class.forName("net.minecraft.world.World");
        Object pig = Class.forName("net.minecraft.entity.passive.EntityPig").getConstructor(world).newInstance(new Object[] {null});
        Class<?> living = Class.forName("net.minecraft.entity.EntityLivingBase");
        Class<?> source = Class.forName("net.minecraft.util.DamageSource");
        float before = (Float) living.getMethod("func_110143_aJ").invoke(pig);
        living.getMethod("func_70606_j", float.class).invoke(pig, Float.NaN);
        boolean hurt = (Boolean) living.getMethod("func_70097_a", source, float.class)
                .invoke(pig, source.getField("field_76377_j").get(null), Float.NaN);
        float after = (Float) living.getMethod("func_110143_aJ").invoke(pig);
        boolean ok = !hurt && after == before && !Float.isNaN(after);
        System.out.println("[ninefix] RESULT entity-nan " + (ok ? "PASS" : "FAIL") + " health " + before + " -> " + after);
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}

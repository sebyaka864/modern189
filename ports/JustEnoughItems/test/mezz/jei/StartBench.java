package mezz.jei;

import java.util.List;

import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.config.Config;
import mezz.jei.util.ItemStackElement;
import mezz.jei.util.StackHelper;
import net.minecraft.item.ItemStack;

/** Times JEI's start and search, and prints what it found: run with the classes of two versions, the sums must agree. */
public final class StartBench {
    private StartBench() {
    }

    public static void main(String[] args) throws Exception {
        JeiGame.start(Integer.parseInt(args[0]));
        long[] best = new long[5];
        long sum = 0;
        for (int run = 0; run < 4; run++) {
            long[] time = new long[6];
            time[0] = System.nanoTime();
            ItemRegistry items = JeiGame.items();
            time[1] = System.nanoTime();
            RecipeRegistry recipes = JeiGame.recipes(items);
            time[2] = System.nanoTime();
            Config.setFilterText("");
            ItemFilter filter = new ItemFilter(items);
            time[3] = System.nanoTime();
            Internal.getStackHelper().disableUidCache();
            Config.setFilterText("t");
            filter.getItemList();
            time[4] = System.nanoTime();
            for (String text : new String[] {"th", "thi", "thing.1", "kind 3", "@mod7", "$ore4", "%misc"}) {
                Config.setFilterText(text);
                sum = sum * 31 + sum(filter.getItemList());
            }
            time[5] = System.nanoTime();
            for (int i = 0; i < 5; i++) {
                // The first run is what a player waits for, without a warm compiler.
                if (run == 0) {
                    best[i] = time[i + 1] - time[i];
                }
            }
            if (run == 0) {
                sum = sum * 31 + sum(items, recipes);
            }
        }
        System.out.printf("BENCH items %d recipes %d filter %d first-search %d searches %d us, sum %x%n",
                best[0] / 1000, best[1] / 1000, best[2] / 1000, best[3] / 1000, best[4] / 1000, sum);
        System.exit(0);
    }

    private static long sum(List<ItemStackElement> found) {
        long sum = found.size();
        for (ItemStackElement element : found) {
            sum = sum * 31 + Internal.getStackHelper().getUniqueIdentifierForStack(element.getItemStack(), StackHelper.UidMode.FULL).hashCode();
        }
        return sum;
    }

    private static long sum(ItemRegistry items, RecipeRegistry recipes) {
        long sum = 0;
        for (ItemStack stack : items.getItemList()) {
            sum = sum * 31 + Internal.getStackHelper().getUniqueIdentifierForStack(stack, StackHelper.UidMode.FULL).hashCode();
            for (IRecipeCategory category : recipes.getRecipeCategoriesWithInput(stack)) {
                sum = sum * 31 + category.getUid().hashCode() + recipes.getRecipesWithInput(category, stack).size();
            }
            for (IRecipeCategory category : recipes.getRecipeCategoriesWithOutput(stack)) {
                sum = sum * 31 + category.getUid().hashCode() + recipes.getRecipesWithOutput(category, stack).size();
            }
        }
        return sum;
    }
}

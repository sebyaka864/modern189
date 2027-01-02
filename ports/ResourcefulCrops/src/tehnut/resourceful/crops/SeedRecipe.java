package tehnut.resourceful.crops;

import java.util.Collections;
import java.util.List;

import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.ShapedOreRecipe;

/** Forge's shaped recipe, which also takes lists of items and tells one seed's items from another's. */
public class SeedRecipe extends ShapedOreRecipe {
    /** @param keys a letter, then what it stands for: an ItemStack or a list of them */
    SeedRecipe(ItemStack output, String[] rows, Object... keys) {
        super(output, "x", 'x', Items.stick); // Forge's constructor takes no lists; its ingredients are replaced below
        width = rows[0].length();
        height = rows.length;
        input = new Object[width * height];
        String cells = String.join("", rows);
        for (int i = 0; i < input.length; i++) {
            for (int key = 0; key < keys.length; key += 2) {
                if (cells.charAt(i) == (Character) keys[key]) {
                    input[i] = keys[key + 1];
                }
            }
        }
    }

    @Override
    protected boolean checkMatch(InventoryCrafting grid, int startX, int startY, boolean mirror) {
        if (!super.checkMatch(grid, startX, startY, mirror)) {
            return false;
        }
        for (int i = 0; i < input.length; i++) {
            int x = i % width;
            ItemStack there = grid.getStackInRowAndColumn(startX + (mirror ? width - 1 - x : x), startY + i / width);
            if (there != null && there.getItem() instanceof ItemResourceful && !accepts(input[i], ItemResourceful.key(there))) {
                return false;
            }
        }
        return true;
    }

    private static boolean accepts(Object ingredient, String key) {
        for (Object stack : ingredient instanceof List ? (List<?>) ingredient : Collections.singletonList(ingredient)) {
            if (key != null && key.equals(ItemResourceful.key((ItemStack) stack))) {
                return true;
            }
        }
        return false;
    }
}

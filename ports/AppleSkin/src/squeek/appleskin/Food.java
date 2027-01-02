package squeek.appleskin;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.util.FoodStats;

/** What a food gives. */
final class Food {
    /** Above this, FoodStats takes a point of saturation or hunger. */
    static final float MAX_EXHAUSTION = 4;

    final int hunger;
    final float saturation;

    private Food(ItemStack stack) {
        ItemFood item = (ItemFood) stack.getItem();
        hunger = item.getHealAmount(stack);
        saturation = hunger * item.getSaturationModifier(stack) * 2;
    }

    static Food of(ItemStack stack) {
        return stack != null && stack.getItem() instanceof ItemFood ? new Food(stack) : null;
    }

    static boolean canEat(EntityPlayer player, ItemStack stack) {
        return player.canEat(((ItemFood) stack.getItem()).alwaysEdible);
    }

    int hungerAfter(FoodStats stats) {
        return Math.min(20, stats.getFoodLevel() + hunger);
    }

    float saturationAfter(FoodStats stats) {
        return Math.min(hungerAfter(stats), stats.getSaturationLevel() + saturation);
    }

    /** The column in icons.png for a shank `part` full: 0 to 3, and -1 for none. */
    static int quarter(float part) {
        return part >= 1 ? 3 : part > 0.5f ? 2 : part > 0.25f ? 1 : part > 0 ? 0 : -1;
    }
}

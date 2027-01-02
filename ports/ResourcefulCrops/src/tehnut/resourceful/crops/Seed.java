package tehnut.resourceful.crops;

import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import org.apache.commons.lang3.text.WordUtils;

/** One kind of crop, as read from its file (see {@link Seeds}). */
public final class Seed {
    public static final int WHITE = 0xFFFFFF;

    /** What worlds and items keep: "resourcefulcrops:coal". */
    public final String key;
    public final String name;
    public final int tier;
    public final int craftAmount;
    public final boolean canFertilize;
    /** False when the file names a colour; otherwise it is taken from the material's picture. */
    public final boolean generateColor;
    public int color;
    /** What the seed is crafted from; the ore dictionary's own list when the file names an ore. */
    public final List<ItemStack> inputs;
    public final List<Output> outputs;
    public final int minLight;
    public final int maxLight;
    /** The block needed under the soil, or null. */
    public final IBlockState requiredState;
    public final String langKey;

    Seed(String key, String name, int tier, int craftAmount, boolean canFertilize, Integer color, List<ItemStack> inputs,
            List<Output> outputs, int minLight, int maxLight, IBlockState requiredState, String langKey) {
        this.key = key;
        this.name = name;
        this.tier = tier;
        this.craftAmount = craftAmount;
        this.canFertilize = canFertilize;
        this.generateColor = color == null;
        this.color = color == null ? WHITE : color;
        this.inputs = inputs;
        this.outputs = outputs;
        this.minLight = minLight;
        this.maxLight = maxLight;
        this.requiredState = requiredState;
        this.langKey = langKey;
    }

    public String displayName() {
        String translation = "seed." + key.replace(':', '.') + ".name";
        return StatCollector.canTranslate(translation) ? StatCollector.translateToLocal(translation)
                : WordUtils.capitalizeFully(name.replace('_', ' ').replace('-', ' '));
    }

    public static final class Output {
        public final ItemStack item;
        /** Null: the shape from the config. */
        public final String[] shape;

        Output(ItemStack item, String[] shape) {
            this.item = item;
            this.shape = shape;
        }
    }
}

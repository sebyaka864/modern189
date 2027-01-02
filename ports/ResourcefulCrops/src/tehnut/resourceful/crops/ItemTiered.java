package tehnut.resourceful.crops;

import java.util.List;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Gaianite essences and the stones of creation: five of each, the last one shines. */
public class ItemTiered extends Item {
    private static final EnumRarity[] RARITY = {EnumRarity.COMMON, EnumRarity.COMMON, EnumRarity.UNCOMMON, EnumRarity.RARE, EnumRarity.EPIC};

    private final String[] names;
    /** Stones stay in the crafting grid. */
    private final boolean tool;

    ItemTiered(String base, boolean tool, String... names) {
        this.names = names;
        this.tool = tool;
        setUnlocalizedName(ResourcefulCrops.MODID + "." + base);
        setCreativeTab(ResourcefulCrops.TAB);
        setHasSubtypes(true);
        setMaxStackSize(tool ? 1 : 64);
    }

    private static int tier(ItemStack stack) {
        return Math.max(0, Math.min(stack.getItemDamage(), 4));
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        return getUnlocalizedName() + names[tier(stack)];
    }

    @Override
    public EnumRarity getRarity(ItemStack stack) {
        return RARITY[tier(stack)];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean hasEffect(ItemStack stack) {
        return tier(stack) == 4;
    }

    @Override
    public boolean hasContainerItem(ItemStack stack) {
        return tool;
    }

    @Override
    public ItemStack getContainerItem(ItemStack stack) {
        return tool ? stack.copy() : null;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubItems(Item item, CreativeTabs tab, List<ItemStack> items) {
        for (int i = 0; i < names.length; i++) {
            items.add(new ItemStack(item, 1, i));
        }
    }
}

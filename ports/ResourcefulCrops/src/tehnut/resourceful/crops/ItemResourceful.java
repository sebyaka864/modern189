package tehnut.resourceful.crops;

import java.util.List;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** The item of a seed: the seed itself, a pouch of nine, or the shards it grows. */
public class ItemResourceful extends Item {
    private final String base;
    /** How far from the clicked block it plants: 0 for a seed, 1 for a pouch, -1 for shards, which do not grow. */
    private final int reach;

    ItemResourceful(String base, int reach) {
        this.base = base;
        this.reach = reach;
        setUnlocalizedName(ResourcefulCrops.MODID + "." + base);
        setCreativeTab(ResourcefulCrops.TAB);
    }

    public ItemStack stack(String key, int amount) {
        ItemStack stack = new ItemStack(this, amount);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("seed", key);
        stack.setTagCompound(tag);
        return stack;
    }

    static String key(ItemStack stack) {
        return stack.hasTagCompound() ? stack.getTagCompound().getString("seed") : null;
    }

    static Seed seed(ItemStack stack) {
        return Seeds.get(key(stack));
    }

    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, BlockPos pos, EnumFacing side, float hitX, float hitY, float hitZ) {
        Seed seed = seed(stack);
        if (seed == null || side != EnumFacing.UP || reach < 0) {
            return false;
        }
        boolean planted = false;
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                BlockPos soil = pos.add(x, 0, z);
                BlockPos place = soil.up();
                if (world.isAirBlock(place) && player.canPlayerEdit(place, side, stack)
                        && world.getBlockState(soil).getBlock().canSustainPlant(world, soil, EnumFacing.UP, ResourcefulCrops.crop)
                        && world.setBlockState(place, ResourcefulCrops.crop.getDefaultState())) {
                    TileEntity tile = world.getTileEntity(place);
                    if (tile instanceof TileSeedContainer) {
                        ((TileSeedContainer) tile).seedKey = seed.key;
                        tile.markDirty();
                    }
                    planted = true;
                }
            }
        }
        if (planted) {
            stack.stackSize--;
        }
        return planted;
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        Seed seed = seed(stack);
        String format = seed != null && seed.langKey != null ? seed.langKey : getUnlocalizedName() + ".name";
        return StatCollector.translateToLocalFormatted(format, seed == null ? "?" : seed.displayName());
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> tooltip, boolean advanced) {
        Seed seed = seed(stack);
        if (seed == null) {
            tooltip.add(EnumChatFormatting.RED + StatCollector.translateToLocal("info.resourcefulcrops.invalid"));
            return;
        }
        tooltip.add(StatCollector.translateToLocalFormatted("info.resourcefulcrops.tier", seed.tier + 1));
        if (reach >= 0) {
            if (seed.minLight != 7 || seed.maxLight != 15) {
                tooltip.add(StatCollector.translateToLocalFormatted("info.resourcefulcrops.light", seed.minLight, seed.maxLight));
            }
            if (seed.requiredState != null) {
                tooltip.add(StatCollector.translateToLocalFormatted("info.resourcefulcrops.below", seed.requiredState.getBlock().getLocalizedName()));
            }
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getColorFromItemStack(ItemStack stack, int layer) {
        // Only the top layer of the pouch takes the seed's colour.
        Seed seed = layer == (reach == 1 ? 1 : 0) ? seed(stack) : null;
        return seed == null ? Seed.WHITE : seed.color;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubItems(Item item, CreativeTabs tab, List<ItemStack> items) {
        for (Seed seed : Seeds.all()) {
            items.add(stack(seed.key, 1));
        }
    }
}

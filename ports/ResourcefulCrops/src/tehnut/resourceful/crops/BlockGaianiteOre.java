package tehnut.resourceful.crops;

import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockState;
import net.minecraft.block.state.IBlockState;
import net.minecraft.block.state.pattern.BlockHelper;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemMultiTexture;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.feature.WorldGenMinable;
import net.minecraftforge.fml.common.IWorldGenerator;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class BlockGaianiteOre extends Block implements IWorldGenerator {
    public static final PropertyBool NETHER = PropertyBool.create("nether");

    private final WorldGenMinable overworldVein;
    private final WorldGenMinable netherVein;

    BlockGaianiteOre() {
        super(Material.rock);
        setUnlocalizedName(ResourcefulCrops.MODID + ".ore");
        setCreativeTab(ResourcefulCrops.TAB);
        setStepSound(soundTypePiston);
        setHardness(4);
        setHarvestLevel("pickaxe", 3);
        setDefaultState(getDefaultState().withProperty(NETHER, false));
        overworldVein = new WorldGenMinable(getDefaultState(), 4);
        netherVein = new WorldGenMinable(getDefaultState().withProperty(NETHER, true), 4, BlockHelper.forBlock(Blocks.netherrack));
    }

    /** Ten veins below y 16, or five in the Nether, which ends at y 128. */
    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world, IChunkProvider generator, IChunkProvider provider) {
        boolean nether = world.provider.getDimensionId() == -1;
        if (!CropsConfig.worldGeneration || !nether && !world.provider.isSurfaceWorld()) {
            return;
        }
        for (int i = nether ? 5 : 10; i > 0; i--) {
            BlockPos pos = new BlockPos(chunkX * 16 + random.nextInt(16), random.nextInt(nether ? 128 : 16), chunkZ * 16 + random.nextInt(16));
            (nether ? netherVein : overworldVein).generate(world, random, pos);
        }
    }

    @Override
    protected BlockState createBlockState() {
        return new BlockState(this, NETHER);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(NETHER, meta == 1);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(NETHER) ? 1 : 0;
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return ResourcefulCrops.essence;
    }

    @Override
    public int quantityDroppedWithBonus(int fortune, Random random) {
        return 1 + (fortune > 0 ? random.nextInt(fortune + 1) : 0);
    }

    @Override
    public ItemStack getPickBlock(MovingObjectPosition target, World world, BlockPos pos, EntityPlayer player) {
        return new ItemStack(this, 1, getMetaFromState(world.getBlockState(pos)));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubBlocks(Item item, CreativeTabs tab, List<ItemStack> items) {
        items.add(new ItemStack(item, 1, 0));
        items.add(new ItemStack(item, 1, 1));
    }

    public static class ItemOre extends ItemMultiTexture {
        public ItemOre(Block block) {
            super(block, block, new String[] {"false", "true"});
        }
    }
}

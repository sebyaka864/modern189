package tehnut.resourceful.crops;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.block.BlockCrops;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.EnumPlantType;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class BlockResourcefulCrop extends BlockCrops {
    /** Vanilla's best odds for one random tick: 1 in (int) (25 / 10) + 1, with wet soil all around. */
    private static final float BEST_ODDS = 1 / 3F;

    private static String keyAt(IBlockAccess world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof TileSeedContainer ? ((TileSeedContainer) tile).seedKey : null;
    }

    static Seed seedAt(IBlockAccess world, BlockPos pos) {
        return Seeds.get(keyAt(world, pos));
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        checkAndDropBlock(world, pos, state);
        int age = state.getValue(AGE);
        // Vanilla looks at 20 blocks first and rolls after; most rolls fail whatever those blocks are.
        float roll = rand.nextFloat();
        if (age < 7 && roll < BEST_ODDS && world.getBlockState(pos) == state && conditionsMet(world, pos)
                && roll * ((int) (25 / getGrowthChance(this, world, pos)) + 1) < 1) {
            world.setBlockState(pos, state.withProperty(AGE, age + 1), 2);
        }
    }

    static boolean conditionsMet(World world, BlockPos pos) {
        Seed seed = seedAt(world, pos);
        if (seed == null || seed.requiredState != null && world.getBlockState(pos.down(2)) != seed.requiredState) {
            return false;
        }
        int light = world.getLightFromNeighbors(pos.up());
        return light >= seed.minLight && light <= seed.maxLight;
    }

    /** Light decides only whether it grows: vanilla's rule would break the crops made for the dark. */
    @Override
    public boolean canBlockStay(World world, BlockPos pos, IBlockState state) {
        return world.getBlockState(pos.down()).getBlock().canSustainPlant(world, pos.down(), EnumFacing.UP, this);
    }

    @Override
    public EnumPlantType getPlantType(IBlockAccess world, BlockPos pos) {
        return EnumPlantType.Crop;
    }

    /** False keeps the bone meal in the player's hand. */
    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        Seed seed = seedAt(world, pos);
        return seed != null && seed.canFertilize && super.canGrow(world, pos, state, isClient);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumFacing side, float hitX, float hitY, float hitZ) {
        String key = keyAt(world, pos);
        if (!CropsConfig.rightClickHarvest || state.getValue(AGE) < 7 || key == null || !player.canPlayerEdit(pos, side, player.getHeldItem())) {
            return false;
        }
        if (!world.isRemote) {
            world.setBlockState(pos, state.withProperty(AGE, 0), 2);
            spawnAsEntity(world, pos, ResourcefulCrops.shard.stack(key, 1));
        }
        return true;
    }

    /** A seed whose file is gone still drops as itself, so nothing is lost if the file comes back. */
    @Override
    public List<ItemStack> getDrops(IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        List<ItemStack> drops = new ArrayList<>();
        String key = keyAt(world, pos);
        if (key != null) {
            drops.add(ResourcefulCrops.seed.stack(key, 1));
            if (state.getValue(AGE) == 7) {
                drops.add(ResourcefulCrops.shard.stack(key, 1));
            }
        }
        return drops;
    }

    /** The drops need the tile entity, so a harvested block goes only after them. */
    @Override
    public boolean removedByPlayer(World world, BlockPos pos, EntityPlayer player, boolean willHarvest) {
        return willHarvest || super.removedByPlayer(world, pos, player, false);
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, TileEntity tile) {
        super.harvestBlock(world, player, pos, state, tile);
        world.setBlockToAir(pos);
    }

    @Override
    public ItemStack getPickBlock(MovingObjectPosition target, World world, BlockPos pos, EntityPlayer player) {
        String key = keyAt(world, pos);
        return key == null ? null : ResourcefulCrops.seed.stack(key, 1);
    }

    @Override
    protected Item getSeed() {
        return ResourcefulCrops.seed;
    }

    @Override
    protected Item getCrop() {
        return ResourcefulCrops.shard;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileSeedContainer();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int colorMultiplier(IBlockAccess world, BlockPos pos, int pass) {
        Seed seed = seedAt(world, pos);
        return seed == null ? Seed.WHITE : seed.color;
    }
}

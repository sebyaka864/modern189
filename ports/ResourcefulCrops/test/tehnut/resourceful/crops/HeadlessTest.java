package tehnut.resourceful.crops;

import java.io.File;

import modern189.ports.Headless;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/** The same checks with the game's classes only, in a world of empty chunks: no window, a few seconds. */
public final class HeadlessTest {
    private HeadlessTest() {
    }

    public static void main(String[] args) throws Exception {
        File folder = Headless.start();

        // What preInit does, without a loader that knows whose the blocks and items are.
        block("crop", ResourcefulCrops.crop = new BlockResourcefulCrop());
        block("ore", ResourcefulCrops.ore = new BlockGaianiteOre());
        item("ore", new BlockGaianiteOre.ItemOre(ResourcefulCrops.ore));
        item("seed", ResourcefulCrops.seed = new ItemResourceful("seed", 0));
        item("pouch", ResourcefulCrops.pouch = new ItemResourceful("pouch", 1));
        item("shard", ResourcefulCrops.shard = new ItemResourceful("shard", -1));
        item("essence", ResourcefulCrops.essence = new ItemTiered("essence", false, "", ".mundane", ".magical", ".infused", ".arcane"));
        item("earth_stone", ResourcefulCrops.stone = new ItemTiered("stone", true, ".mundane", ".magical", ".infused", ".arcane", ".true"));
        TileEntity.addMapping(TileSeedContainer.class, "resourcefulcrops:seed_container");
        File seeds = new File(folder, "seeds");
        seeds.mkdirs();
        CropsChecks.writeSeeds(seeds);
        Seeds.load(seeds);
        ResourcefulCrops.registerRecipes();

        World world = Headless.world();
        CropsChecks.all(world, Headless.player(world));
        System.out.println(CropsChecks.failed == 0 ? "RESULT crops PASS" : "RESULT crops FAIL");
        System.exit(CropsChecks.failed == 0 ? 0 : 1);
    }

    private static int id = 3000;

    private static void block(String name, Block block) {
        Block.blockRegistry.register(id++, new ResourceLocation(ResourcefulCrops.MODID, name), block);
    }

    private static void item(String name, Item item) {
        Item.itemRegistry.register(name.equals("ore") ? Block.getIdFromBlock(ResourcefulCrops.ore) : 2000 + id++, new ResourceLocation(ResourcefulCrops.MODID, name), item);
    }
}

package tehnut.resourceful.crops;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.RecipeSorter;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = ResourcefulCrops.MODID, name = "Resourceful Crops", useMetadata = true, acceptedMinecraftVersions = "[1.8.9]")
public class ResourcefulCrops {
    public static final String MODID = "resourcefulcrops";
    static final Logger LOG = LogManager.getLogger("Resourceful Crops");

    static final CreativeTabs TAB = new CreativeTabs(MODID) {
        @Override
        @SideOnly(Side.CLIENT)
        public Item getTabIconItem() {
            return essence;
        }

        @Override
        @SideOnly(Side.CLIENT)
        public int getIconItemDamage() {
            return 4;
        }
    };

    public static BlockResourcefulCrop crop;
    public static BlockGaianiteOre ore;
    public static ItemResourceful seed;
    public static ItemResourceful pouch;
    public static ItemResourceful shard;
    public static ItemTiered essence;
    public static ItemTiered stone;

    @SidedProxy(clientSide = "tehnut.resourceful.crops.ClientProxy", serverSide = "tehnut.resourceful.crops.ResourcefulCrops$Proxy")
    public static Proxy proxy;

    private File seedFolder;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        seedFolder = new File(event.getModConfigurationDirectory(), MODID + "/seeds");
        crop = (BlockResourcefulCrop) GameRegistry.registerBlock(new BlockResourcefulCrop(), null, "crop");
        ore = (BlockGaianiteOre) GameRegistry.registerBlock(new BlockGaianiteOre(), BlockGaianiteOre.ItemOre.class, "ore");
        GameRegistry.registerTileEntity(TileSeedContainer.class, MODID + ":seed_container");
        GameRegistry.registerItem(seed = new ItemResourceful("seed", 0), "seed");
        GameRegistry.registerItem(pouch = new ItemResourceful("pouch", 1), "pouch");
        GameRegistry.registerItem(shard = new ItemResourceful("shard", -1), "shard");
        GameRegistry.registerItem(essence = new ItemTiered("essence", false, "", ".mundane", ".magical", ".infused", ".arcane"), "essence");
        GameRegistry.registerItem(stone = new ItemTiered("stone", true, ".mundane", ".magical", ".infused", ".arcane", ".true"), "earth_stone");
        GameRegistry.registerWorldGenerator(ore, 1);
        RecipeSorter.register(MODID + ":shaped", SeedRecipe.class, RecipeSorter.Category.SHAPED, "after:forge:shapedore before:minecraft:shapeless");
        proxy.registerModels();
    }

    /** Last, because a seed can be for any mod's item. */
    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        Seeds.load(seedFolder);
        registerRecipes();
        proxy.seedsLoaded();
    }

    static void registerRecipes() {
        GameRegistry.addSmelting(new ItemStack(ore, 1, OreDictionary.WILDCARD_VALUE), new ItemStack(essence), 0.5F);
        String[] ring = {"OOO", "OXO", "OOO"};
        add(new ItemStack(stone), ring, 'O', new ItemStack(essence), 'X', OreDictionary.getOres("gemDiamond"));
        String[] cross = {" E ", "ESE", " E "};
        for (int i = 1; i <= 4; i++) {
            add(new ItemStack(essence, 1, i), cross, 'E', new ItemStack(essence, 1, i - 1), 'S', new ItemStack(stone, 1, i - 1));
            add(new ItemStack(essence, 1, i), cross, 'E', new ItemStack(essence, 1, i - 1), 'S', new ItemStack(stone, 1, 4));
            List<ItemStack> shards = new ArrayList<>();
            for (Seed kind : Seeds.all()) {
                if (kind.tier == i - 1) {
                    shards.add(shard.stack(kind.key, 1));
                }
            }
            if (!shards.isEmpty()) {
                add(new ItemStack(stone, 1, i), ring, 'O', shards, 'X', new ItemStack(stone, 1, i - 1));
            }
        }
        for (Seed kind : Seeds.all()) {
            if (CropsConfig.seedCrafting) {
                add(seed.stack(kind.key, kind.craftAmount), new String[] {"MEM", "ESE", "MEM"},
                        'M', kind.inputs, 'E', new ItemStack(essence, 1, kind.tier + 1), 'S', new ItemStack(Items.wheat_seeds));
            }
            if (CropsConfig.pouchCrafting) {
                add(pouch.stack(kind.key, 1), CropsConfig.Shape.THREE_BY_THREE.rows, 'S', seed.stack(kind.key, 1));
            }
            // Always there, so that turning pouches off leaves nobody with pouches they cannot open.
            add(seed.stack(kind.key, 9), new String[] {"P"}, 'P', pouch.stack(kind.key, 1));
            if (CropsConfig.shardCrafting) {
                for (Seed.Output output : kind.outputs) {
                    add(output.item, output.shape == null ? CropsConfig.defaultShape.rows : output.shape, 'S', shard.stack(kind.key, 1));
                }
            }
        }
    }

    private static void add(ItemStack output, String[] rows, Object... keys) {
        GameRegistry.addRecipe(new SeedRecipe(output, rows, keys));
    }

    /** What a dedicated server does about models and colours: nothing. */
    public static class Proxy {
        void registerModels() {
        }

        void seedsLoaded() {
        }
    }
}

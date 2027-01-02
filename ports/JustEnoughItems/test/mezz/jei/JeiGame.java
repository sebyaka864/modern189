package mezz.jei;

import java.util.List;

import mezz.jei.plugins.vanilla.VanillaPlugin;
import mezz.jei.util.ModRegistry;
import modern189.ports.Headless;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemModelMesher;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.Locale;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;

/** As much of a client as JEI's start needs, and the items and recipes of a made up big modpack. */
final class JeiGame {
    static IBakedModel model;

    private JeiGame() {
    }

    static void start(int modItems) throws Exception {
        Headless.start();
        Minecraft minecraft = Headless.allocate(Minecraft.class);
        Headless.set(Minecraft.class, null, "theMinecraft", minecraft);
        Headless.set(I18n.class, null, "i18nLocale", new Locale());
        model = new SimpleBakedModel(new java.util.ArrayList<BakedQuad>(), noFaces(), true, false, null, ItemCameraTransforms.DEFAULT);
        RenderItem renderItem = Headless.allocate(RenderItem.class);
        Headless.set(RenderItem.class, renderItem, "itemModelMesher", new ItemModelMesher(new ModelManager(new TextureMap("textures"))) {
            @Override
            public IBakedModel getItemModel(ItemStack stack) {
                return model;
            }
        });
        Headless.set(Minecraft.class, minecraft, "renderItem", renderItem);

        for (int i = 0; i < modItems; i++) {
            Item item = new PackItem(1 + i % 9).setUnlocalizedName("thing." + i).setCreativeTab(CreativeTabs.tabMisc);
            Item.itemRegistry.register(5000 + i, new ResourceLocation("mod" + i % 60, "thing_" + i), item);
            if (i % 4 == 0) {
                OreDictionary.registerOre("ore" + i % 400, new ItemStack(item, 1, OreDictionary.WILDCARD_VALUE));
            }
        }
        for (int i = 0; i < modItems; i++) {
            Item item = Item.getItemById(5000 + i);
            add(new ShapedOreRecipe(new ItemStack(item), "xy", "yx", 'x', "ore" + i * 4 % 400, 'y', new ItemStack(Item.getItemById(5000 + (i * 7 + 1) % modItems))));
            add(new ShapedOreRecipe(new ItemStack(item, 2), "xxx", "xyx", "xxx", 'x', "plankWood", 'y', "ore" + i * 8 % 400));
        }
    }

    @SuppressWarnings("unchecked")
    private static void add(ShapedOreRecipe recipe) {
        CraftingManager.getInstance().getRecipeList().add(recipe);
    }

    private static List<List<BakedQuad>> noFaces() {
        List<List<BakedQuad>> faces = new java.util.ArrayList<>();
        for (int i = 0; i < 6; i++) {
            faces.add(new java.util.ArrayList<BakedQuad>());
        }
        return faces;
    }

    static ItemRegistry items() {
        Internal.getStackHelper().enableUidCache();
        ItemRegistry items = new ItemRegistryFactory().createItemRegistry();
        Internal.setItemRegistry(items);
        return items;
    }

    static RecipeRegistry recipes(ItemRegistry items) {
        ModRegistry registry = new ModRegistry(Internal.getHelpers(), items);
        new VanillaPlugin().register(registry);
        return registry.createRecipeRegistry();
    }

    private static final class PackItem extends Item {
        private final int kinds;

        PackItem(int kinds) {
            this.kinds = kinds;
            setHasSubtypes(kinds > 1);
        }

        @Override
        @SuppressWarnings({"unchecked", "rawtypes"})
        public void getSubItems(Item item, CreativeTabs tab, List items) {
            for (int i = 0; i < kinds; i++) {
                items.add(new ItemStack(item, 1, i));
            }
        }

        @Override
        @SuppressWarnings({"unchecked", "rawtypes"})
        public void addInformation(ItemStack stack, net.minecraft.entity.player.EntityPlayer player, List tooltip, boolean advanced) {
            for (int i = 0; i < 3; i++) {
                tooltip.add("Line " + i + " of kind " + stack.getMetadata() + " in " + getUnlocalizedName());
            }
        }
    }
}

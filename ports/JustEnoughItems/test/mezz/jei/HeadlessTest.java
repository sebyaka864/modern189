package mezz.jei;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.google.common.base.Function;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import io.netty.buffer.Unpooled;
import mezz.jei.api.gui.IAdvancedGuiHandler;
import mezz.jei.config.Config;
import mezz.jei.gui.ItemListOverlay;
import mezz.jei.gui.RecipesGui;
import mezz.jei.gui.ingredients.GuiItemStackFast;
import mezz.jei.gui.ingredients.GuiItemStackFastList;
import mezz.jei.input.GuiTextFieldFilter;
import mezz.jei.input.InputHandler;
import mezz.jei.network.packets.PacketRecipeTransfer;
import mezz.jei.transfer.BasicRecipeTransferHandler;
import mezz.jei.util.ItemStackElement;
import mezz.jei.util.StackHelper;
import modern189.ports.Headless;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemTransformVec3f;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerWorkbench;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.model.IFlexibleBakedModel;
import net.minecraftforge.client.model.IModelPart;
import net.minecraftforge.client.model.IPerspectiveAwareModel;
import net.minecraftforge.client.model.ItemLayerModel;
import net.minecraftforge.client.model.SimpleModelState;
import net.minecraftforge.client.model.TRSRTransformation;
import net.minecraftforge.oredict.OreDictionary;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector3f;
import org.lwjgl.util.vector.Vector4f;

/** JEI without a window: search, recipes, item batches, and what a server does with a recipe transfer. */
public final class HeadlessTest {
    private static int failed;

    private HeadlessTest() {
    }

    public static void main(String[] args) throws Exception {
        JeiGame.start(200);
        ItemRegistry items = JeiGame.items();
        RecipeRegistry recipes = JeiGame.recipes(items);
        Internal.getStackHelper().disableUidCache();
        result("items", items.getItemList().size() > 1000, items.getItemList().size());
        search(items);
        screens(items);
        stacks();
        recipes(recipes);
        forgeModels();
        batch(true);
        batch(false);
        World world = Headless.world();
        transfer(world);
        System.out.println(failed == 0 ? "RESULT jei PASS" : "RESULT jei FAIL");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void result(String name, boolean pass, Object detail) {
        System.out.println("RESULT " + name + (pass ? " PASS " : " FAIL ") + detail);
        if (!pass) {
            failed++;
        }
    }

    private static List<ItemStackElement> find(ItemFilter filter, String text) {
        Config.setFilterText(text);
        return filter.getItemList();
    }

    private static void search(ItemRegistry items) {
        ItemFilter filter = new ItemFilter(items);
        int all = find(filter, "").size();
        int one = find(filter, "thing.11").size();
        int both = find(filter, "thing.1|thing.11").size();
        result("search", all == items.getItemList().size() && one > 0 && find(filter, "thing.1").size() == both
                && new HashSet<>(filter.getItemList()).size() == both, all + " items, " + one + ", both " + both);
        result("search-empty-parts", find(filter, "|").size() == all && find(filter, "|thing.11").size() == one
                && find(filter, "thing.11| ").size() == one, "");
        result("search-prefixes", find(filter, "@mod7").size() > 0 && find(filter, "$plankwood").size() > 0
                && find(filter, "#kind 3").size() > 0 && find(filter, "^red").isEmpty(), "");

        ItemStack stone = new ItemStack(Blocks.bedrock);
        find(filter, "");
        Internal.getHelpers().getItemBlacklist();
        filter.reset();
        result("search-reset", filter.getItemList().size() == all && Internal.getStackHelper().getUniqueIdentifierForStack(stone).equals("minecraft:bedrock"), "");
        filter.prepare();
    }

    private static Object call(Object on, String name) throws Exception {
        Method method = on.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        return method.invoke(on);
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static final class Font extends FontRenderer {
        Font() {
            super(null, null, null, false);
        }

        @Override
        public int getStringWidth(String text) {
            return text.length();
        }

        @Override
        public int getCharWidth(char character) {
            return 1;
        }
    }

    private static void screens(ItemRegistry items) throws Exception {
        Minecraft.getMinecraft().fontRendererObj = Headless.allocate(Font.class);
        ItemFilter filter = new ItemFilter(items);
        ItemListOverlay list = new ItemListOverlay(filter, new ArrayList<IAdvancedGuiHandler<?>>());
        for (String button : new String[] {"nextButton", "backButton"}) {
            Headless.set(ItemListOverlay.class, list, button, Headless.allocate(GuiButton.class));
        }
        GuiTextFieldFilter search = new GuiTextFieldFilter(0, Minecraft.getMinecraft().fontRendererObj, 0, 0, 9, 9);
        search.setItemFilter(filter);
        Headless.set(ItemListOverlay.class, list, "searchField", search);
        GuiItemStackFastList slots = (GuiItemStackFastList) field(ItemListOverlay.class, "guiItemStacks").get(list);
        Field index = field(ItemListOverlay.class, "firstItemIndex");

        int found = find(filter, "thing.11").size();
        boolean right = found == 51;
        // 17 divides the 51 found: there are three full pages, and no empty fourth.
        for (int size : new int[] {17, 20, 51, 60, 1}) {
            slots.clear();
            for (int i = 0; i < size; i++) {
                slots.add(new GuiItemStackFast(0, 0, 1));
            }
            list.setFilterText("thing.11");
            int last = (found - 1) / size * size;
            call(list, "previousPage");
            right &= index.getInt(list) == last;
            call(list, "nextPage");
            right &= index.getInt(list) == 0;
            for (int i = 0; i <= last; i += size) {
                right &= index.getInt(list) == i;
                call(list, "nextPage");
            }
            right &= index.getInt(list) == 0;
        }
        result("pages", right, "");

        // Another window size in the middle of the list, then a search with fewer items.
        index.setInt(list, 30);
        slots.clear();
        for (int i = 0; i < 20; i++) {
            slots.add(new GuiItemStackFast(0, 0, 1));
        }
        call(list, "updateLayout");
        boolean aligned = index.getInt(list) == 20;
        list.setFilterText("nothing like this");
        result("pages-resize", aligned && index.getInt(list) == 0 && filter.getItemList().isEmpty(), "");

        GuiEventHandler handler = new GuiEventHandler();
        handler.setItemListOverlay(list);
        Headless.set(GuiEventHandler.class, handler, "previousGui", Headless.allocate(GuiContainerCreative.class));
        Headless.set(GuiEventHandler.class, handler, "inputHandler", Headless.allocate(InputHandler.class));
        handler.onGuiOpen(new GuiOpenEvent(Headless.allocate(RecipesGui.class)));
        boolean kept = field(GuiEventHandler.class, "previousGui").get(handler) != null && field(GuiEventHandler.class, "inputHandler").get(handler) != null;
        handler.onGuiOpen(new GuiOpenEvent(null));
        result("closed", kept && field(GuiEventHandler.class, "previousGui").get(handler) == null && field(GuiEventHandler.class, "inputHandler").get(handler) == null, "");
        Config.setFilterText("");
    }

    private static void stacks() {
        StackHelper helper = Internal.getStackHelper();
        ItemStack red = new ItemStack(Blocks.wool, 1, 14);
        ItemStack any = new ItemStack(Blocks.wool, 1, OreDictionary.WILDCARD_VALUE);
        ItemStack named = red.copy().setStackDisplayName("x");
        ItemStack tagged = red.copy();
        tagged.setTagInfo("a", new NBTTagCompound());
        ItemStack sameTag = red.copy();
        sameTag.setTagInfo("a", new NBTTagCompound());
        boolean same = helper.isEquivalent(any, red) && helper.isEquivalent(red, named) && helper.isEquivalent(tagged, sameTag)
                && !helper.isEquivalent(red, tagged) && !helper.isEquivalent(red, new ItemStack(Blocks.wool)) && !helper.isEquivalent(red, null);
        result("equivalent", same, "");

        // For stacks of the real world the quick comparison must say what the identifiers say.
        Random random = new Random(1);
        List<ItemStack> some = new ArrayList<>(Internal.getItemRegistry().getItemList());
        int wrong = 0;
        for (int i = 0; i < 200000; i++) {
            ItemStack a = some.get(random.nextInt(some.size()));
            ItemStack b = random.nextInt(4) == 0 ? a.copy() : some.get(random.nextInt(some.size()));
            boolean byName = a.getItem() == b.getItem() && a.getMetadata() == b.getMetadata()
                    && helper.getUniqueIdentifierForStack(a).equals(helper.getUniqueIdentifierForStack(b));
            if (byName != helper.isEquivalent(a, b)) {
                wrong++;
            }
        }
        result("equivalent-as-uids", wrong == 0, wrong + " of 200000 differ");
    }

    private static void recipes(RecipeRegistry recipes) {
        ItemStack planks = new ItemStack(Blocks.planks);
        int uses = recipes.getRecipesWithInput(recipes.getRecipeCategoriesWithInput(planks).get(0), planks).size();
        List<Object> list = recipes.getRecipesWithInput(recipes.getRecipeCategoriesWithInput(planks).get(0), planks);
        java.util.Map<Object, Object> once = new java.util.IdentityHashMap<>();
        for (Object recipe : list) {
            once.put(recipe, recipe);
        }
        result("recipes", uses > 100 && once.size() == uses, uses + " uses of planks");
    }

    /** The two kinds of model Forge gives to ordinary items must fit in a batch, and a turned one must not. */
    private static void forgeModels() throws Exception {
        List<List<BakedQuad>> faces = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            faces.add(new ArrayList<BakedQuad>());
        }
        IFlexibleBakedModel block = new IFlexibleBakedModel.Wrapper(new SimpleBakedModel(new ArrayList<BakedQuad>(), faces, true, true, null, ItemCameraTransforms.DEFAULT), DefaultVertexFormats.ITEM);
        ItemTransformVec3f turned = new ItemTransformVec3f(new Vector3f(0, 90, 0), new Vector3f(), new Vector3f(1, 1, 1));
        ItemTransformVec3f plain = ItemTransformVec3f.DEFAULT;
        IFlexibleBakedModel flat = new ItemLayerModel(ImmutableList.<ResourceLocation>of()).bake(new SimpleModelState(ImmutableMap.<IModelPart, TRSRTransformation>of()),
                DefaultVertexFormats.ITEM, new Function<ResourceLocation, TextureAtlasSprite>() {
                    @Override
                    public TextureAtlasSprite apply(ResourceLocation name) {
                        return null;
                    }
                });
        boolean blocks = fits(new IPerspectiveAwareModel.MapWrapper(block, IPerspectiveAwareModel.MapWrapper.getTransforms(ItemCameraTransforms.DEFAULT)), true);
        boolean flats = fits(flat, false);
        boolean moved = fits(new IPerspectiveAwareModel.MapWrapper(block, IPerspectiveAwareModel.MapWrapper.getTransforms(
                new ItemCameraTransforms(plain, plain, plain, turned, plain, plain))), true);
        result("batch-forge-models", blocks && flats && !moved, blocks + " " + flats + " " + moved);
    }

    private static boolean fits(IBakedModel model, boolean gui3d) {
        JeiGame.model = model;
        GuiItemStackFast item = new GuiItemStackFast(0, 0, 1);
        item.setItemStack(new ItemStack(Blocks.stone));
        WorldRenderer renderer = new WorldRenderer(4096);
        renderer.begin(7, DefaultVertexFormats.ITEM);
        return item.addToBatch(renderer, gui3d);
    }

    /** Where a batch puts the corners of a quad, against the matrices one item alone is drawn with. */
    private static void batch(boolean gui3d) throws Exception {
        int[] vertices = new int[28];
        float[][] corners = {{0, 0, 0}, {1, 0, 0.25F}, {1, 1, 1}, {0.5F, 1, 0}};
        for (int i = 0; i < 4; i++) {
            for (int k = 0; k < 3; k++) {
                vertices[i * 7 + k] = Float.floatToRawIntBits(corners[i][k]);
            }
        }
        List<BakedQuad> quads = new ArrayList<>(Arrays.asList(new BakedQuad(vertices, -1, EnumFacing.UP)));
        List<List<BakedQuad>> faces = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            faces.add(new ArrayList<BakedQuad>());
        }
        JeiGame.model = new SimpleBakedModel(quads, faces, true, gui3d, null, ItemCameraTransforms.DEFAULT);

        float unit = gui3d ? 20 : 32;
        float worst = 0;
        for (int[] at : new int[][] {{0, 0}, {300, 20}, {900, 500}}) {
            GuiItemStackFast item = new GuiItemStackFast(at[0], at[1], 1);
            item.setItemStack(new ItemStack(Blocks.stone));
            WorldRenderer renderer = new WorldRenderer(4096);
            renderer.begin(7, DefaultVertexFormats.ITEM);
            if (!item.addToBatch(renderer, gui3d)) {
                result("batch", false, "refused a plain item");
                return;
            }
            renderer.finishDrawing();
            Matrix4f batch = turned(gui3d, 0, 0);
            Matrix4f alone = turned(gui3d, (at[0] + 9) / unit, (at[1] + 9) / unit);
            for (int i = 0; i < 4; i++) {
                Vector4f is = new Vector4f(renderer.getByteBuffer().getFloat(i * 28), renderer.getByteBuffer().getFloat(i * 28 + 4), renderer.getByteBuffer().getFloat(i * 28 + 8), 1);
                Vector4f should = new Vector4f(corners[i][0], corners[i][1], corners[i][2], 1);
                Vector4f difference = Vector4f.sub(Matrix4f.transform(batch, is, null), Matrix4f.transform(alone, should, null), null);
                worst = Math.max(worst, difference.length() * unit);
            }
        }
        result(gui3d ? "batch-3d" : "batch-2d", worst < 0.01F, worst + " pixels off at most");
    }

    private static Matrix4f turned(boolean gui3d, float x, float y) {
        Matrix4f matrix = new Matrix4f();
        matrix.translate(new Vector3f(x, y, 150 / (gui3d ? -20F : -32F)));
        matrix.rotate((float) Math.toRadians(gui3d ? 210 : 180), new Vector3f(1, 0, 0));
        if (gui3d) {
            matrix.rotate((float) Math.toRadians(-135), new Vector3f(0, 1, 0));
        }
        matrix.scale(new Vector3f(0.5F, 0.5F, 0.5F));
        matrix.translate(new Vector3f(-0.5F, -0.5F, -0.5F));
        return matrix;
    }

    private static final List<Integer> GRID = range(1, 9);
    private static final List<Integer> INVENTORY = range(10, 36);

    private static List<Integer> range(int start, int count) {
        List<Integer> numbers = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            numbers.add(start + i);
        }
        return numbers;
    }

    private static ContainerWorkbench bench(EntityPlayer player, ItemStack... inventory) {
        player.inventory.clear();
        ContainerWorkbench container = new ContainerWorkbench(player.inventory, player.worldObj, BlockPos.ORIGIN) {
            @Override
            public boolean canInteractWith(EntityPlayer who) {
                return true;
            }
        };
        for (int i = 0; i < inventory.length; i++) {
            player.inventory.setInventorySlotContents(i, inventory[i]);
        }
        player.openContainer = container;
        return container;
    }

    private static int count(ContainerWorkbench container, Item item) {
        int count = 0;
        for (int i = 1; i < 46; i++) {
            ItemStack stack = container.getSlot(i).getStack();
            if (stack != null && stack.getItem() == item) {
                count += stack.stackSize;
            }
        }
        return count;
    }

    private static Map<Integer, ItemStack> recipe(Object... slotsAndStacks) {
        Map<Integer, ItemStack> recipe = new HashMap<>();
        for (int i = 0; i < slotsAndStacks.length; i += 2) {
            recipe.put((Integer) slotsAndStacks[i], (ItemStack) slotsAndStacks[i + 1]);
        }
        return recipe;
    }

    private static void transfer(World world) throws Exception {
        EntityPlayer player = Headless.player(world);
        ItemStack coal = new ItemStack(Items.coal);
        ItemStack stick = new ItemStack(Items.stick);

        ContainerWorkbench container = bench(player, new ItemStack(Items.coal, 10), new ItemStack(Items.stick, 3), new ItemStack(Blocks.dirt, 5));
        container.getSlot(5).putStack(new ItemStack(Blocks.dirt, 2));
        BasicRecipeTransferHandler.setItems(player, recipe(0, coal.copy(), 3, stick.copy()), GRID, INVENTORY, false);
        result("transfer", container.getSlot(1).getStack().stackSize == 1 && container.getSlot(4).getStack().getItem() == Items.stick
                && !container.getSlot(5).getHasStack() && count(container, Items.coal) == 10 && count(container, Items.stick) == 3
                && count(container, Item.getItemFromBlock(Blocks.dirt)) == 7, "");

        container = bench(player, new ItemStack(Items.coal, 64), new ItemStack(Items.stick, 3));
        BasicRecipeTransferHandler.setItems(player, recipe(0, coal.copy(), 3, stick.copy()), GRID, INVENTORY, true);
        result("transfer-max", container.getSlot(1).getStack().stackSize == 3 && container.getSlot(4).getStack().stackSize == 3
                && count(container, Items.coal) == 64 && count(container, Items.stick) == 3, "");

        container = bench(player, new ItemStack(Items.coal, 5));
        BasicRecipeTransferHandler.setItems(player, recipe(0, coal.copy(), 3, stick.copy()), GRID, INVENTORY, true);
        result("transfer-missing", !container.getSlot(1).getHasStack() && count(container, Items.coal) == 5, "");

        // What a changed client could send.
        container = bench(player, new ItemStack(Items.diamond));
        ItemStack negative = new ItemStack(Items.diamond, -1);
        ItemStack none = new ItemStack(Items.diamond, 0);
        for (boolean max : new boolean[] {false, true}) {
            BasicRecipeTransferHandler.setItems(player, recipe(0, negative.copy()), GRID, INVENTORY, max);
            BasicRecipeTransferHandler.setItems(player, recipe(0, none.copy(), 1, negative.copy()), GRID, INVENTORY, max);
        }
        result("transfer-amounts", count(container, Items.diamond) == 1, count(container, Items.diamond) + " of 1 diamond");

        container = bench(player, new ItemStack(Items.iron_sword));
        ItemStack strong = new ItemStack(Items.iron_sword);
        strong.setTagInfo("AttributeModifiers", new NBTTagCompound());
        BasicRecipeTransferHandler.setItems(player, recipe(0, strong), GRID, INVENTORY, false);
        result("transfer-tags", container.getSlot(1).getHasStack() && !container.getSlot(1).getStack().hasTagCompound(), container.getSlot(1).getStack());

        container = bench(player);
        container.getSlot(0).putStack(new ItemStack(Items.diamond));
        List<Integer> withOutput = new ArrayList<>(INVENTORY);
        withOutput.add(0);
        BasicRecipeTransferHandler.setItems(player, recipe(0, new ItemStack(Items.diamond)), GRID, withOutput, false);
        result("transfer-output", count(container, Items.diamond) == 0, "");

        container = bench(player, new ItemStack(Items.coal, 5));
        boolean threw = false;
        try {
            BasicRecipeTransferHandler.setItems(player, recipe(0, coal.copy()), Arrays.asList(-1), INVENTORY, false);
            BasicRecipeTransferHandler.setItems(player, recipe(0, coal.copy()), GRID, Arrays.asList(10, 9999), false);
            BasicRecipeTransferHandler.setItems(player, recipe(12, coal.copy()), GRID, INVENTORY, false);
            BasicRecipeTransferHandler.setItems(player, recipe(0, null), GRID, INVENTORY, false);
        } catch (RuntimeException e) {
            threw = true;
        }
        result("transfer-slots", !threw && count(container, Items.coal) == 5 && !container.getSlot(1).getHasStack(), "");

        PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
        buffer.writeVarIntToBuffer(0);
        buffer.writeVarIntToBuffer(Integer.MAX_VALUE);
        boolean refused = false;
        try {
            new PacketRecipeTransfer().readPacketData(buffer, player);
        } catch (java.io.IOException e) {
            refused = true;
        }
        result("transfer-size", refused, "");
    }
}

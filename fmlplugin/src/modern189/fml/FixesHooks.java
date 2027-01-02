package modern189.fml;

import java.util.Arrays;
import java.util.BitSet;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.network.INetHandler;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.INetHandlerPlayClient;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;

/** Called from Minecraft's classes as patched by {@link FixesTransformer}. */
public final class FixesHooks {
    private FixesHooks() {}

    /** Switched off by the test mod to get vanilla answers to compare with. */
    public static volatile boolean enabled = true;

    /** Where a line of text ends. Without room for even one letter it ended before it, and the rest was split the same way for good. */
    public static int lineLength(int end, String text) {
        if (end >= text.length() || text.charAt(end) == ' ' || text.charAt(end) == '\n'
                || !EnumChatFormatting.func_110646_a(text.substring(0, end)).isEmpty()) {
            return end;
        }
        return end + 1;
    }

    // Fast Workbench: the grid that matched last keeps its recipe, so making the same thing again (shift-click, refilling
    // the grid) costs one match instead of thousands. Another grid is scanned from the start, as two recipes can match it.

    private static final class Crafted {
        final IRecipe recipe;
        final int width, recipes;
        final ItemStack[] grid;

        Crafted(IRecipe recipe, InventoryCrafting inv) {
            this.recipe = recipe;
            width = inv.func_174922_i();
            recipes = CraftingManager.func_77594_a().func_77592_b().size();
            grid = new ItemStack[inv.func_70302_i_()];
            for (int i = 0; i < grid.length; i++) {
                ItemStack stack = inv.func_70301_a(i);
                grid[i] = stack == null ? null : stack.func_77946_l();
            }
        }

        boolean same(InventoryCrafting inv) {
            if (inv.func_70302_i_() != grid.length || inv.func_174922_i() != width
                    || CraftingManager.func_77594_a().func_77592_b().size() != recipes) {
                return false;
            }
            for (int i = 0; i < grid.length; i++) {
                ItemStack now = inv.func_70301_a(i), then = grid[i];
                if (now == null || then == null ? now != then : !now.func_77969_a(then) || !ItemStack.func_77970_a(now, then)) {
                    return false;
                }
            }
            return true;
        }
    }

    private static volatile Crafted last;

    private static IRecipe lastRecipe(InventoryCrafting inv, World world) {
        Crafted crafted = last;
        return enabled && crafted != null && crafted.same(inv) && crafted.recipe.func_77569_a(inv, world) ? crafted.recipe : null;
    }

    public static ItemStack craft(InventoryCrafting inv, World world) {
        IRecipe recipe = lastRecipe(inv, world);
        return recipe == null ? null : recipe.func_77572_b(inv);
    }

    public static ItemStack[] remaining(InventoryCrafting inv, World world) {
        IRecipe recipe = lastRecipe(inv, world);
        return recipe == null ? null : recipe.func_179532_b(inv);
    }

    public static boolean matches(IRecipe recipe, InventoryCrafting inv, World world) {
        boolean matches = recipe.func_77569_a(inv, world);
        if (matches && enabled) {
            last = new Crafted(recipe, inv);
        }
        return matches;
    }

    // Fast Furnace: getSmeltingResult compares the input with every smelting recipe, for every furnace, every tick.
    // Its answer only depends on the input's item and metadata, so it is remembered per (item, metadata) until the
    // recipe map changes size or is replaced, and for a second at most: a mod can swap one recipe for another.

    public static final Object MISS = new Object();
    private static final Object NONE = new Object();
    private static final ConcurrentHashMap<Item, Map<Integer, Object>> smelting = new ConcurrentHashMap<Item, Map<Integer, Object>>();
    private static volatile Map<?, ?> smeltingList;
    private static volatile int smeltingSize = -1;
    private static volatile long smeltingSince;

    public static Object smeltLookup(FurnaceRecipes recipes, ItemStack input) {
        Item item = input == null ? null : input.func_77973_b();
        if (!enabled || item == null) {
            return MISS;
        }
        Map<?, ?> list = recipes.func_77599_b();
        long now = System.nanoTime();
        if (list != smeltingList || list.size() != smeltingSize || now - smeltingSince > 1000000000L) {
            smelting.clear();
            smeltingSince = now;
            smeltingList = list;
            smeltingSize = list.size();
            return MISS;
        }
        Map<Integer, Object> byMeta = smelting.get(item);
        Object result = byMeta == null ? null : byMeta.get(input.func_77960_j());
        return result == null ? MISS : result == NONE ? null : result;
    }

    public static ItemStack smeltStore(ItemStack result, ItemStack input) {
        Item item = input == null ? null : input.func_77973_b();
        if (enabled && item != null && smeltingList != null) {
            Map<Integer, Object> byMeta = smelting.get(item);
            if (byMeta == null) {
                byMeta = new ConcurrentHashMap<Integer, Object>();
                Map<Integer, Object> raced = smelting.putIfAbsent(item, byMeta);
                if (raced != null) {
                    byMeta = raced;
                }
            }
            byMeta.put(input.func_77960_j(), result == null ? NONE : result);
        }
        return result;
    }

    // Enchantment levels: the language files stop at enchantment.level.10, so higher levels showed the raw key.

    private static final int[] ROMAN_VALUES = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
    private static final String[] ROMAN_DIGITS = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
    private static final String LEVEL_KEY = "enchantment.level.";

    private static final String POTENCY_KEY = "potion.potency.";

    /** Also covers potion levels: potion.potency.N stops at 3 (IV), so stronger effects showed the raw key. */
    public static String enchantmentLevel(String translated) {
        if (translated == null) {
            return null;
        }
        int offset;
        String number;
        if (translated.startsWith(LEVEL_KEY)) {
            offset = 0;
            number = translated.substring(LEVEL_KEY.length());
        } else if (translated.startsWith(POTENCY_KEY)) {
            offset = 1;
            number = translated.substring(POTENCY_KEY.length());
        } else {
            return translated;
        }
        try {
            return roman(Integer.parseInt(number) + offset);
        } catch (NumberFormatException e) {
            return translated;
        }
    }

    static String roman(int level) {
        if (level <= 0 || level >= 4000) {
            return String.valueOf(level);
        }
        StringBuilder roman = new StringBuilder();
        for (int i = 0; i < ROMAN_VALUES.length; i++) {
            while (level >= ROMAN_VALUES[i]) {
                roman.append(ROMAN_DIGITS[i]);
                level -= ROMAN_VALUES[i];
            }
        }
        return roman.toString();
    }

    // The inventory's effect list names levels II to IV only; amplifier 4 and up showed no level at all.

    public static String potionLevel(String name, int amplifier) {
        return amplifier >= 4 ? name + " " + roman(amplifier + 1) : name;
    }

    // No potion shift: the effect list is drawn 124 px left of the inventory, so only center when that still fits.

    public static int inventoryLeft(int shiftedLeft, int screenWidth, int inventoryWidth) {
        int centered = (screenWidth - inventoryWidth) / 2;
        return centered >= 124 ? centered : shiftedLeft;
    }

    // Locale fix: String.toLowerCase() without a locale turns "I" into a dotless i on Turkish and Azerbaijani systems,
    // which breaks registry names, resource paths and enum lookups. Number and date formats keep the user's locale.
    // Except for its digits: newer Java writes "%d" with Arabic, Persian, Bengali... ones, also in "iron_layer_%d.png".

    static void fixLocale() {
        fixDigits();
        java.util.Locale original = java.util.Locale.getDefault();
        String language = original.getLanguage();
        if (!("tr".equals(language) || "az".equals(language))) {
            return;
        }
        java.util.Locale format = java.util.Locale.getDefault(java.util.Locale.Category.FORMAT);
        java.util.Locale display = java.util.Locale.getDefault(java.util.Locale.Category.DISPLAY);
        java.util.Locale.setDefault(java.util.Locale.ROOT);
        java.util.Locale.setDefault(java.util.Locale.Category.FORMAT, format);
        java.util.Locale.setDefault(java.util.Locale.Category.DISPLAY, display);
        System.out.println("[modern189] default locale " + original + " lowercases with dotless i; using the root locale for case mapping");
    }

    private static void fixDigits() {
        java.util.Locale format = java.util.Locale.getDefault(java.util.Locale.Category.FORMAT);
        if (java.text.DecimalFormatSymbols.getInstance(format).getZeroDigit() == '0') {
            return;
        }
        java.util.Locale latin;
        try {
            latin = new java.util.Locale.Builder().setLocale(format).setUnicodeLocaleKeyword("nu", "latn").build();
        } catch (java.util.IllformedLocaleException e) {
            latin = java.util.Locale.ENGLISH;
        }
        java.util.Locale.setDefault(java.util.Locale.Category.FORMAT, latin);
        System.out.println("[modern189] numbers of " + format + " are written with 0-9, file names depend on it");
    }

    // XP orb clumping (as in Clumps/Fixeroo): every second an orb absorbs the orbs around it, so mob farms do not
    // leave hundreds of entities. The total XP is unchanged; only the server side merges, clients just see orbs vanish.

    private static final double CLUMP_RADIUS = 4.0;

    /** Counted for the test mod. */
    public static int pingsDrawn;

    public static void clumpXp(net.minecraft.entity.item.EntityXPOrb orb) {
        if (orb.field_70128_L || orb.field_70170_p == null || orb.field_70170_p.field_72995_K || orb.field_70173_aa % 20 != 0) {
            return;
        }
        java.util.List<net.minecraft.entity.item.EntityXPOrb> near = orb.field_70170_p.func_72872_a(
                net.minecraft.entity.item.EntityXPOrb.class, orb.func_174813_aQ().func_72314_b(CLUMP_RADIUS, CLUMP_RADIUS, CLUMP_RADIUS));
        for (net.minecraft.entity.item.EntityXPOrb other : near) {
            if (other == orb || other.field_70128_L || other.getClass() != orb.getClass()) {
                continue;
            }
            long sum = (long) orb.field_70530_e + other.field_70530_e;
            // Saved as a short: more would come back as another number after the world is closed.
            if (sum > Short.MAX_VALUE) {
                continue;
            }
            orb.field_70530_e = (int) sum;
            orb.field_70531_b = Math.min(orb.field_70531_b, other.field_70531_b);
            other.func_70106_y();
        }
    }

    // Ping numbers: the tab list shows the ping in milliseconds instead of the five bars; its column is made wider.

    public static int pingColumn(int vanilla) {
        return 26;
    }

    public static boolean drawPing(int width, int x, int y, net.minecraft.client.network.NetworkPlayerInfo player) {
        int ping = player.func_178853_c();
        if (ping < 0) {
            return false;
        }
        int color = ping < 150 ? 0x55FF55 : ping < 300 ? 0xFFFF55 : ping < 600 ? 0xFFAA00 : 0xFF5555;
        String text = String.valueOf(Math.min(ping, 9999));
        net.minecraft.client.gui.FontRenderer font = net.minecraft.client.Minecraft.func_71410_x().field_71466_p;
        font.func_175063_a(text, x + width - 1 - font.func_78256_a(text), y, color);
        pingsDrawn++;
        return true;
    }

    // Fast language switching: picking a language reloaded every resource (textures, models, sounds), which takes
    // seconds with mods. Only the language files change, so only the language manager reloads.

    // Mods can also add strings from their own full-reload listeners (OptiFine does, for every "of.*" key): OptiFine
    // is asked to reload its strings, and any other key that the language reload dropped is put back.

    public static void reloadLanguage(Object minecraft) {
        try {
            Class<?> mc = minecraft.getClass();
            Object languages = mc.getMethod("func_135016_M").invoke(minecraft);
            Object resources = mc.getMethod("func_110442_L").invoke(minecraft);
            java.util.Map<String, String> strings = localeStrings();
            java.util.Map<String, String> before = new java.util.HashMap<String, String>(strings);
            languages.getClass().getMethod("func_110549_a", Class.forName("net.minecraft.client.resources.IResourceManager"))
                    .invoke(languages, resources);
            try {
                Class.forName("net.optifine.Lang", false, FixesHooks.class.getClassLoader()).getMethod("resourcesReloaded").invoke(null);
            } catch (ClassNotFoundException e) {
                // no OptiFine
            }
            for (java.util.Map.Entry<String, String> entry : before.entrySet()) {
                if (!strings.containsKey(entry.getKey())) {
                    strings.put(entry.getKey(), entry.getValue());
                }
            }
        } catch (ReflectiveOperationException e) {
            Failures.report("fast language switch", e);
            try {
                minecraft.getClass().getMethod("func_110436_a").invoke(minecraft);
            } catch (ReflectiveOperationException e2) {
                throw new RuntimeException(e2);
            }
        }
    }

    /**
     * A packet whose turn came on the game's thread. Those still waiting when a world was left changed a world that is gone:
     * each one failed, with its error in the log. An open connection has no world yet when it starts.
     */
    public static void process(Packet<INetHandler> packet, INetHandler handler) {
        if (!(handler instanceof INetHandlerPlayClient) || !Client.left(handler)) {
            packet.func_148833_a(handler);
        }
    }

    /**
     * TexFix empties a picture's list of pixels and reads the picture again when something asks for them. That gives the
     * picture another list, so the one that was asked stayed empty: it gets the pixels, and is the picture's own again.
     */
    public static void pixelsAgain(java.util.List<int[][]> asked, net.minecraft.client.renderer.texture.TextureAtlasSprite picture) {
        java.util.List<int[][]> read = new java.util.ArrayList<int[][]>();
        for (int i = 0; i < picture.func_110970_k(); i++) {
            read.add(picture.func_147965_a(i));
        }
        asked.addAll(read);
        picture.func_110968_a(asked);
    }

    /**
     * Storage Drawers: whether the camera is behind the drawers, where nothing on their front can be seen.
     * x and z count from the player, as the camera does; a screen that draws drawers gives others, and gets all of it.
     */
    public static boolean drawersTurnedAway(net.minecraft.tileentity.TileEntity drawers, int side, double x, double z) {
        net.minecraft.util.BlockPos pos = drawers.func_174877_v();
        if (!enabled || Math.abs(x + net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher.field_147554_b - pos.func_177958_n()) > 0.001
                || Math.abs(z + net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher.field_147552_d - pos.func_177952_p()) > 0.001) {
            return false;
        }
        net.minecraft.util.Vec3 camera = net.minecraft.client.renderer.ActiveRenderInfo.func_178804_a();
        switch (side) {
            case 2: return camera.field_72449_c > z + 1;
            case 3: return camera.field_72449_c < z;
            case 4: return camera.field_72450_a > x + 1;
            case 5: return camera.field_72450_a < x;
            default: return false;
        }
    }

    /** Storage Drawers: the block itself looks the same with more or fewer items in it, only without any it can change. */
    public static void drawersCounted(World world, net.minecraft.util.BlockPos pos, int count) {
        if (count == 0 || !enabled) {
            world.func_175689_h(pos);
        }
    }

    /** What a tool of Tinkers' Construct looks like: its materials, its modifiers, and whether it is broken. */
    public static Object toolLook(ItemStack tool) {
        net.minecraft.nbt.NBTTagCompound tag = tool.func_77978_p();
        if (!enabled || tag == null || !tag.func_74764_b("TinkerData")) {
            return null;
        }
        net.minecraft.nbt.NBTTagCompound made = tag.func_74775_l("TinkerData");
        return java.util.Arrays.<Object>asList(made.func_74781_a("Materials"), made.func_74781_a("Modifiers"), tag.func_74775_l("Stats").func_74767_n("Broken"));
    }

    /** One of its tables with nothing on it: the picture of its legs, and how it is turned. */
    public static Object tableLook(String texture, java.util.List<?> items, float turned) {
        return !enabled || items != null && !items.isEmpty() ? null : texture + '|' + turned;
    }

    public static Object made(java.util.Map<Object, Object> before, Object look) {
        return look == null ? null : before.get(look);
    }

    public static Object keep(java.util.Map<Object, Object> before, Object look, Object made) {
        if (look != null) {
            if (before.size() >= 1024) {
                before.clear(); // A server can name materials without end.
            }
            if (look instanceof java.util.List) {
                // The tags belong to the item, which can still change.
                java.util.List<Object> own = new java.util.ArrayList<Object>();
                for (Object part : (java.util.List<?>) look) {
                    own.add(part instanceof net.minecraft.nbt.NBTBase ? ((net.minecraft.nbt.NBTBase) part).func_74737_b() : part);
                }
                look = own;
            }
            before.put(look, made);
        }
        return made;
    }

    /** Apart from the rest, which a dedicated server loads too. */
    private static final class Client {
        static boolean left(INetHandler handler) {
            if (net.minecraft.client.Minecraft.func_71410_x().field_71441_e != null
                    || !(handler instanceof net.minecraft.client.network.NetHandlerPlayClient)) {
                return false;
            }
            NetworkManager connection = ((net.minecraft.client.network.NetHandlerPlayClient) handler).func_147298_b();
            return connection != null && !connection.func_179291_h() && !connection.func_150724_d();
        }
    }

    @SuppressWarnings("unchecked")
    public static java.util.Map<String, String> localeStrings() throws ReflectiveOperationException {
        java.lang.reflect.Field locale = Class.forName("net.minecraft.client.resources.I18n").getDeclaredField("field_135054_a");
        locale.setAccessible(true);
        Object current = locale.get(null);
        java.lang.reflect.Field strings = current.getClass().getDeclaredField("field_135032_a");
        strings.setAccessible(true);
        return (java.util.Map<String, String>) strings.get(current);
    }

    /**
     * VisGraph's flood fill: the sides of the section that air starting at this cell reaches; what it passes is marked as
     * seen. A row of 16 cells at a time, as the bits of a number, where the game goes cell by cell.
     */
    public static Set<EnumFacing> sidesReached(BitSet seen, int start) {
        long[] cells = Arrays.copyOf(seen.toLongArray(), 64);
        int[] open = new int[256], coming = new int[256], waiting = new int[256];
        for (int row = 0; row < 256; row++) {
            open[row] = (int) (~cells[row >> 2] >>> ((row & 3) << 4)) & 0xFFFF;
        }
        int first = 0, last = 1, sides = 0;
        waiting[0] = start >> 4;
        coming[start >> 4] = 1 << (start & 15);
        open[start >> 4] |= 1 << (start & 15);
        while (first != last) {
            int row = waiting[first++ & 255];
            int air = open[row], reached = coming[row] & air, before;
            coming[row] = 0;
            do {
                before = reached;
                reached |= (reached << 1 | reached >> 1) & air;
            } while (reached != before);
            open[row] = air & ~reached;
            int z = row & 15, y = row >> 4;
            sides |= (y == 0 ? 1 : 0) | (y == 15 ? 2 : 0) | (z == 0 ? 4 : 0) | (z == 15 ? 8 : 0) | (reached & 1) << 4 | (reached >> 15) << 5;
            for (int side = 0; side < 4; side++) {
                if ((side < 2 ? y : z) == (side & 1) * 15) {
                    continue;
                }
                int next = row + (side < 2 ? 16 : 1) * ((side & 1) * 2 - 1);
                int into = reached & open[next];
                if (into != 0) {
                    if (coming[next] == 0) {
                        waiting[last++ & 255] = next;
                    }
                    coming[next] |= into;
                }
            }
        }
        Arrays.fill(cells, 0);
        for (int row = 0; row < 256; row++) {
            cells[row >> 2] |= (long) (~open[row] & 0xFFFF) << ((row & 3) << 4);
        }
        seen.or(BitSet.valueOf(cells));
        Set<EnumFacing> reachedSides = EnumSet.noneOf(EnumFacing.class);
        for (EnumFacing side : EnumFacing.values()) {
            if ((sides >> side.ordinal() & 1) != 0) {
                reachedSides.add(side);
            }
        }
        return reachedSides;
    }

    /** A pack's path for a file: String.format took most of the time of asking whether the pack has it. */
    public static String assetName(String domain, String path) {
        return "assets/" + domain + "/" + path;
    }
}

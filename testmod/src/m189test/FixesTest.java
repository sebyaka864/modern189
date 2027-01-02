package m189test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;

import modern189.fml.FixesHooks;

/** The fixes in Minecraft's own classes: every cached answer must equal the vanilla answer, for every recipe. */
public final class FixesTest {
    private FixesTest() {}

    static void run() {
        checks();
        net.minecraftforge.fml.common.FMLCommonHandler.instance().bus().register(new FirstTickTest());
        FixesWorldTest.register();
    }

    /** Without the game: Corvid's tools/check-headless.ps1 loads its classes and runs this. */
    public static void main(String[] args) throws ReflectiveOperationException {
        new modern189.fml.Modern189Plugin();
        Class.forName("net.minecraft.init.Bootstrap").getMethod("func_151354_b").invoke(null);
        checks();
    }

    /** What needs neither the window nor a world. */
    public static void checks() {
        try {
            furnace();
            crafting();
            conflictingRecipes();
            enchantmentLevels();
            entityNaN();
            if (!Boolean.getBoolean("m189test.officialForge")) {
                entitiesFromDisk();
                keyCategories();
                damagedWorldKept();
            }
            narrowText();
            locale();
            oldZip();
            oldText();
            oldSound();
            javaItself();
            numberFields();
            patchedClassesLoad();
            packetsAfterLeaving();
            pixelsAgain();
            sidesReached();
            assetNames();
            chiseledBits();
            passingMaps();
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT selftest FAIL " + t);
            t.printStackTrace();
        } finally {
            FixesHooks.enabled = true;
        }
    }

    /** The sides each piece of air in a section reaches, against a plain search that keeps a list of cells. */
    private static void sidesReached() throws ReflectiveOperationException {
        Class<?> type = Class.forName("net.minecraft.client.renderer.chunk.VisGraph");
        Field cells = type.getDeclaredField("field_178612_d");
        cells.setAccessible(true);
        Method sides = type.getDeclaredMethod("func_178604_a", int.class);
        sides.setAccessible(true);
        Random random = new Random(3);
        int[] steps = {-256, 256, -16, 16, -1, 1};
        int sections = 0, wrong = 0, reached = 0;
        for (; sections < 300; sections++) {
            Object graph = type.getConstructor().newInstance();
            BitSet seen = (BitSet) cells.get(graph);
            int solid = random.nextInt(100);
            for (int i = 0; i < 4096; i++) {
                if (random.nextInt(100) < solid) {
                    seen.set(i);
                }
            }
            // The first from any cell, as the camera can be in a solid one.
            for (int start = random.nextInt(4096); start < 4096; start = seen.nextClearBit(0)) {
                BitSet expected = (BitSet) seen.clone();
                boolean[] found = new boolean[6];
                ArrayList<Integer> list = new ArrayList<Integer>();
                list.add(start);
                expected.set(start);
                for (int n = 0; n < list.size(); n++) {
                    int cell = list.get(n);
                    for (int side = 0; side < 6; side++) {
                        int along = cell >> (side < 2 ? 8 : side < 4 ? 4 : 0) & 15;
                        if (along == side % 2 * 15) {
                            found[side] = true;
                        } else if (!expected.get(cell + steps[side])) {
                            expected.set(cell + steps[side]);
                            list.add(cell + steps[side]);
                        }
                    }
                }
                Set<?> got = (Set<?>) sides.invoke(graph, start);
                boolean same = seen.equals(expected);
                for (Object side : type.getClassLoader().loadClass("net.minecraft.util.EnumFacing").getEnumConstants()) {
                    boolean has = got.contains(side);
                    same &= has == found[((Enum<?>) side).ordinal()];
                    reached += has ? 1 : 0;
                }
                wrong += same ? 0 : 1;
            }
        }
        System.out.println("[m189test] RESULT sides-reached " + (wrong == 0 && reached > 1000 ? "PASS " : "FAIL ") + sections + " sections, "
                + reached + " sides, " + wrong + " wrong");
    }

    /** A flat piece of a chiseled block's surface, as Chisels & Bits has them. */
    private static final class Piece implements modern189.fml.FixesBits.Region {
        int x, y, x2, y2, kind;

        public boolean joins(Object other) {
            Piece o = (Piece) other;
            boolean column = x == o.x && x2 == o.x2 && (y2 == o.y - 1 || y == o.y2 + 1);
            boolean row = y == o.y && y2 == o.y2 && (x2 == o.x - 1 || x == o.x2 + 1);
            if (kind != o.kind || !column && !row) {
                return false;
            }
            x = Math.min(x, o.x);
            y = Math.min(y, o.y);
            x2 = Math.max(x2, o.x2);
            y2 = Math.max(y2, o.y2);
            return true;
        }

        public String toString() {
            return kind + ":" + x + "," + y + "-" + x2 + "," + y2;
        }
    }

    private static ArrayList<Object> pieces(long seed) {
        Random random = new Random(seed);
        ArrayList<Object> out = new ArrayList<Object>();
        int kinds = 1 + random.nextInt(3), holes = random.nextInt(60);
        for (int i = 0; i < 144; i++) {
            if (random.nextInt(100) >= holes) {
                Piece p = new Piece();
                p.x = p.x2 = i % 12;
                p.y = p.y2 = i / 12;
                p.kind = random.nextInt(kinds);
                out.add(p);
            }
        }
        return out;
    }

    /** Joined as Chisels & Bits did it, from the start after every two, and as it is done now; and its list of states next to a map. */
    private static void chiseledBits() {
        int wrong = 0, joined = 0;
        for (int seed = 0; seed < 400; seed++) {
            ArrayList<Object> slow = pieces(seed), fast = pieces(seed);
            int all = slow.size();
            boolean again = true;
            while (again) {
                again = false;
                for (int i = 0; i < slow.size() - 1 && !again; i++) {
                    for (int j = i + 1; j < slow.size() && !again; j++) {
                        if (((Piece) slow.get(i)).joins(slow.get(j))) {
                            slow.set(j, slow.get(slow.size() - 1));
                            slow.remove(slow.size() - 1);
                            again = true;
                        }
                    }
                }
            }
            modern189.fml.FixesBits.join(fast);
            joined += all - slow.size();
            wrong += slow.toString().equals(fast.toString()) ? 0 : 1;
        }
        gnu.trove.map.TIntObjectMap<Boolean> states = modern189.fml.FixesBits.states(null);
        java.util.Map<Integer, Boolean> map = new java.util.HashMap<Integer, Boolean>();
        Random random = new Random(5);
        for (int i = 0; i < 20000; i++) {
            int state = random.nextInt(4) == 0 ? random.nextInt(200000) - 1000 : random.nextInt(65536);
            Boolean value = random.nextInt(5) == 0 ? null : (Boolean) random.nextBoolean();
            states.put(state, value);
            map.put(state, value);
            int asked = random.nextBoolean() ? state : random.nextInt(65536);
            wrong += states.get(asked) == map.get(asked) && states.containsKey(asked) == map.containsKey(asked) ? 0 : 1;
        }
        states.clear();
        wrong += states.containsKey(0) || states.size() != 0 ? 1 : 0;
        System.out.println("[m189test] RESULT chiseled-bits " + (wrong == 0 && joined > 1000 ? "PASS " : "FAIL ") + joined + " joined, " + wrong + " wrong");
    }

    /** The lists of Blood Magic: an item nobody has any more is forgotten, and each server has its own by dimension. */
    private static void passingMaps() throws InterruptedException {
        final java.util.HashMap<Object, Object> items = new modern189.fml.FixesMaps.Passing<Object, Object>();
        Object worn = new Object();
        items.put(worn, "worn");
        for (int i = 0; i < 1000; i++) {
            items.put(new Object(), new byte[1024]);
        }
        for (int i = 0; i < 50 && items.size() > 1; i++) {
            System.gc();
            Thread.sleep(10);
        }
        boolean forgotten = items.size() == 1 && items.containsKey(worn) && "worn".equals(items.get(worn));
        final java.util.concurrent.ConcurrentHashMap<Integer, String> auras = new modern189.fml.FixesMaps.PerServer<String>();
        final String[] found = new String[2];
        for (int i = 0; i < 2; i++) {
            final int server = i;
            Thread thread = new Thread("Server thread") {
                @Override
                public void run() {
                    found[server] = auras.get(0) + " " + auras.containsKey(0);
                    auras.put(0, "world " + server);
                    found[server] += " " + auras.get(0);
                }
            };
            thread.start();
            thread.join();
        }
        String seen = found[0] + ", " + found[1] + ", " + auras.get(0);
        System.out.println("[m189test] RESULT passing-maps " + (forgotten && seen.equals("null false world 0, null false world 1, world 1") ? "PASS " : "FAIL ") + items.size() + ", " + seen);
    }

    private static void assetNames() throws ReflectiveOperationException {
        Class<?> place = Class.forName("net.minecraft.util.ResourceLocation");
        Method name = Class.forName("net.minecraft.client.resources.AbstractResourcePack").getDeclaredMethod("func_110592_c", place);
        name.setAccessible(true);
        Object got = name.invoke(null, place.getConstructor(String.class).newInstance("Corvid:textures/a b%s.png"));
        System.out.println("[m189test] RESULT asset-name " + ("assets/corvid/textures/a b%s.png".equals(got) ? "PASS " : "FAIL ") + got);
    }

    private static void furnace() {
        FurnaceRecipes recipes = FurnaceRecipes.func_77602_a();
        List<ItemStack> inputs = new ArrayList<ItemStack>(recipes.func_77599_b().keySet());
        int bad = 0;
        for (ItemStack input : inputs) {
            FixesHooks.enabled = false;
            ItemStack vanilla = recipes.func_151395_a(input);
            FixesHooks.enabled = true;
            if (recipes.func_151395_a(input) != vanilla || recipes.func_151395_a(input) != vanilla) {
                bad++;
            }
        }
        ItemStack last = inputs.get(inputs.size() - 1);
        long off = time(recipes, last, false), on = time(recipes, last, true);
        System.out.println("[m189test] RESULT furnace-cache " + (bad == 0 ? "PASS" : "FAIL") + " " + inputs.size()
                + " recipes, " + bad + " different; lookup " + off + " ns -> " + on + " ns");
    }

    private static long time(FurnaceRecipes recipes, ItemStack input, boolean cache) {
        FixesHooks.enabled = cache;
        recipes.func_151395_a(input);
        long start = System.nanoTime();
        for (int i = 0; i < 20000; i++) {
            recipes.func_151395_a(input);
        }
        return (System.nanoTime() - start) / 20000;
    }

    private static void crafting() throws ReflectiveOperationException {
        CraftingManager manager = CraftingManager.func_77594_a();
        Field grid = field(InventoryCrafting.class, "field_70466_a");
        Field width = field(ShapedRecipes.class, "field_77576_b");
        Field height = field(ShapedRecipes.class, "field_77577_c");
        Field items = field(ShapedRecipes.class, "field_77574_d");
        int checked = 0, bad = 0;
        InventoryCrafting lastInv = null;
        for (IRecipe recipe : new ArrayList<IRecipe>(manager.func_77592_b())) {
            // Not its subclass for bigger maps, which asks the world for the map.
            if (recipe.getClass() != ShapedRecipes.class) {
                continue;
            }
            InventoryCrafting inv = new InventoryCrafting(null, 3, 3);
            ItemStack[] cells = (ItemStack[]) grid.get(inv);
            ItemStack[] pattern = (ItemStack[]) items.get(recipe);
            int w = width.getInt(recipe), h = height.getInt(recipe);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    cells[x + y * 3] = pattern[x + y * w];
                }
            }
            FixesHooks.enabled = false;
            ItemStack vanilla = manager.func_82787_a(inv, null);
            FixesHooks.enabled = true;
            ItemStack first = manager.func_82787_a(inv, null), second = manager.func_82787_a(inv, null);
            if (!ItemStack.func_77989_b(vanilla, first) || !ItemStack.func_77989_b(vanilla, second)) {
                bad++;
            }
            checked++;
            lastInv = inv;
        }
        long off = time(manager, lastInv, false), on = time(manager, lastInv, true);
        System.out.println("[m189test] RESULT crafting-cache " + (bad == 0 && checked > 0 ? "PASS" : "FAIL") + " "
                + checked + " shaped recipes, " + bad + " different; lookup " + off + " ns -> " + on + " ns");
    }

    /** Two recipes for one grid: the first one registered counts, also right after the other was the one that matched. */
    private static void conflictingRecipes() throws ReflectiveOperationException {
        CraftingManager manager = CraftingManager.func_77594_a();
        Field grid = field(InventoryCrafting.class, "field_70466_a");
        final ItemStack stick = item("field_151055_y"), coal = item("field_151044_h");
        final ItemStack exact = item("field_151045_i"), any = item("field_151043_k");
        List<IRecipe> recipes = manager.func_77592_b(), before = new ArrayList<IRecipe>(recipes);
        String crafted = "";
        try {
            recipes.clear();
            recipes.add(recipe(grid, stick, exact));
            recipes.add(recipe(grid, null, any));
            for (ItemStack in : new ItemStack[] {coal, stick, coal, stick}) {
                InventoryCrafting inv = new InventoryCrafting(null, 3, 3);
                ((ItemStack[]) grid.get(inv))[4] = in;
                crafted += manager.func_82787_a(inv, null) == exact ? "exact " : "any ";
            }
        } finally {
            recipes.clear();
            recipes.addAll(before);
        }
        System.out.println("[m189test] RESULT conflicting-recipes " + ("any exact any exact ".equals(crafted) ? "PASS" : "FAIL") + " " + crafted);
    }

    private static ItemStack item(String name) throws ReflectiveOperationException {
        Class<?> item = Class.forName("net.minecraft.item.Item");
        return (ItemStack) Class.forName("net.minecraft.item.ItemStack").getConstructor(item)
                .newInstance(Class.forName("net.minecraft.init.Items").getField(name).get(null));
    }

    /** Matches a grid with this in the middle, or with anything there. */
    private static IRecipe recipe(final Field grid, final ItemStack middle, final ItemStack result) {
        return (IRecipe) java.lang.reflect.Proxy.newProxyInstance(FixesTest.class.getClassLoader(), new Class<?>[] {IRecipe.class},
                new java.lang.reflect.InvocationHandler() {
                    public Object invoke(Object proxy, java.lang.reflect.Method m, Object[] args) throws Throwable {
                        if (m.getName().equals("func_77569_a")) {
                            ItemStack in = ((ItemStack[]) grid.get(args[0]))[4];
                            return in != null && (middle == null || in.func_77969_a(middle));
                        }
                        return m.getName().equals("func_77572_b") ? result : null;
                    }
                });
    }

    private static long time(CraftingManager manager, InventoryCrafting inv, boolean cache) {
        FixesHooks.enabled = cache;
        manager.func_82787_a(inv, null);
        long start = System.nanoTime();
        for (int i = 0; i < 5000; i++) {
            manager.func_82787_a(inv, null);
        }
        return (System.nanoTime() - start) / 5000;
    }

    /** The OpenGL calls need a context: there from the first client tick on. */
    public static final class FirstTickTest {
        @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
        public void tick(net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent event) {
            net.minecraftforge.fml.common.FMLCommonHandler.instance().bus().unregister(this);
            try {
                if (!Boolean.getBoolean("m189test.officialForge")) {
                    swingWithHaste();
                }
                language();
                pictures();
            } catch (Throwable t) {
                System.out.println("[m189test] RESULT language FAIL " + t);
                t.printStackTrace();
            }
            LegacyGlTest.run();
        }
    }

    /** Patched bytecode is only verified when the class loads; some of these would otherwise first load in a world. */
    private static void patchedClassesLoad() {
        String[] names = {"net.minecraft.entity.item.EntityXPOrb", "net.minecraft.client.gui.GuiPlayerTabOverlay",
                "net.minecraft.client.renderer.EntityRenderer", "net.minecraft.client.renderer.InventoryEffectRenderer",
                "net.minecraft.client.gui.GuiNewChat", "net.minecraft.entity.EntityLivingBase", "net.minecraft.client.gui.GuiMainMenu",
                "net.minecraft.client.gui.GuiLanguage$List", "net.minecraft.item.ItemPotion", "net.minecraft.client.gui.FontRenderer",
                "net.minecraft.client.gui.spectator.PlayerMenuObject",
                "net.minecraft.client.gui.spectator.categories.TeleportToTeam$TeamSelectionObject"};
        StringBuilder failed = new StringBuilder();
        for (String name : names) {
            try {
                Class.forName(name, true, FixesTest.class.getClassLoader());
            } catch (Throwable t) {
                failed.append(' ').append(name).append(": ").append(t);
            }
        }
        System.out.println("[m189test] RESULT patched-classes-load " + (failed.length() == 0 ? "PASS " + names.length + " classes" : "FAIL" + failed));
    }

    private static void language() throws ReflectiveOperationException {
        Class<?> minecraftClass = Class.forName("net.minecraft.client.Minecraft");
        Object mc = minecraftClass.getMethod("func_71410_x").invoke(null);
        Object manager = minecraftClass.getMethod("func_135016_M").invoke(mc);
        Class<?> languageClass = Class.forName("net.minecraft.client.resources.Language");
        java.lang.reflect.Method code = languageClass.getMethod("func_135034_a");
        java.lang.reflect.Method select = manager.getClass().getMethod("func_135045_a", languageClass);
        java.lang.reflect.Method format = Class.forName("net.minecraft.client.resources.I18n").getMethod("func_135052_a", String.class, Object[].class);
        Object english = null, romanian = null;
        for (Object language : (java.util.Collection<?>) manager.getClass().getMethod("func_135040_d").invoke(manager)) {
            if ("en_US".equals(code.invoke(language))) {
                english = language;
            } else if ("ro_RO".equals(code.invoke(language))) {
                romanian = language;
            }
        }
        FixesHooks.localeStrings().put("m189test.injected", "kept");
        boolean optifine = FixesHooks.localeStrings().containsKey("of.options.quality");
        Object settings = minecraftClass.getField("field_71474_y").get(mc);
        java.lang.reflect.Field languageSetting = settings.getClass().getField("field_74363_ab");
        String original = (String) languageSetting.get(settings);
        select.invoke(manager, romanian);
        languageSetting.set(settings, "ro_RO");
        long start = System.nanoTime();
        FixesHooks.reloadLanguage(mc);
        long ms = (System.nanoTime() - start) / 1000000;
        String translated = (String) format.invoke(null, "gui.done", new Object[0]);
        String optifineRo = (String) format.invoke(null, "of.options.quality", new Object[0]);
        select.invoke(manager, english);
        languageSetting.set(settings, original);
        FixesHooks.reloadLanguage(mc);
        String back = (String) format.invoke(null, "gui.done", new Object[0]);
        String optifineEn = (String) format.invoke(null, "of.options.quality", new Object[0]);
        String injected = FixesHooks.localeStrings().remove("m189test.injected");
        boolean ok = !translated.equals(back) && back.equals("Done") && "kept".equals(injected)
                && (!optifine || optifineRo.equals("Calitate...") && optifineEn.equals("Quality..."));
        System.out.println("[m189test] RESULT language " + (ok ? "PASS" : "FAIL") + " ro_RO \"" + translated + "\", en_US \""
                + back + "\", OptiFine " + (optifine ? "\"" + optifineRo + "\" / \"" + optifineEn + "\"" : "absent")
                + ", mod string " + injected + ", reload " + ms + " ms");
    }

    private static void locale() {
        String language = java.util.Locale.getDefault(java.util.Locale.Category.FORMAT).getLanguage();
        String lower = "TITLE".toLowerCase();
        // 11:46 in the morning: with the narrow space of Java 20+ it is a box in the list of worlds.
        String date = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT,
                java.util.Locale.US).format(new java.util.Date(1798796760000L));
        boolean ok = lower.equals("title") && date.indexOf('\u202f') < 0 && String.format("%d", 12).equals("12");
        System.out.println("[m189test] RESULT locale " + (ok ? "PASS" : "FAIL") + " system=" + language
                + " \"TITLE\".toLowerCase()=\"" + lower + "\"; inventory 427/176 -> " + FixesHooks.inventoryLeft(160, 427, 176)
                + ", 480/176 -> " + FixesHooks.inventoryLeft(212, 480, 176));
    }

    /** A resource pack with an accented name in the code page of an old Windows, which newer Java does not open. */
    private static void oldZip() throws Exception {
        java.io.File file = java.io.File.createTempFile("m189test", ".zip");
        try {
            java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(file),
                    java.nio.charset.StandardCharsets.ISO_8859_1);
            for (String name : new String[] {"pack.mcmeta", "assets/minecraft/textures/K\u00f6pie.png"}) {
                out.putNextEntry(new java.util.zip.ZipEntry(name));
                out.closeEntry();
            }
            out.close();
            java.io.Closeable pack = (java.io.Closeable) Class.forName("net.minecraft.client.resources.FileResourcePack")
                    .getConstructor(java.io.File.class).newInstance(file);
            Object domains = pack.getClass().getMethod("func_110587_b").invoke(pack);
            pack.close();
            System.out.println("[m189test] RESULT old-zip " + (domains.toString().equals("[minecraft]") ? "PASS" : "FAIL") + " " + domains);
        } finally {
            file.delete();
        }
    }

    /** A file written by Java 8, which used the code page of the PC, and one of today. */
    private static void oldText() throws Exception {
        java.io.File file = java.io.File.createTempFile("m189test", ".txt");
        try {
            String got = "";
            for (String charset : new String[] {System.getProperty("native.encoding"), "UTF-8"}) {
                java.io.FileOutputStream out = new java.io.FileOutputStream(file);
                out.write("\u00a7bPack".getBytes(charset));
                out.close();
                java.io.BufferedReader in = new java.io.BufferedReader(new java.io.FileReader(file));
                got += in.readLine();
                in.close();
            }
            System.out.println("[m189test] RESULT old-text " + (got.equals("\u00a7bPack\u00a7bPack") ? "PASS" : "FAIL " + got.length()));
        } finally {
            file.delete();
        }
    }

    /** LWJGL 2's sound calls as the ModernSound mod makes them, on no device and on an open one. */
    private static void oldSound() {
        String got;
        try {
            boolean all = org.lwjgl.openal.ALC10.alcIsExtensionPresent(null, "ALC_ENUMERATE_ALL_EXT");
            org.lwjgl.openal.ALCdevice device = org.lwjgl.openal.ALC10.alcOpenDevice(null);
            java.nio.IntBuffer connected = org.lwjgl.BufferUtils.createIntBuffer(1);
            org.lwjgl.openal.ALC10.alcGetInteger(device, 787, connected);
            String name = org.lwjgl.openal.ALC10.alcGetString(device, 4115);
            boolean closed = device != null && org.lwjgl.openal.ALC10.alcCloseDevice(device);
            got = all && connected.get(0) == 1 && name != null && closed && org.lwjgl.openal.AL.getDevice() != device ? "PASS"
                    : "FAIL " + all + " " + connected.get(0) + " " + name + " " + closed;
        } catch (Throwable t) {
            got = "FAIL " + t;
        }
        System.out.println("[m189test] RESULT old-sound " + got);
    }

    /** Java's classes that call something modern189 replaces in mods: a local web server, as a login in the browser uses, and its statistics. And its shared threads. */
    private static void javaItself() {
        String got;
        try {
            Class.forName("dev.modern189.boot.ClientTweaks").getMethod("javaClass", String.class)
                    .invoke(null, "jdk.internal.misc.SharedSecrets"); // for the "Native" line OptiFine adds to F3
            Class.forName("com.sun.jndi.dns.DnsContextFactory"); // as Minecraft does for a server's name that leads to another port
            Class<?> type = Class.forName("com.sun.net.httpserver.HttpServer");
            Object server = type.getMethod("create", java.net.InetSocketAddress.class, int.class)
                    .invoke(null, new java.net.InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), 0), 0);
            type.getMethod("stop", int.class).invoke(server, 0);
            got = java.lang.management.ManagementFactory.getPlatformMBeanServer().getMBeanCount() > 5 ? "PASS" : "FAIL no statistics";
            final ClassLoader[] shared = new ClassLoader[1];
            java.util.concurrent.ForkJoinPool.commonPool().submit(new Runnable() {
                @Override
                public void run() {
                    shared[0] = Thread.currentThread().getContextClassLoader();
                }
            }).get();
            if (shared[0] != Thread.currentThread().getContextClassLoader()) {
                got = "FAIL a shared thread looks for classes in " + shared[0];
            }
        } catch (Throwable t) {
            got = "FAIL " + (t.getCause() == null ? t : t.getCause());
        }
        System.out.println("[m189test] RESULT java-itself " + got);
    }

    /** A field of the customized world's last page, on a system that writes 684,412. */
    private static void numberFields() throws Exception {
        java.util.Locale before = java.util.Locale.getDefault(java.util.Locale.Category.FORMAT);
        java.util.Locale.setDefault(java.util.Locale.Category.FORMAT, java.util.Locale.GERMANY);
        try {
            Class<?> screen = Class.forName("net.minecraft.client.gui.GuiCustomizeWorldScreen");
            java.lang.reflect.Method text = screen.getDeclaredMethod("func_175330_b", int.class, float.class);
            text.setAccessible(true);
            Object shown = text.invoke(screen.getConstructor(Class.forName("net.minecraft.client.gui.GuiScreen"), String.class)
                    .newInstance(null, ""), 132, 684.412f);
            System.out.println("[m189test] RESULT number-fields " + ("684.412".equals(shown) ? "PASS" : "FAIL") + " " + shown);
        } finally {
            java.util.Locale.setDefault(java.util.Locale.Category.FORMAT, before);
        }
    }

    private static void enchantmentLevels() {
        net.minecraft.enchantment.Enchantment sharpness = net.minecraft.enchantment.Enchantment.func_180305_b("sharpness");
        String five = sharpness.func_77316_c(5), fifteen = sharpness.func_77316_c(15);
        String potency = FixesHooks.enchantmentLevel("potion.potency.4"), inventory = FixesHooks.potionLevel("Speed", 5);
        boolean ok = five.endsWith(" V") && fifteen.endsWith(" XV")
                && potency.equals("V") && inventory.equals("Speed VI") && FixesHooks.potionLevel("Speed", 1).equals("Speed");
        System.out.println("[m189test] RESULT enchantment-levels " + (ok ? "PASS" : "FAIL") + " \"" + five + "\", \"" + fifteen
                + "\", potency.4 -> " + potency + ", amplifier 5 -> " + inventory);
    }

    private static void entityNaN() throws ReflectiveOperationException {
        Class<?> world = Class.forName("net.minecraft.world.World");
        Object pig = Class.forName("net.minecraft.entity.passive.EntityPig").getConstructor(world).newInstance(new Object[] {null});
        Class<?> living = Class.forName("net.minecraft.entity.EntityLivingBase");
        Class<?> source = Class.forName("net.minecraft.util.DamageSource");
        float before = (Float) living.getMethod("func_110143_aJ").invoke(pig);
        living.getMethod("func_70606_j", float.class).invoke(pig, Float.NaN);
        boolean hurt = (Boolean) living.getMethod("func_70097_a", source, float.class)
                .invoke(pig, source.getField("field_76377_j").get(null), Float.NaN);
        float after = (Float) living.getMethod("func_110143_aJ").invoke(pig);
        boolean ok = !hurt && after == before && !Float.isNaN(after);
        System.out.println("[m189test] RESULT entity-nan " + (ok ? "PASS" : "FAIL") + " health " + before + " -> " + after);
    }

    private static Object entity(String name) throws ReflectiveOperationException {
        return Class.forName(name).getConstructor(Class.forName("net.minecraft.world.World")).newInstance(new Object[] {null});
    }

    /** A slime keeps its health, and no side that touched a block comes back inside it. */
    private static void entitiesFromDisk() throws ReflectiveOperationException {
        Class<?> entity = Class.forName("net.minecraft.entity.Entity"), living = Class.forName("net.minecraft.entity.EntityLivingBase");
        Class<?> tagClass = Class.forName("net.minecraft.nbt.NBTTagCompound");
        java.lang.reflect.Method read = entity.getMethod("func_70020_e", tagClass), write = entity.getMethod("func_70109_d", tagClass);

        Object slime = entity("net.minecraft.entity.monster.EntitySlime");
        Object tag = tagClass.newInstance();
        write.invoke(slime, tag);
        tagClass.getMethod("func_74768_a", String.class, int.class).invoke(tag, "Size", 3);
        tagClass.getMethod("func_74776_a", String.class, float.class).invoke(tag, "HealF", 1f);
        read.invoke(slime, tag);
        float health = (Float) living.getMethod("func_110143_aJ").invoke(slime);

        Object creeper = entity("net.minecraft.entity.monster.EntityCreeper");
        java.lang.reflect.Method setPosition = entity.getMethod("func_70107_b", double.class, double.class, double.class);
        Field minX = Class.forName("net.minecraft.util.AxisAlignedBB").getField("field_72340_a");
        java.util.Random random = new java.util.Random(189);
        int inside = 0, left = 0;
        for (int wall = -5000; wall < 5000; wall++) {
            // Walks around, then up to the wall: the game moves both sides of the box and takes the middle as the position.
            double half = 0.6f / 2, low = wall + 3 - half, high = wall + 3 + half;
            for (int i = 0; i < 100; i++) {
                double step = (random.nextDouble() - 0.5) * 0.05;
                low += step;
                high += step;
            }
            double last = wall - low;
            low += last;
            high += last;
            if (low < wall) {
                continue;
            }
            setPosition.invoke(creeper, (low + high) / 2, 64.0, 0.0);
            inside += minX.getDouble(entity.getMethod("func_174813_aQ").invoke(creeper)) < wall ? 1 : 0;
            tag = tagClass.newInstance();
            write.invoke(creeper, tag);
            read.invoke(creeper, tag);
            left += minX.getDouble(entity.getMethod("func_174813_aQ").invoke(creeper)) < wall ? 1 : 0;
        }
        System.out.println("[m189test] RESULT entities-from-disk " + (health == 1 && inside > 0 && left == 0 ? "PASS" : "FAIL")
                + " slime health 1 -> " + health + ", creepers inside the wall they touch: " + inside + " -> " + left + " of 10000");
    }

    private static void swingWithHaste() throws ReflectiveOperationException {
        Object pig = entity("net.minecraft.entity.passive.EntityPig");
        Class<?> living = Class.forName("net.minecraft.entity.EntityLivingBase");
        @SuppressWarnings("unchecked")
        java.util.Map<Object, Object> effects = (java.util.Map<Object, Object>) field(living, "field_70713_bf").get(pig);
        effects.put(3, Class.forName("net.minecraft.potion.PotionEffect").getConstructor(int.class, int.class, int.class).newInstance(3, 600, 5));
        java.lang.reflect.Method update = living.getDeclaredMethod("func_82168_bl");
        update.setAccessible(true);
        Field progress = living.getField("field_70733_aJ");
        update.invoke(pig);
        float still = progress.getFloat(pig), highest = 0;
        living.getMethod("func_71038_i").invoke(pig);
        for (int i = 0; i < 4; i++) {
            update.invoke(pig);
            highest = Math.max(highest, progress.getFloat(pig));
        }
        System.out.println("[m189test] RESULT swing-with-haste " + (still == 0 && highest > 0 ? "PASS" : "FAIL")
                + " Haste VI: still " + still + ", swinging up to " + highest);
    }

    /** Two categories with one name: the keys of each stay together. */
    private static void keyCategories() throws ReflectiveOperationException {
        Field current = field(Class.forName("net.minecraft.client.resources.I18n"), "field_135054_a");
        Class<?> localeClass = Class.forName("net.minecraft.client.resources.Locale"), key = Class.forName("net.minecraft.client.settings.KeyBinding");
        Object before = current.get(null), locale = localeClass.newInstance();
        @SuppressWarnings("unchecked")
        java.util.Map<String, String> texts = (java.util.Map<String, String>) field(localeClass, "field_135032_a").get(locale);
        texts.put("m189.one", "Same");
        texts.put("m189.two", "Same");
        List<?> all = (List<?>) field(key, "field_74516_a").get(null);
        java.util.Set<?> categories = (java.util.Set<?>) field(key, "field_151473_c").get(null);
        List<Comparable<Object>> keys = new ArrayList<Comparable<Object>>();
        StringBuilder order = new StringBuilder();
        try {
            current.set(null, locale);
            for (String[] k : new String[][] {{"a", "m189.one"}, {"b", "m189.two"}, {"c", "m189.one"}, {"d", "m189.two"}}) {
                @SuppressWarnings("unchecked")
                Comparable<Object> made = (Comparable<Object>) key.getConstructor(String.class, int.class, String.class).newInstance(k[0], 0, k[1]);
                keys.add(made);
            }
            java.util.Collections.sort(keys);
            for (Object k : keys) {
                order.append(key.getMethod("func_151464_g").invoke(k));
            }
        } finally {
            current.set(null, before);
            all.removeAll(keys);
            categories.removeAll(java.util.Arrays.asList("m189.one", "m189.two"));
        }
        System.out.println("[m189test] RESULT key-categories " + ("acbd".equals(order.toString()) ? "PASS" : "FAIL") + " " + order);
    }

    /** Packets still waiting when a world was left are dropped; those of an open connection, and of a server, are not. */
    private static void packetsAfterLeaving() throws Exception {
        Class<?> minecraft = Class.forName("net.minecraft.client.Minecraft"), packets = Class.forName("net.minecraft.network.Packet");
        Class<?> manager = Class.forName("net.minecraft.network.NetworkManager"), play = Class.forName("net.minecraft.client.network.NetHandlerPlayClient");
        Class<?> server = Class.forName("net.minecraft.network.play.INetHandlerPlayServer"), any = Class.forName("net.minecraft.network.INetHandler");
        Class<?> listener = Class.forName("net.minecraft.util.IThreadListener");
        Field unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        unsafe.setAccessible(true);
        java.lang.reflect.Method allocate = unsafe.getType().getMethod("allocateInstance", Class.class);
        Field game = minecraft.getDeclaredField("field_71432_P"), channel = manager.getDeclaredField("field_150746_k");
        game.setAccessible(true);
        channel.setAccessible(true);
        Object before = game.get(null);
        final List<Runnable> waiting = new ArrayList<Runnable>();
        final int[] processed = {0};
        java.lang.reflect.InvocationHandler calls = new java.lang.reflect.InvocationHandler() {
            public Object invoke(Object proxy, java.lang.reflect.Method m, Object[] args) {
                if (m.getName().equals("func_148833_a")) {
                    processed[0]++;
                } else if (m.getName().equals("func_152344_a")) {
                    waiting.add((Runnable) args[0]);
                }
                return m.getReturnType() == boolean.class ? false : null;
            }
        };
        ClassLoader loader = FixesTest.class.getClassLoader();
        Object packet = java.lang.reflect.Proxy.newProxyInstance(loader, new Class<?>[] {packets}, calls);
        Object thread = java.lang.reflect.Proxy.newProxyInstance(loader, new Class<?>[] {listener}, calls);
        Object onServer = java.lang.reflect.Proxy.newProxyInstance(loader, new Class<?>[] {server}, calls);
        StringBuilder got = new StringBuilder();
        try {
            if (before == null) {
                game.set(null, allocate.invoke(unsafe.get(null), minecraft));
            }
            for (String state : new String[] {"open", "closed", "not connected yet", "server"}) {
                Object connection = allocate.invoke(unsafe.get(null), manager);
                if (state.equals("open") || state.equals("closed")) {
                    io.netty.channel.embedded.EmbeddedChannel c = new io.netty.channel.embedded.EmbeddedChannel(new io.netty.channel.ChannelInboundHandlerAdapter());
                    if (state.equals("closed")) {
                        c.close();
                    }
                    channel.set(connection, c);
                }
                Object handler = onServer;
                if (!state.equals("server")) {
                    handler = allocate.invoke(unsafe.get(null), play);
                    Field of = play.getDeclaredField("field_147302_e");
                    of.setAccessible(true);
                    of.set(handler, connection);
                }
                try {
                    Class.forName("net.minecraft.network.PacketThreadUtil").getMethod("func_180031_a", packets, any, listener).invoke(null, packet, handler, thread);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    // it stops the network's thread there
                }
                processed[0] = 0;
                waiting.remove(0).run();
                got.append(processed[0]);
            }
        } finally {
            game.set(null, before);
        }
        System.out.println("[m189test] RESULT packets-after-leaving " + ("1011".equals(got.toString()) ? "PASS" : "FAIL") + " " + got);
    }

    /** As TexFix does it: the list that is asked is empty and the picture, read again, has another one. */
    private static void pixelsAgain() throws Exception {
        Class<?> type = Class.forName("net.minecraft.client.renderer.texture.TextureAtlasSprite");
        java.lang.reflect.Constructor<?> make = type.getDeclaredConstructor(String.class);
        make.setAccessible(true);
        Object picture = make.newInstance("m189test:items/picture");
        List<int[][]> asked = new ArrayList<int[][]>(), other = new ArrayList<int[][]>();
        int[][] pixels = {{1}};
        other.add(pixels);
        type.getMethod("func_110968_a", List.class).invoke(picture, other);
        FixesHooks.class.getMethod("pixelsAgain", List.class, type).invoke(null, asked, picture);
        boolean has = asked.size() == 1 && asked.get(0) == pixels;
        asked.clear();
        boolean own = (Integer) type.getMethod("func_110970_k").invoke(picture) == 0;
        System.out.println("[m189test] RESULT pixels-again " + (has && own ? "PASS" : "FAIL") + " " + has + " " + own);
    }

    /** A picture goes to the graphics card whole, through an array of its own size. Needs OpenGL. */
    public static void pictures() throws Exception {
        java.lang.reflect.Method upload = Class.forName("net.minecraft.client.renderer.texture.TextureUtil").getMethod("func_110987_a", int.class, java.awt.image.BufferedImage.class);
        com.sun.management.ThreadMXBean memory = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        int wrong = 0;
        long most = 0;
        for (int[] size : new int[][] {{1, 1}, {16, 16}, {300, 7}, {7, 300}, {2049, 2050}}) {
            java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(size[0], size[1], java.awt.image.BufferedImage.TYPE_INT_ARGB);
            int[] drawn = ((java.awt.image.DataBufferInt) image.getRaster().getDataBuffer()).getData();
            for (int i = 0; i < drawn.length; i++) {
                drawn[i] = i * 0x9E3779B1 | 0xFF000000;
            }
            int texture = org.lwjgl.opengl.GL11.glGenTextures();
            upload.invoke(null, texture, image);
            long start = memory.getThreadAllocatedBytes(Thread.currentThread().getId());
            upload.invoke(null, texture, image);
            long used = memory.getThreadAllocatedBytes(Thread.currentThread().getId()) - start;
            if (drawn.length <= 2100) {
                most = Math.max(most, used);
            }
            java.nio.IntBuffer read = org.lwjgl.BufferUtils.createIntBuffer(drawn.length);
            org.lwjgl.opengl.GL11.glBindTexture(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, texture);
            org.lwjgl.opengl.GL11.glGetTexImage(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL12.GL_BGRA, org.lwjgl.opengl.GL12.GL_UNSIGNED_INT_8_8_8_8_REV, read);
            for (int i = 0; i < drawn.length; i++) {
                wrong += read.get(i) == drawn[i] ? 0 : 1;
            }
            org.lwjgl.opengl.GL11.glDeleteTextures(texture);
        }
        System.out.println("[m189test] RESULT pictures " + (wrong == 0 && most < 100000 ? "PASS" : "FAIL") + " " + wrong + " pixels wrong, up to "
                + most + " bytes for a small one");
    }

    /** A folder whose level.dat cannot be read is not given to a new world. */
    private static void damagedWorldKept() throws ReflectiveOperationException {
        Class<?> saves = Class.forName("net.minecraft.world.storage.ISaveFormat");
        Object damaged = java.lang.reflect.Proxy.newProxyInstance(FixesTest.class.getClassLoader(), new Class<?>[] {saves},
                new java.lang.reflect.InvocationHandler() {
                    public Object invoke(Object proxy, java.lang.reflect.Method m, Object[] args) {
                        return m.getName().equals("func_90033_f") ? (Object) "World".equals(args[0]) : null;
                    }
                });
        Object name = Class.forName("net.minecraft.client.gui.GuiCreateWorld").getMethod("func_146317_a", saves, String.class).invoke(null, damaged, "World");
        System.out.println("[m189test] RESULT damaged-world-kept " + ("World-".equals(name) ? "PASS" : "FAIL") + " new folder " + name);
    }

    private static void narrowText() {
        StringBuilder lines = new StringBuilder();
        for (String text = "\u00a7aHi you"; !text.isEmpty(); ) {
            int end = FixesHooks.lineLength(text.startsWith("\u00a7a") ? 2 : 0, text);
            lines.append(text, 0, end).append('|');
            text = end < text.length() ? text.substring(end + (text.charAt(end) == ' ' ? 1 : 0)) : "";
        }
        boolean ok = lines.toString().equals("\u00a7aH|i|y|o|u|") && FixesHooks.lineLength(3, "Hey you") == 3 && FixesHooks.lineLength(0, "\nHey") == 0;
        System.out.println("[m189test] RESULT narrow-text " + (ok ? "PASS" : "FAIL") + " " + lines.toString().replace("\u00a7", "&"));
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}

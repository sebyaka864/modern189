package m189test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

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
            locale();
            oldZip();
            oldText();
            javaItself();
            numberFields();
            patchedClassesLoad();
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT selftest FAIL " + t);
            t.printStackTrace();
        } finally {
            FixesHooks.enabled = true;
        }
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
                language();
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
                "net.minecraft.client.gui.GuiLanguage$List", "net.minecraft.item.ItemPotion"};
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

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}

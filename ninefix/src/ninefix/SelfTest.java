package ninefix;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;

/** With -Dninefix.selftest=true: every cached answer must equal the vanilla answer, for every recipe. */
final class SelfTest {
    private SelfTest() {}

    static void run() {
        try {
            furnace();
            crafting();
            enchantmentLevels();
            entityNaN();
            locale();
            patchedClassesLoad();
            smoothScrolling();
            net.minecraftforge.fml.common.FMLCommonHandler.instance().bus().register(new ChatTest());
            WorldTest.register();
        } catch (Throwable t) {
            System.out.println("[ninefix] RESULT selftest FAIL " + t);
            t.printStackTrace();
        } finally {
            Hooks.enabled = true;
        }
    }

    private static void furnace() {
        FurnaceRecipes recipes = FurnaceRecipes.func_77602_a();
        List<ItemStack> inputs = new ArrayList<ItemStack>(recipes.func_77599_b().keySet());
        int bad = 0;
        for (ItemStack input : inputs) {
            Hooks.enabled = false;
            ItemStack vanilla = recipes.func_151395_a(input);
            Hooks.enabled = true;
            if (recipes.func_151395_a(input) != vanilla || recipes.func_151395_a(input) != vanilla) {
                bad++;
            }
        }
        ItemStack last = inputs.get(inputs.size() - 1);
        long off = time(recipes, last, false), on = time(recipes, last, true);
        System.out.println("[ninefix] RESULT furnace-cache " + (bad == 0 ? "PASS" : "FAIL") + " " + inputs.size()
                + " recipes, " + bad + " different; lookup " + off + " ns -> " + on + " ns");
    }

    private static long time(FurnaceRecipes recipes, ItemStack input, boolean cache) {
        Hooks.enabled = cache;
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
            if (!(recipe instanceof ShapedRecipes)) {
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
            Hooks.enabled = false;
            ItemStack vanilla = manager.func_82787_a(inv, null);
            Hooks.enabled = true;
            ItemStack first = manager.func_82787_a(inv, null), second = manager.func_82787_a(inv, null);
            if (!ItemStack.func_77989_b(vanilla, first) || !ItemStack.func_77989_b(vanilla, second)) {
                bad++;
            }
            checked++;
            lastInv = inv;
        }
        long off = time(manager, lastInv, false), on = time(manager, lastInv, true);
        System.out.println("[ninefix] RESULT crafting-cache " + (bad == 0 && checked > 0 ? "PASS" : "FAIL") + " "
                + checked + " shaped recipes, " + bad + " different; lookup " + off + " ns -> " + on + " ns");
    }

    private static long time(CraftingManager manager, InventoryCrafting inv, boolean cache) {
        Hooks.enabled = cache;
        manager.func_82787_a(inv, null);
        long start = System.nanoTime();
        for (int i = 0; i < 5000; i++) {
            manager.func_82787_a(inv, null);
        }
        return (System.nanoTime() - start) / 5000;
    }

    /** GuiNewChat needs the in-game GUI, which exists only from the first client tick on. */
    public static final class ChatTest {
        @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
        public void tick(net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent event) {
            net.minecraftforge.fml.common.FMLCommonHandler.instance().bus().unregister(this);
            try {
                language();
            } catch (Throwable t) {
                System.out.println("[ninefix] RESULT language FAIL " + t);
                t.printStackTrace();
            }
            try {
                chat();
            } catch (Throwable t) {
                System.out.println("[ninefix] RESULT chat FAIL " + t);
                t.printStackTrace();
            }
            try {
                configScreen();
            } catch (Throwable t) {
                System.out.println("[ninefix] RESULT config-screen FAIL " + t);
                t.printStackTrace();
            }
        }
    }

    private static void configScreen() throws Exception {
        Class<?> minecraft = Class.forName("net.minecraft.client.Minecraft");
        Class<?> guiScreen = Class.forName("net.minecraft.client.gui.GuiScreen");
        Object mc = minecraft.getMethod("func_71410_x").invoke(null);
        net.minecraftforge.fml.client.IModGuiFactory factory = net.minecraftforge.fml.client.FMLClientHandler.instance()
                .getGuiFactoryFor(net.minecraftforge.fml.common.Loader.instance().getIndexedModList().get("ninefix"));
        Class<?> screenClass = factory.mainConfigGuiClass();
        Object screen = screenClass.getConstructor(guiScreen).newInstance(new Object[] {null});
        java.lang.reflect.Method display = minecraft.getMethod("func_147108_a", guiScreen);
        display.invoke(mc, screen);
        screen.getClass().getMethod("func_73863_a", int.class, int.class, float.class).invoke(screen, 0, 0, 0f);
        boolean open = minecraft.getField("field_71462_r").get(mc) == screen;
        int rows = ConfigGui.shownCount();
        String off = ConfigGui.saveForTest("xpOrbClumping", Boolean.FALSE);
        String on = ConfigGui.saveForTest("xpOrbClumping", Boolean.TRUE);
        display.invoke(mc, (Object) null);
        boolean ok = open && rows == Config.OPTIONS.length + 1 && "false".equals(off) && "true".equals(on);
        System.out.println("[ninefix] RESULT config-screen " + (ok ? "PASS" : "FAIL") + " " + screenClass.getSimpleName()
                + " open: " + open + ", " + rows + " options, xpOrbClumping saved as " + off + " then " + on);
    }

    private static void chat() throws ReflectiveOperationException {
        Class<?> minecraft = Class.forName("net.minecraft.client.Minecraft");
        Object chat = Class.forName("net.minecraft.client.gui.GuiNewChat").getConstructor(minecraft)
                .newInstance(minecraft.getMethod("func_71410_x").invoke(null));
        Class<?> component = Class.forName("net.minecraft.util.IChatComponent");
        java.lang.reflect.Constructor<?> text = Class.forName("net.minecraft.util.ChatComponentText").getConstructor(String.class);
        java.lang.reflect.Method print = chat.getClass().getMethod("func_146227_a", component);
        Field linesField = chat.getClass().getDeclaredField("field_146252_h");
        linesField.setAccessible(true);
        java.util.List<?> lines = (java.util.List<?>) linesField.get(chat);
        print.invoke(chat, text.newInstance("ninefix chat test"));
        print.invoke(chat, text.newInstance("ninefix chat test"));
        print.invoke(chat, text.newInstance("ninefix chat test"));
        print.invoke(chat, text.newInstance("ninefix other line"));
        int shown = lines.size();
        String repeated = shown > 1 ? String.valueOf(lines.get(1).getClass().getMethod("func_151461_a").invoke(lines.get(1))) : "";
        for (int i = 0; i < Config.CHAT_LINES + 50; i++) {
            print.invoke(chat, text.newInstance("ninefix filler " + i));
        }
        int kept = lines.size();
        boolean compactOk = !Config.COMPACT_CHAT || shown == 2 && repeated.contains("(3)");
        boolean linesOk = kept == Config.CHAT_LINES;
        System.out.println("[ninefix] RESULT chat " + (compactOk && linesOk ? "PASS" : "FAIL") + " 3 repeats + 1 other -> "
                + shown + " lines, \"" + repeated + "\"; history " + kept + "/" + Config.CHAT_LINES);
    }

    /** Patched bytecode is only verified when the class loads; some of these would otherwise first load in a world. */
    private static void patchedClassesLoad() {
        String[] names = {"net.minecraft.entity.item.EntityXPOrb", "net.minecraft.client.gui.GuiPlayerTabOverlay",
                "net.minecraft.client.renderer.EntityRenderer", "net.minecraft.client.renderer.InventoryEffectRenderer",
                "net.minecraft.client.gui.GuiNewChat", "net.minecraft.entity.EntityLivingBase", "net.minecraft.client.gui.GuiSlot",
                "net.minecraft.client.gui.GuiLanguage$List", "net.minecraft.item.ItemPotion"};
        StringBuilder failed = new StringBuilder();
        for (String name : names) {
            try {
                Class.forName(name, true, SelfTest.class.getClassLoader());
            } catch (Throwable t) {
                failed.append(' ').append(name).append(": ").append(t);
            }
        }
        System.out.println("[ninefix] RESULT patched-classes-load " + (failed.length() == 0 ? "PASS " + names.length + " classes" : "FAIL" + failed));
    }

    private static void smoothScrolling() throws InterruptedException {
        Object slot = new Object();
        float shown = 0;
        Hooks.scrollWheel(slot, 30, shown);
        StringBuilder path = new StringBuilder();
        boolean increasing = true;
        for (int frame = 0; frame < 40 && shown != 30; frame++) {
            Thread.sleep(16);
            float next = Hooks.scrollFrame(slot, shown);
            increasing &= next >= shown;
            shown = next;
            if (frame < 5) {
                path.append(Math.round(shown)).append(' ');
            }
        }
        Hooks.scrollWheel(slot, 60, shown);
        float dragged = Hooks.scrollFrame(slot, 5);
        float afterDrag = Hooks.scrollFrame(slot, dragged);
        boolean ok = increasing && shown == 30 && dragged == 5 && afterDrag == 5;
        System.out.println("[ninefix] RESULT smooth-scrolling " + (ok ? "PASS" : "FAIL") + " 0 -> 30: " + path + "... "
                + shown + "; drag to 5 stops the animation: " + afterDrag);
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
        Hooks.localeStrings().put("ninefix.test.injected", "kept");
        boolean optifine = Hooks.localeStrings().containsKey("of.options.quality");
        Object settings = minecraftClass.getField("field_71474_y").get(mc);
        java.lang.reflect.Field languageSetting = settings.getClass().getField("field_74363_ab");
        String original = (String) languageSetting.get(settings);
        select.invoke(manager, romanian);
        languageSetting.set(settings, "ro_RO");
        long start = System.nanoTime();
        Hooks.reloadLanguage(mc);
        long ms = (System.nanoTime() - start) / 1000000;
        String translated = (String) format.invoke(null, "gui.done", new Object[0]);
        String optifineRo = (String) format.invoke(null, "of.options.quality", new Object[0]);
        select.invoke(manager, english);
        languageSetting.set(settings, original);
        Hooks.reloadLanguage(mc);
        String back = (String) format.invoke(null, "gui.done", new Object[0]);
        String optifineEn = (String) format.invoke(null, "of.options.quality", new Object[0]);
        String injected = Hooks.localeStrings().remove("ninefix.test.injected");
        boolean ok = !translated.equals(back) && back.equals("Done") && "kept".equals(injected)
                && (!optifine || optifineRo.equals("Calitate...") && optifineEn.equals("Quality..."));
        System.out.println("[ninefix] RESULT language " + (ok ? "PASS" : "FAIL") + " ro_RO \"" + translated + "\", en_US \""
                + back + "\", OptiFine " + (optifine ? "\"" + optifineRo + "\" / \"" + optifineEn + "\"" : "absent")
                + ", mod string " + injected + ", reload " + ms + " ms");
    }

    private static void locale() {
        String language = java.util.Locale.getDefault(java.util.Locale.Category.FORMAT).getLanguage();
        String lower = "TITLE".toLowerCase();
        boolean ok = !Config.LOCALE_FIX || lower.equals("title");
        System.out.println("[ninefix] RESULT locale " + (ok ? "PASS" : "FAIL") + " system=" + language
                + " \"TITLE\".toLowerCase()=\"" + lower + "\"; inventory 427/176 -> " + Hooks.inventoryLeft(160, 427, 176)
                + ", 480/176 -> " + Hooks.inventoryLeft(212, 480, 176));
    }

    private static void enchantmentLevels() {
        net.minecraft.enchantment.Enchantment sharpness = net.minecraft.enchantment.Enchantment.func_180305_b("sharpness");
        String five = sharpness.func_77316_c(5), fifteen = sharpness.func_77316_c(15);
        String potency = Hooks.enchantmentLevel("potion.potency.4"), inventory = Hooks.potionLevel("Speed", 5);
        boolean ok = (!Config.ENCHANTMENT_LEVELS || five.endsWith(" V") && fifteen.endsWith(" XV"))
                && potency.equals("V") && inventory.equals("Speed VI") && Hooks.potionLevel("Speed", 1).equals("Speed");
        System.out.println("[ninefix] RESULT enchantment-levels " + (ok ? "PASS" : "FAIL") + " \"" + five + "\", \"" + fifteen
                + "\", potency.4 -> " + potency + ", amplifier 5 -> " + inventory);
    }

    private static void entityNaN() throws ReflectiveOperationException {
        if (!Config.ENTITY_NAN) {
            return;
        }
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
        System.out.println("[ninefix] RESULT entity-nan " + (ok ? "PASS" : "FAIL") + " health " + before + " -> " + after);
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}

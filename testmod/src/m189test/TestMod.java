package m189test;

import java.util.Arrays;

import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/** Smoke test for the Java 25 fixes: exercises EnumHelper like real mods do. Results go to the log. */
@Mod(modid = "m189test", name = "modern189 smoke test", version = "1")
public class TestMod {
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        check("addCreatureAttribute", () -> (Enum<?>) (Object) EnumHelper.addCreatureAttribute("M189_ATTR"));
        // ToolMaterial(harvestLevel, maxUses, efficiency, damage, enchantability): constructor must really run.
        check("addToolMaterial", () -> (Enum<?>) (Object) EnumHelper.addToolMaterial("M189_TOOL", 3, 1234, 7.5f, 2.0f, 15));
        // Log4Shell: these must appear literally in the log (no lookup, no JNDI connection attempt).
        // 127.0.0.1:1 is a closed local port, so even a vulnerable logger would contact nothing outside.
        event.getModLog().info("[m189test] LOG4SHELL-PROBE ${jndi:ldap://127.0.0.1:1/m189} ${java:version}");
        guava17();
        JavaCompatTests.runAll();
        Bench.install();
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        NetworkTest.run();
        ScreenshotTest.register();
        ConfigScreenTest.register();
        ScreenTweaksTest.register();
        FixesTest.run();
        WorldTest.register();
    }

    /**
     * The screen tests minimize the window, switch fullscreen and reload the options; a world joined without focus
     * would open the pause menu and stop the integrated server under the world tests.
     */
    static void noPauseOnLostFocus() {
        try {
            Object mc = Class.forName("net.minecraft.client.Minecraft").getMethod("func_71410_x").invoke(null);
            Object settings = mc.getClass().getField("field_71474_y").get(mc);
            settings.getClass().getField("field_82881_y").setBoolean(settings, false);
        } catch (ReflectiveOperationException e) {
            System.out.println("[m189test] pause on lost focus left on: " + e);
        }
    }

    /** Guava 17 APIs that modern Guava removed; this mod is compiled against Guava 17 like real 1.8.9 mods. */
    @SuppressWarnings("deprecation")
    private static void guava17() {
        try {
            String s = com.google.common.base.Objects.toStringHelper(TestMod.class).add("x", 1).toString();
            Object first = com.google.common.base.Objects.firstNonNull(null, "ok");
            boolean letter = com.google.common.base.CharMatcher.JAVA_LETTER_OR_DIGIT.matches('a')
                    && com.google.common.base.CharMatcher.WHITESPACE.matches(' ');
            final String[] got = {null};
            com.google.common.util.concurrent.Futures.addCallback(
                    com.google.common.util.concurrent.Futures.immediateFuture("cb"),
                    new com.google.common.util.concurrent.FutureCallback<String>() {
                        public void onSuccess(String v) { got[0] = v; }
                        public void onFailure(Throwable t) { got[0] = "fail"; }
                    });
            Exception failure = null;
            try {
                com.google.common.util.concurrent.Futures.immediateFailedCheckedFuture(new java.io.IOException("x")).checkedGet();
            } catch (Exception e) {
                failure = e;
            }
            boolean ok = s.equals("TestMod{x=1}") && "ok".equals(first) && letter && "cb".equals(got[0])
                    && failure instanceof java.io.IOException;
            System.out.println("[m189test] guava17 " + s + " " + first + " " + letter + " " + got[0] + " " + failure);
            System.out.println("[m189test] RESULT guava17 " + (ok ? "PASS" : "FAIL"));
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT guava17 FAIL " + t);
            t.printStackTrace();
        }
    }

    interface Maker {
        Enum<?> make() throws Exception;
    }

    private static void check(String what, Maker maker) {
        try {
            Enum<?> e = maker.make();
            Class<?> c = e.getDeclaringClass();
            Object[] all = c.getEnumConstants();
            boolean listed = Arrays.asList(all).contains(e);
            @SuppressWarnings({"unchecked", "rawtypes"})
            Enum<?> byName = Enum.valueOf((Class) c, e.name());
            System.out.println("[m189test] " + what + " -> " + e.name() + " ordinal=" + e.ordinal()
                    + " inValues=" + listed + " valueOfOk=" + (byName == e) + " total=" + all.length
                    + " fields=" + describe(e));
            System.out.println("[m189test] RESULT " + what + " " + (listed && byName == e ? "PASS" : "FAIL"));
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT " + what + " FAIL " + t);
            t.printStackTrace();
        }
    }

    private static String describe(Object o) throws IllegalAccessException {
        StringBuilder sb = new StringBuilder("{");
        for (java.lang.reflect.Field f : o.getClass().getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
            f.setAccessible(true);
            sb.append(f.getName()).append('=').append(f.get(o)).append(' ');
        }
        return sb.append('}').toString();
    }
}

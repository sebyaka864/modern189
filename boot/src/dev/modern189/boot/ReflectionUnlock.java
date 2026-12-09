package dev.modern189.boot;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.util.HashMap;
import java.util.Map;

/**
 * Gives old mods the reflective freedom they had on Java 8 (same idea as Cleanroom's ImagineBreaker):
 * <ul>
 *   <li>every package of every JDK module is opened to everyone, so setAccessible(true) works again
 *       without a wall of --add-opens flags;</li>
 *   <li>the JDK's reflection filters are emptied, so hidden members such as Field.modifiers can be
 *       found again (the "remove final" hack; the actual write is made to work by Hooks.fieldSet*).</li>
 * </ul>
 */
final class ReflectionUnlock {
    private ReflectionUnlock() {}

    static void run() {
        MethodHandles.Lookup trusted = FinalFields.trustedLookup();
        int opened = 0;
        try {
            MethodHandle addOpens = trusted.findVirtual(Module.class, "implAddOpens",
                    MethodType.methodType(void.class, String.class));
            for (Module m : ModuleLayer.boot().modules()) {
                for (String pkg : m.getPackages()) {
                    addOpens.invokeExact(m, pkg);
                    opened++;
                }
            }
        } catch (Throwable t) {
            System.err.println("[modern189] could not open JDK modules: " + t);
        }
        try {
            Class<?> reflection = Class.forName("jdk.internal.reflect.Reflection");
            for (String name : new String[] {"fieldFilterMap", "methodFilterMap"}) {
                VarHandle vh = trusted.findStaticVarHandle(reflection, name, Map.class);
                vh.setVolatile(new HashMap<>());
            }
        } catch (Throwable t) {
            System.err.println("[modern189] could not clear reflection filters: " + t);
        }
        System.out.println("[modern189] reflection unlocked (" + opened + " JDK packages opened)");
    }
}

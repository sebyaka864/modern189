package m189test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.URLClassLoader;

/**
 * Java 8 idioms found in real 1.8.9 mods that break on modern Java. Written exactly the way the
 * old mods wrote them; compiled with --release 8 (plus stubs for the removed sun.* classes).
 */
final class JavaCompatTests {
    private JavaCompatTests() {}

    static final class Holder {
        static final String VALUE = new String("old"); // not a compile-time constant: not inlined
        static final int NUMBER = Integer.parseInt("1");
        final String instance = new String("old");
    }

    private int own = 1;

    interface Test {
        boolean run() throws Throwable;
    }

    static void runAll() {
        test("removeFinalStatic", () -> {
            Field f = Holder.class.getDeclaredField("VALUE");
            f.setAccessible(true);
            Field modifiers = Field.class.getDeclaredField("modifiers");
            modifiers.setAccessible(true);
            modifiers.setInt(f, f.getModifiers() & ~Modifier.FINAL);
            f.set(null, "new");
            return "new".equals(Holder.VALUE);
        });
        test("removeFinalStaticInt", () -> {
            Field f = Holder.class.getDeclaredField("NUMBER");
            f.setAccessible(true);
            Field modifiers = Field.class.getDeclaredField("modifiers");
            modifiers.setAccessible(true);
            modifiers.setInt(f, f.getModifiers() & ~Modifier.FINAL);
            f.setInt(null, 42);
            return Holder.NUMBER == 42;
        });
        test("finalInstanceField", () -> {
            Holder h = new Holder();
            Field f = Holder.class.getDeclaredField("instance");
            f.setAccessible(true);
            f.set(h, "new");
            return "new".equals(h.instance);
        });
        test("ownPrivateField", () -> {
            // A class may write its own fields without setAccessible, and no other class's.
            JavaCompatTests t = new JavaCompatTests();
            Field f = JavaCompatTests.class.getDeclaredField("own");
            f.set(t, 2);
            boolean first = t.own == 2;
            f.setInt(t, 3);
            return first && t.own == 3 && Caller.refused(f, t) && t.own == 3;
        });
        test("setAccessibleJdkInternals", () -> {
            // java.util.concurrent is not in launch.ps1's --add-opens list: only ReflectionUnlock opens it
            java.util.concurrent.ConcurrentHashMap<String, String> map = new java.util.concurrent.ConcurrentHashMap<String, String>();
            map.put("a", "b");
            Field f = java.util.concurrent.ConcurrentHashMap.class.getDeclaredField("table");
            f.setAccessible(true);
            return f.get(map) != null;
        });
        test("systemClassLoaderIsURLClassLoader", () -> {
            URLClassLoader l = (URLClassLoader) ClassLoader.getSystemClassLoader();
            return l.getURLs().length > 0;
        });
        test("sunMiscBase64", () -> {
            String enc = new sun.misc.BASE64Encoder().encode("modern189".getBytes("UTF-8"));
            byte[] dec = new sun.misc.BASE64Decoder().decodeBuffer(enc);
            return enc.equals("bW9kZXJuMTg5") && new String(dec, "UTF-8").equals("modern189");
        });
        test("jaxbDatatypeConverter", () -> {
            String hex = javax.xml.bind.DatatypeConverter.printHexBinary(new byte[] {(byte) 0xCA, (byte) 0xFE});
            return hex.equals("CAFE") && javax.xml.bind.DatatypeConverter.parseHexBinary("cafe")[1] == (byte) 0xFE;
        });
        test("sunReflectGetCallerClass", () -> Caller.whoCalledMe() == JavaCompatTests.class);
        test("threadStop", () -> {
            Thread t = new Thread(() -> {
                try {
                    Thread.sleep(60_000);
                } catch (InterruptedException ignored) {
                }
            });
            t.start();
            t.stop();
            t.join(5_000);
            return !t.isAlive();
        });
    }

    static final class Caller {
        static boolean refused(Field f, Object target) {
            try {
                f.set(target, 9);
                return false;
            } catch (IllegalAccessException e) {
                return true;
            }
        }

        static Class<?> whoCalledMe() {
            return sun.reflect.Reflection.getCallerClass(2);
        }
    }

    private static void test(String name, Test t) {
        try {
            System.out.println("[m189test] RESULT " + name + " " + (t.run() ? "PASS" : "FAIL"));
        } catch (Throwable e) {
            System.out.println("[m189test] RESULT " + name + " FAIL " + e);
            e.printStackTrace();
        }
    }
}

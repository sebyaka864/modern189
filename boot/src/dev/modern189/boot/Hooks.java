package dev.modern189.boot;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.util.jar.JarEntry;
import java.util.jar.JarInputStream;
import java.util.jar.JarOutputStream;

/** Static replacements that patched game/Forge code calls into. Loaded once, by the app class loader. */
public final class Hooks {
    private Hooks() {}

    /** The last class's Utf8 constants: FML's transformers hand the same array on when they leave a class as it is. */
    private static volatile Object[] lastPool = new Object[2];

    private static java.util.Set<String> pool(byte[] bytes) {
        Object[] last = lastPool;
        if (last[0] == bytes) {
            @SuppressWarnings("unchecked")
            java.util.Set<String> cached = (java.util.Set<String>) last[1];
            return cached;
        }
        String[] utf8 = bytes == null ? null : ConstantPool.utf8(bytes);
        java.util.Set<String> set = utf8 == null ? null : new java.util.HashSet<>(java.util.Arrays.asList(utf8));
        lastPool = new Object[] {bytes, set};
        return set;
    }

    /*
     * FML's SideTransformer, EventSubscriberTransformer and TerminalTransformer read and rewrite every class, but each
     * only changes classes naming what it looks for. Without that name in the constant pool the class is handed on as
     * it is, which is what the transformer would have produced, minus a full ASM read and write.
     */

    public static boolean noSideOnly(byte[] bytes) {
        java.util.Set<String> pool = pool(bytes);
        return pool != null && !pool.contains("Lnet/minecraftforge/fml/relauncher/SideOnly;");
    }

    public static boolean noSubscribeEvent(byte[] bytes) {
        java.util.Set<String> pool = pool(bytes);
        return pool != null && !pool.contains("Lnet/minecraftforge/fml/common/eventhandler/SubscribeEvent;");
    }

    public static boolean noExit(byte[] bytes) {
        java.util.Set<String> pool = pool(bytes);
        return pool != null && !pool.contains("exit") && !pool.contains("halt");
    }

    /**
     * Replacement for Pack200.Unpacker.unpack(InputStream, JarOutputStream).
     *
     * The commons-compress unpacker only writes its output when its stream is closed, while callers
     * written for the JDK unpacker (Forge's ClassPatchManager) read the result without closing it.
     * We unpack completely into a private jar, then copy the entries into the caller's stream.
     * It also closes System.out on the way, so it runs with a guarded System.out.
     */
    /**
     * GL11.glGetString, or a note when no OpenGL context is current on this thread. LWJGL as the game loaded it (the
     * client thread's context loader): another copy of the class would have no context and abort the JVM.
     */
    public static String glGetString(int name) {
        try {
            ClassLoader lwjgl = Thread.currentThread().getContextClassLoader();
            Class.forName("org.lwjgl.opengl.GL", true, lwjgl).getMethod("getCapabilities").invoke(null);
            return (String) Class.forName("org.lwjgl.opengl.GL11", true, lwjgl).getMethod("glGetString", int.class).invoke(null, name);
        } catch (Throwable t) {
            return "(no OpenGL context)";
        }
    }

    public static void unpackPack200(Object unpacker, InputStream in, JarOutputStream out) throws Throwable {
        ByteArrayOutputStream tmp = new ByteArrayOutputStream(1 << 20);
        PrintStream realOut = System.out;
        System.setOut(new PrintStream(new FilterOutputStream(realOut) {
            @Override
            public void close() throws java.io.IOException {
                flush();
            }
        }, true));
        try (JarOutputStream jos = new JarOutputStream(tmp)) {
            Class<?> api = Class.forName("org.apache.commons.compress.java.util.jar.Pack200$Unpacker", false,
                    unpacker.getClass().getClassLoader());
            // commons-compress unwraps FilterInputStreams by reflection to reach the "real" source,
            // which skips decompressing wrappers such as Forge's LzmaInputStream. Hand it plain bytes.
            InputStream plain = new ByteArrayInputStream(in.readAllBytes());
            api.getMethod("unpack", InputStream.class, JarOutputStream.class).invoke(unpacker, plain, jos);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        } finally {
            System.setOut(realOut);
        }
        try (JarInputStream jis = new JarInputStream(new ByteArrayInputStream(tmp.toByteArray()))) {
            if (jis.getManifest() != null) {
                out.putNextEntry(new JarEntry("META-INF/MANIFEST.MF"));
                jis.getManifest().write(out);
                out.closeEntry();
            }
            for (JarEntry e; (e = jis.getNextJarEntry()) != null; ) {
                JarEntry copy = new JarEntry(e.getName());
                copy.setTime(e.getTime());
                out.putNextEntry(copy);
                jis.transferTo(out);
                out.closeEntry();
            }
        }
        out.flush();
    }

    /**
     * Replaces the two Method.invoke calls in apply() of Forge's ObjectHolderRef and ItemStackHolderRef:
     * newFieldAccessor.invoke(reflectionFactory, [field, false]) -> we return the Field itself;
     * fieldAccessorSet.invoke(accessor, [null, value])            -> we write the static final field.
     */
    public static Object objectHolderInvoke(Object method, Object target, Object[] args) {
        if (target instanceof java.lang.reflect.Field f) {
            FinalFields.set(f, args[0], args[1]);
            return null;
        }
        if (args != null && args.length == 2 && args[0] instanceof java.lang.reflect.Field f) {
            return f;
        }
        throw new IllegalStateException("modern189: unexpected ObjectHolderRef reflective call");
    }

    // ---- Forge EnumHelper (used by mods for armor/tool materials, creature types, ...) ----

    /** EnumHelper.makeEnum: run the enum's real constructor (String name, int ordinal, params...). */
    public static Enum<?> enumMake(Class<?> enumClass, String name, int ordinal, Class<?>[] paramTypes, Object[] values)
            throws Throwable {
        int n = paramTypes == null ? 0 : paramTypes.length;
        Class<?>[] types = new Class<?>[n + 2];
        Object[] args = new Object[n + 2];
        types[0] = String.class;
        types[1] = int.class;
        args[0] = name;
        args[1] = ordinal;
        for (int i = 0; i < n; i++) {
            types[i + 2] = paramTypes[i];
            args[i + 2] = values[i];
        }
        java.lang.invoke.MethodHandle ctor = FinalFields.trustedLookup()
                .findConstructor(enumClass, java.lang.invoke.MethodType.methodType(void.class, types));
        return (Enum<?>) ctor.invokeWithArguments(args);
    }

    /** EnumHelper.setFailsafeFieldValue: write a (possibly static final) field. */
    public static void setFailsafeFieldValue(java.lang.reflect.Field field, Object target, Object value) {
        FinalFields.set(field, target, value);
    }

    /** EnumHelper.cleanEnumCache: drop Class's cached enum constants so values()/valueOf() see additions. */
    public static void cleanEnumCache(Class<?> enumClass) {
        FinalFields.setHidden(Class.class, "enumConstants", enumClass, null);
        FinalFields.setHidden(Class.class, "enumConstantDirectory", enumClass, null);
    }

    /**
     * Used by FML's ModClassLoader.isDefaultLibrary: classpath jars under a libraries/ folder (ours or a
     * launcher's), other than Forge itself, and our shims never contain mods, so FML need not scan them.
     */
    public static boolean isKnownLibrary(java.io.File f) {
        String p = f.getAbsolutePath().replace('\\', '/');
        if (p.contains("/libraries/")) {
            return !p.contains("/net/minecraftforge/forge/");
        }
        String n = f.getName();
        return n.startsWith("boot") || n.startsWith("lwjgl2shim") || n.startsWith("log4jshim") || n.startsWith("guavashim")
                || n.startsWith("fmlplugin");
    }

    /**
     * Mixin 0.7's ASM refuses class files newer than Java 8, and the JDK's own classes it looks into (a mixin calling
     * Thread.currentThread()) are Java 25 ones. It only reads them, so a copy marked Java 8 is enough.
     */
    public static byte[] legacyClassBytes(byte[] bytes) {
        if (bytes == null || bytes.length < 8 || ((bytes[6] & 0xff) << 8 | (bytes[7] & 0xff)) <= 52) {
            return bytes;
        }
        byte[] copy = bytes.clone();
        copy[6] = 0;
        copy[7] = 52;
        return copy;
    }

    /** Java 18+ refuses to install a SecurityManager; ignore the request. */

    public static void setSecurityManager(SecurityManager sm) {
        System.out.println("[modern189] ignored setSecurityManager(" + (sm == null ? "null" : sm.getClass().getName()) + ")");
    }
}

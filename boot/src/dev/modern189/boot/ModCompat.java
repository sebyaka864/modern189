package dev.modern189.boot;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.security.ProtectionDomain;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Replacements for Java 8 behaviour that mods rely on, wired in by {@link MethodRedirects}
 * (our counterpart of Cleanroom's Fugue). Every method here is called from rewritten mod code.
 */
public final class ModCompat {
    private ModCompat() {}

    // Java 20+ puts a narrow no-break space before AM and PM, which Minecraft's font draws as a box. The same format
    // still reads the date back with a plain space; without the direction marks of Arabic dates it would not.

    public static String date(java.text.DateFormat format, java.util.Date date) {
        return format.format(date).replace('\u202f', ' ');
    }

    /** The date of a world in the list, only ever shown: its direction marks would be boxes too. */
    public static String shownDate(java.text.DateFormat format, java.util.Date date) {
        return date(format, date).replaceAll("[\u200e\u200f\u061c]", "");
    }

    public static String date(java.text.SimpleDateFormat format, java.util.Date date) {
        return date((java.text.DateFormat) format, date);
    }

    // A zip made by the Windows Explorer of old has its accented names in the code page of that PC. Java 8 opened it and
    // stumbled only over those names; newer Java refuses the whole file, so a resource pack was missing from the list.

    public static java.util.zip.ZipFile openZip(java.io.File file) throws java.io.IOException {
        try {
            return new java.util.zip.ZipFile(file);
        } catch (java.util.zip.ZipException e) {
            try {
                // Any byte is a letter in it: the accented names come out wrong, the others as they are.
                return new java.util.zip.ZipFile(file, java.nio.charset.StandardCharsets.ISO_8859_1);
            } catch (java.util.zip.ZipException again) {
                throw e;
            }
        }
    }

    public static java.util.zip.ZipFile openZip(String file) throws java.io.IOException {
        return openZip(new java.io.File(file));
    }

    // Java 8 had all its classes in one place, which every loader asks. Since Java 9 some are with a second loader that the
    // game's does not know: DNS (a server's name that leads to another port), a web server, scripting, SQL.

    private static final java.util.Set<String> JAVA_PACKAGES = ModuleLayer.boot().modules().stream()
            .filter(m -> m.getClassLoader() == ClassLoader.getPlatformClassLoader())
            .flatMap(m -> m.getPackages().stream()).collect(java.util.stream.Collectors.toSet());

    /**
     * One of those classes, or null when the name is not in a package of theirs. LWJGL too: OneConfig has the game's loader
     * read it, which fails on LWJGL 3's parts for newer Javas. What only a mod has of it, such as NanoVG, still comes from there.
     */
    public static Class<?> javaClass(ClassLoader game, String name) throws ClassNotFoundException {
        if (name.startsWith("org.lwjgl.")) {
            try {
                return game.getClass().getClassLoader().loadClass(name);
            } catch (ClassNotFoundException e) {
                return null;
            }
        }
        int dot = name.lastIndexOf('.');
        return dot > 0 && JAVA_PACKAGES.contains(name.substring(0, dot)) ? ClassLoader.getPlatformClassLoader().loadClass(name) : null;
    }

    // Java 8 wrote text in the code page of the PC, this Java reads UTF-8: a \u00a7 or an accent in a file from before (the
    // name of a resource pack, a mod's coloured text) came out broken, and was then saved like that.

    public static java.io.FileReader openText(java.io.File file) throws java.io.IOException {
        return new java.io.FileReader(file, charsetOf(file));
    }

    public static java.io.FileReader openText(String file) throws java.io.IOException {
        return openText(new java.io.File(file));
    }

    private static java.nio.charset.Charset charsetOf(java.io.File file) throws java.io.IOException {
        java.nio.charset.Charset usual = java.nio.charset.Charset.defaultCharset();
        if (usual.equals(java.nio.charset.StandardCharsets.UTF_8) && file.isFile()) {
            try (java.io.Reader in = java.nio.file.Files.newBufferedReader(file.toPath())) {
                char[] part = new char[8192];
                while (in.read(part) >= 0) {
                }
            } catch (java.nio.charset.CharacterCodingException e) {
                return java.nio.charset.Charset.forName(System.getProperty("native.encoding"), usual);
            }
        }
        return usual;
    }

    // "Remove final" hack: Field.modifiers is cleared, then field.set(null, v) on a static final.
    // Java 18+ field accessors refuse that write even with the modifiers changed, so when a write
    // fails on a field whose final bit was cleared by the mod, we do the write ourselves.

    private static boolean finalBitCleared(Field f) {
        if (Modifier.isFinal(f.getModifiers())) {
            return false;
        }
        try {
            return Modifier.isFinal(f.getDeclaringClass().getDeclaredField(f.getName()).getModifiers());
        } catch (NoSuchFieldException e) {
            return false;
        }
    }

    private static final StackWalker CALLERS = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    /** Java asks who writes a field, and here that is this class: may the mod that called it? Java 8's rules. */
    private static boolean allowed(Field f, Object target) {
        Class<?> owner = f.getDeclaringClass();
        Class<?> caller = CALLERS.walk(s -> s.<Class<?>>map(StackWalker.StackFrame::getDeclaringClass).filter(c -> c != ModCompat.class).findFirst().orElse(null));
        int how = f.getModifiers();
        if (caller == null || Modifier.isFinal(how)) {
            return false;
        }
        if (caller == owner) {
            return true;
        }
        if (Modifier.isPrivate(how)) {
            return false;
        }
        return caller.getClassLoader() == owner.getClassLoader() && caller.getPackageName().equals(owner.getPackageName())
                || Modifier.isProtected(how) && Modifier.isPublic(owner.getModifiers()) && owner.isAssignableFrom(caller)
                        && (Modifier.isStatic(how) || caller.isInstance(target));
    }

    private static void fallback(Field f, Object target, Object value, Throwable failure) throws IllegalAccessException {
        if (!finalBitCleared(f)) {
            if (failure instanceof IllegalAccessException && allowed(f, target)) {
                try {
                    Field own = f.getDeclaringClass().getDeclaredField(f.getName());
                    own.setAccessible(true);
                    own.set(target, value);
                    return;
                } catch (NoSuchFieldException e) {
                    // Then as Java said.
                }
            }
            if (failure instanceof IllegalAccessException iae) throw iae;
            if (failure instanceof RuntimeException re) throw re;
            throw (Error) failure;
        }
        FinalFields.set(f, target, value);
    }

    public static void fieldSet(Field f, Object o, Object v) throws IllegalAccessException {
        try { f.set(o, v); } catch (IllegalAccessException | InternalError e) { fallback(f, o, v, e); }
    }

    public static void fieldSetInt(Field f, Object o, int v) throws IllegalAccessException {
        try { f.setInt(o, v); } catch (IllegalAccessException | InternalError e) { fallback(f, o, v, e); }
    }

    public static void fieldSetLong(Field f, Object o, long v) throws IllegalAccessException {
        try { f.setLong(o, v); } catch (IllegalAccessException | InternalError e) { fallback(f, o, v, e); }
    }

    public static void fieldSetBoolean(Field f, Object o, boolean v) throws IllegalAccessException {
        try { f.setBoolean(o, v); } catch (IllegalAccessException | InternalError e) { fallback(f, o, v, e); }
    }

    public static void fieldSetByte(Field f, Object o, byte v) throws IllegalAccessException {
        try { f.setByte(o, v); } catch (IllegalAccessException | InternalError e) { fallback(f, o, v, e); }
    }

    public static void fieldSetShort(Field f, Object o, short v) throws IllegalAccessException {
        try { f.setShort(o, v); } catch (IllegalAccessException | InternalError e) { fallback(f, o, v, e); }
    }

    public static void fieldSetChar(Field f, Object o, char v) throws IllegalAccessException {
        try { f.setChar(o, v); } catch (IllegalAccessException | InternalError e) { fallback(f, o, v, e); }
    }

    public static void fieldSetFloat(Field f, Object o, float v) throws IllegalAccessException {
        try { f.setFloat(o, v); } catch (IllegalAccessException | InternalError e) { fallback(f, o, v, e); }
    }

    public static void fieldSetDouble(Field f, Object o, double v) throws IllegalAccessException {
        try { f.setDouble(o, v); } catch (IllegalAccessException | InternalError e) { fallback(f, o, v, e); }
    }

    // ClassLoader.getSystemClassLoader(): mods cast it to URLClassLoader (addURL, getURLs). On Java 9+
    // the app loader is not one; the game classpath lives in our URLClassLoader, which delegates to it.

    public static ClassLoader systemClassLoader() {
        ClassLoader l = Boot.gameLoader;
        return l != null ? l : ClassLoader.getSystemClassLoader();
    }

    // sun.reflect.Reflection.getCallerClass (removed in Java 9). Frame 0 is this hook, standing in
    // for Reflection.getCallerClass itself, so the depths match the original.

    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    public static Class<?> getCallerClass(int depth) {
        List<Class<?>> frames = WALKER.walk(s -> s.limit(depth + 1L).map(StackWalker.StackFrame::getDeclaringClass)
                .collect(Collectors.toList()));
        return depth < frames.size() ? frames.get(depth) : null;
    }

    public static Class<?> getCallerClass() {
        // original: the caller of the method that called getCallerClass() -> depth 2
        List<Class<?>> frames = WALKER.walk(s -> s.limit(3).map(StackWalker.StackFrame::getDeclaringClass)
                .collect(Collectors.toList()));
        return frames.size() > 2 ? frames.get(2) : null;
    }

    // Thread.stop/suspend/resume throw UnsupportedOperationException since Java 20.

    public static void threadStop(Thread t) {
        t.interrupt();
    }

    public static void threadSuspend(Thread t) {
        // no-op: suspending another thread is no longer possible
    }

    public static void threadResume(Thread t) {
    }

    // sun.misc.Unsafe.defineClass (removed in Java 11).

    private static volatile MethodHandle defineClass;

    public static Class<?> unsafeDefineClass(Object unsafe, String name, byte[] b, int off, int len, ClassLoader loader,
                                             ProtectionDomain pd) {
        try {
            MethodHandle h = defineClass;
            if (h == null) {
                defineClass = h = FinalFields.trustedLookup().findVirtual(ClassLoader.class, "defineClass",
                        MethodType.methodType(Class.class, String.class, byte[].class, int.class, int.class,
                                ProtectionDomain.class));
            }
            return (Class<?>) h.invoke(loader != null ? loader : systemClassLoader(), name, b, off, len, pd);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }
}

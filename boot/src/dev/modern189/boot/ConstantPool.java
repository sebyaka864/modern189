package dev.modern189.boot;

import java.nio.charset.StandardCharsets;

/**
 * Fast look at a class file's UTF8 constants, used to decide whether a class needs any patching
 * before paying for a full parse. Entries are decoded as Latin-1: non-ASCII bytes turn into other
 * characters, which is fine because everything we look for is ASCII.
 */
final class ConstantPool {
    private ConstantPool() {}

    /** UTF8 entries of the class (null slots are skipped), or null if the bytes are not a class file. */
    static String[] utf8(byte[] b) {
        if (b.length < 10 || (b[0] & 0xFF) != 0xCA || (b[1] & 0xFF) != 0xFE) {
            return null;
        }
        int count = u2(b, 8);
        String[] out = new String[count];
        int n = 0;
        int i = 10;
        for (int idx = 1; idx < count; idx++) {
            int tag = b[i] & 0xFF;
            switch (tag) {
                case 1 -> {
                    int len = u2(b, i + 1);
                    out[n++] = new String(b, i + 3, len, StandardCharsets.ISO_8859_1);
                    i += 3 + len;
                }
                case 7, 8, 16, 19, 20 -> i += 3;
                case 15 -> i += 4;
                case 3, 4, 9, 10, 11, 12, 17, 18 -> i += 5;
                case 5, 6 -> { i += 9; idx++; }
                default -> { return null; }
            }
        }
        String[] r = new String[n];
        System.arraycopy(out, 0, r, 0, n);
        return r;
    }

    interface Member {
        boolean test(String owner, String name, String desc);
    }

    /** Does the class, which utf8 could read, name a field or method that `member` accepts? */
    static boolean anyMember(byte[] b, Member member) {
        int count = u2(b, 8);
        int[] at = new int[count];
        int i = 10;
        for (int idx = 1; idx < count; idx++) {
            at[idx] = i;
            switch (b[i] & 0xFF) {
                case 1 -> i += 3 + u2(b, i + 1);
                case 7, 8, 16, 19, 20 -> i += 3;
                case 15 -> i += 4;
                case 5, 6 -> { i += 9; idx++; }
                default -> i += 5;
            }
        }
        for (int p : at) {
            int tag = p == 0 ? 0 : b[p] & 0xFF;
            if (tag >= 9 && tag <= 11) {
                int nameAndType = at[u2(b, p + 3)];
                if (member.test(text(b, at[u2(b, at[u2(b, p + 1)] + 1)]), text(b, at[u2(b, nameAndType + 1)]), text(b, at[u2(b, nameAndType + 3)]))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String text(byte[] b, int at) {
        return new String(b, at + 3, u2(b, at + 1), StandardCharsets.ISO_8859_1);
    }

    private static final java.util.concurrent.ConcurrentHashMap<String, Boolean> JDK_INTERFACES = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Java 8 accepted a Methodref to an interface's static or private method; Java 9+ throws
     * IncompatibleClassChangeError (ReplayMod). ASM 5, which most 1.8.9 transformers use, writes every lambda's
     * method handle that way. Fixed when the owner is the class itself, a JDK interface, or (behind a method handle)
     * an interface the loader can show us. Same layout, so only the tag changes. Returns the fixed copy, or null.
     */
    static byte[] interfaceMethodrefs(byte[] b, ClassLoader loader) {
        if (b.length < 10 || (b[0] & 0xFF) != 0xCA || (b[1] & 0xFF) != 0xFE) {
            return null;
        }
        int count = u2(b, 8);
        int[] at = new int[count];
        boolean any = false;
        int i = 10;
        for (int idx = 1; idx < count; idx++) {
            at[idx] = i;
            int tag = b[i] & 0xFF;
            switch (tag) {
                case 1 -> i += 3 + u2(b, i + 1);
                case 7, 8, 16, 19, 20 -> i += 3;
                case 15 -> i += 4;
                case 10 -> { any = true; i += 5; }
                case 3, 4, 9, 11, 12, 17, 18 -> i += 5;
                case 5, 6 -> { i += 9; idx++; }
                default -> { return null; }
            }
        }
        if (!any) {
            return null;
        }
        boolean selfInterface = (u2(b, i) & 0x0200) != 0;
        int self = u2(b, i + 2);
        boolean[] handled = new boolean[count];
        for (int idx = 1; idx < count; idx++) {
            int p = at[idx];
            if (p != 0 && (b[p] & 0xFF) == 15) {
                handled[u2(b, p + 2)] = true;
            }
        }
        byte[] out = null;
        for (int idx = 1; idx < count; idx++) {
            int p = at[idx];
            if (p == 0 || (b[p] & 0xFF) != 10) {
                continue;
            }
            int owner = u2(b, p + 1);
            int utf8 = at[u2(b, at[owner] + 1)];
            boolean fix = owner == self ? selfInterface
                    : jdkInterface(b, utf8) || handled[idx] && loaderInterface(b, utf8, loader);
            if (fix) {
                if (out == null) {
                    out = b.clone();
                }
                out[p] = 11;
            }
        }
        return out;
    }

    private static final java.util.Map<String, Boolean> MOD_INTERFACES = new java.util.concurrent.ConcurrentHashMap<>();

    /** Reads only the access flags of the owner's class file from the loader's resources; nothing is loaded. */
    private static boolean loaderInterface(byte[] b, int utf8, ClassLoader loader) {
        String name = new String(b, utf8 + 3, u2(b, utf8 + 1), StandardCharsets.ISO_8859_1);
        if (loader == null || name.startsWith("java/") || name.startsWith("javax/") || name.startsWith("jdk/")) {
            return false;
        }
        return MOD_INTERFACES.computeIfAbsent(name, n -> {
            try (java.io.InputStream in = loader.getResourceAsStream(n + ".class")) {
                return in != null && isInterface(in.readAllBytes());
            } catch (Throwable t) {
                return false;
            }
        });
    }

    private static boolean isInterface(byte[] b) {
        if (b.length < 10 || (b[0] & 0xFF) != 0xCA || (b[1] & 0xFF) != 0xFE) {
            return false;
        }
        int count = u2(b, 8);
        int i = 10;
        for (int idx = 1; idx < count; idx++) {
            switch (b[i] & 0xFF) {
                case 1 -> i += 3 + u2(b, i + 1);
                case 7, 8, 16, 19, 20 -> i += 3;
                case 15 -> i += 4;
                case 3, 4, 9, 10, 11, 12, 17, 18 -> i += 5;
                case 5, 6 -> { i += 9; idx++; }
                default -> { return false; }
            }
        }
        return (u2(b, i) & 0x0200) != 0;
    }

    private static boolean jdkInterface(byte[] b, int utf8) {
        String name = new String(b, utf8 + 3, u2(b, utf8 + 1), StandardCharsets.ISO_8859_1);
        if (!name.startsWith("java/") && !name.startsWith("javax/") && !name.startsWith("jdk/")) {
            return false;
        }
        return JDK_INTERFACES.computeIfAbsent(name, n -> {
            try {
                return Class.forName(n.replace('/', '.'), false, ClassLoader.getPlatformClassLoader()).isInterface();
            } catch (Throwable t) {
                return false;
            }
        });
    }

    private static int u2(byte[] b, int i) {
        return ((b[i] & 0xFF) << 8) | (b[i + 1] & 0xFF);
    }

    static boolean containsAny(String[] entries, String[] needles) {
        for (String e : entries) {
            if (e.indexOf('/') < 0) {
                continue; // every needle is an internal name
            }
            for (String n : needles) {
                if (e.contains(n)) {
                    return true;
                }
            }
        }
        return false;
    }
}

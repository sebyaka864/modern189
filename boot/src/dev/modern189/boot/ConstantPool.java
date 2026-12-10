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

    private static int u2(byte[] b, int i) {
        return ((b[i] & 0xFF) << 8) | (b[i + 1] & 0xFF);
    }

    /** True if any entry contains any of the needles. */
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

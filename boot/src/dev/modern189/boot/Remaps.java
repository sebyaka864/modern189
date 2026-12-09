package dev.modern189.boot;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Global class-reference remaps: JDK classes that were removed are pointed at drop-in replacements
 * shipped on the game classpath. Applied to every class (Forge, Minecraft and mods) that mentions them.
 *
 * Works on the constant pool: every UTF8 entry (class names, descriptors, signatures) has the
 * old internal-name prefix replaced. The rest of the class file is copied byte for byte.
 */
final class Remaps {
    private Remaps() {}

    /** Internal-name prefix -> replacement prefix. */
    private static final Map<String, String> MAP = new LinkedHashMap<>();
    private static final byte[][] NEEDLES;

    static {
        // Pack200 was removed in Java 14; commons-compress carries an API-identical copy (incl. $Packer/$Unpacker).
        MAP.put("java/util/jar/Pack200", "org/apache/commons/compress/java/util/jar/Pack200");
        // Log4j 2.0-beta9's core.helpers package (Integers, Booleans, ...) became core.util in 2.0.
        MAP.put("org/apache/logging/log4j/core/helpers/", "org/apache/logging/log4j/core/util/");
        // Guava 18 moved Objects.ToStringHelper to MoreObjects.ToStringHelper (removed from Objects in 21).
        MAP.put("com/google/common/base/Objects$ToStringHelper", "com/google/common/base/MoreObjects$ToStringHelper");
        // JDK APIs removed after Java 8 that mods still use: replacements live in boot.jar (dev.modern189.compat).
        MAP.put("sun/misc/BASE64", "dev/modern189/compat/BASE64");
        MAP.put("javax/xml/bind/DatatypeConverter", "dev/modern189/compat/DatatypeConverter");
        NEEDLES =MAP.keySet().stream().map(s -> s.getBytes(StandardCharsets.UTF_8)).toArray(byte[][]::new);
    }

    /** Cheap pre-check on the raw bytes before parsing. */
    static boolean needed(byte[] bytes) {
        for (byte[] n : NEEDLES) {
            if (indexOf(bytes, n) >= 0) {
                return true;
            }
        }
        return false;
    }

    static boolean contains(byte[] bytes, String text) {
        return indexOf(bytes, text.getBytes(StandardCharsets.UTF_8)) >= 0;
    }

    static byte[] apply(byte[] bytes) {
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
            ByteArrayOutputStream bout = new ByteArrayOutputStream(bytes.length + 256);
            DataOutputStream out = new DataOutputStream(bout);
            out.writeInt(in.readInt()); // magic
            out.writeInt(in.readInt()); // minor + major
            int count = in.readUnsignedShort();
            out.writeShort(count);
            for (int i = 1; i < count; i++) {
                int tag = in.readUnsignedByte();
                out.writeByte(tag);
                switch (tag) {
                    case 1 -> out.writeUTF(remap(in.readUTF()));
                    case 7, 8, 16, 19, 20 -> out.writeShort(in.readUnsignedShort());
                    case 15 -> { out.writeByte(in.readUnsignedByte()); out.writeShort(in.readUnsignedShort()); }
                    case 3, 4, 9, 10, 11, 12, 17, 18 -> out.writeInt(in.readInt());
                    case 5, 6 -> { out.writeLong(in.readLong()); i++; }
                    default -> throw new IllegalStateException("bad constant pool tag " + tag);
                }
            }
            in.transferTo(out);
            out.flush();
            return bout.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String remap(String s) {
        for (Map.Entry<String, String> e : MAP.entrySet()) {
            String from = e.getKey();
            String to = e.getValue();
            int at = s.indexOf(from);
            if (at < 0) {
                continue;
            }
            StringBuilder sb = new StringBuilder(s.length() + 64);
            int last = 0;
            for (; at >= 0; at = s.indexOf(from, at + from.length())) {
                // Idempotent: an occurrence that is already the tail of the replacement stays as is.
                int head = at - (to.length() - from.length());
                boolean already = head >= 0 && s.startsWith(to, head);
                sb.append(s, last, at).append(already ? from : to);
                last = at + from.length();
            }
            s = sb.append(s, last, s.length()).toString();
        }
        return s;
    }

    private static int indexOf(byte[] hay, byte[] needle) {
        outer:
        for (int i = 0; i <= hay.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (hay[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }
}

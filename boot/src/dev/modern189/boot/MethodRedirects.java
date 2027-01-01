package dev.modern189.boot;

import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.CodeTransform;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.util.HashMap;
import java.util.Map;

/**
 * Global call-site redirects for library methods that were removed or moved in the modern
 * versions we ship (Log4j 2, Guava 33). Applied in a single pass to every class that mentions
 * one of the owners, before {@link Remaps} renames types in the constant pool.
 * Static targets only: instance calls are redirected with the receiver as first argument.
 */
final class MethodRedirects {
    private MethodRedirects() {}

    private record Target(ClassDesc owner, String name, MethodTypeDesc type, boolean isInterface) {}

    private static final Map<String, Target> MAP = new HashMap<>();
    private static final java.util.Set<String> OWNER_SET;

    private static final String GUAVA = "com/google/common/legacy/GuavaCompat";
    private static final String LOG4J = "org/apache/logging/log4j/legacy/Log4jCompat";
    private static final String ZIP = "java/util/zip/ZipFile";
    private static final String TEXT = "java/io/FileReader";
    private static final String COMPAT = "dev/modern189/boot/ModCompat";

    static {
        // --- Log4j 2.0-beta9 ---
        same("org/apache/logging/log4j/core/layout/PatternLayout", "createLayout",
                "(Ljava/lang/String;Lorg/apache/logging/log4j/core/config/Configuration;"
                        + "Lorg/apache/logging/log4j/core/pattern/RegexReplacement;Ljava/lang/String;Ljava/lang/String;)"
                        + "Lorg/apache/logging/log4j/core/layout/PatternLayout;", LOG4J);

        // --- Guava 17 -> 33 ---
        // Objects.toStringHelper / firstNonNull moved to MoreObjects (Guava 18); the ToStringHelper type is
        // renamed by Remaps, so the descriptors here are the old ones.
        String oth = "Lcom/google/common/base/Objects$ToStringHelper;";
        for (String arg : new String[] {"Ljava/lang/Object;", "Ljava/lang/Class;", "Ljava/lang/String;"}) {
            to("com/google/common/base/Objects", "toStringHelper", "(" + arg + ")" + oth,
                    "com/google/common/base/MoreObjects", "toStringHelper", "(" + arg + ")" + oth, false);
        }
        to("com/google/common/base/Objects", "firstNonNull", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;",
                "com/google/common/base/MoreObjects", "firstNonNull", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", false);
        String f = "com/google/common/util/concurrent/Futures";
        same(f, "addCallback", "(Lcom/google/common/util/concurrent/ListenableFuture;Lcom/google/common/util/concurrent/FutureCallback;)V", GUAVA);
        same(f, "transform", "(Lcom/google/common/util/concurrent/ListenableFuture;Lcom/google/common/base/Function;)Lcom/google/common/util/concurrent/ListenableFuture;", GUAVA);
        same(f, "transform", "(Lcom/google/common/util/concurrent/ListenableFuture;Lcom/google/common/util/concurrent/AsyncFunction;)Lcom/google/common/util/concurrent/ListenableFuture;", GUAVA);
        same(f, "immediateFailedCheckedFuture", "(Ljava/lang/Exception;)Lcom/google/common/util/concurrent/CheckedFuture;", GUAVA);
        same(f, "immediateCheckedFuture", "(Ljava/lang/Object;)Lcom/google/common/util/concurrent/CheckedFuture;", GUAVA);
        same("com/google/common/collect/Iterators", "emptyIterator", "()Lcom/google/common/collect/UnmodifiableIterator;", GUAVA);
        same("com/google/common/util/concurrent/MoreExecutors", "sameThreadExecutor",
                "()Lcom/google/common/util/concurrent/ListeningExecutorService;", GUAVA);

        // CharMatcher constants (removed in Guava 26) became factory methods: CharMatcher.JAVA_DIGIT -> javaDigit().
        String cm = "com/google/common/base/CharMatcher";
        for (String c : new String[] {"ANY", "NONE", "WHITESPACE", "BREAKING_WHITESPACE", "ASCII", "DIGIT", "JAVA_DIGIT",
                "JAVA_LETTER", "JAVA_LETTER_OR_DIGIT", "JAVA_UPPER_CASE", "JAVA_LOWER_CASE", "JAVA_ISO_CONTROL",
                "INVISIBLE", "SINGLE_WIDTH"}) {
            StringBuilder m = new StringBuilder();
            for (String part : c.toLowerCase(java.util.Locale.ROOT).split("_")) {
                m.append(m.length() == 0 ? part : Character.toUpperCase(part.charAt(0)) + part.substring(1));
            }
            to(cm, "#" + c, "", cm, m.toString(), "()L" + cm + ";", false);
        }

        // --- JDK behaviour that changed after Java 8 (mod compatibility, see ModCompat) ---
        String field = "java/lang/reflect/Field";
        String[][] setters = {{"set", "Ljava/lang/Object;"}, {"setInt", "I"}, {"setLong", "J"}, {"setBoolean", "Z"},
                {"setByte", "B"}, {"setShort", "S"}, {"setChar", "C"}, {"setFloat", "F"}, {"setDouble", "D"}};
        for (String[] s : setters) {
            String hook = "field" + Character.toUpperCase(s[0].charAt(0)) + s[0].substring(1);
            virtual(field, s[0], "(Ljava/lang/Object;" + s[1] + ")V", COMPAT, hook);
        }
        to("java/lang/ClassLoader", "getSystemClassLoader", "()Ljava/lang/ClassLoader;",
                COMPAT, "systemClassLoader", "()Ljava/lang/ClassLoader;", false);
        same("sun/reflect/Reflection", "getCallerClass", "()Ljava/lang/Class;", COMPAT);
        same("sun/reflect/Reflection", "getCallerClass", "(I)Ljava/lang/Class;", COMPAT);
        for (String file : new String[] {"Ljava/io/File;", "Ljava/lang/String;"}) {
            to(ZIP, "<init>", "(" + file + ")V", COMPAT, "openZip", "(" + file + ")L" + ZIP + ";", false);
            to(TEXT, "<init>", "(" + file + ")V", COMPAT, "openText", "(" + file + ")L" + TEXT + ";", false);
        }
        virtual("java/text/DateFormat", "format", "(Ljava/util/Date;)Ljava/lang/String;", COMPAT, "date");
        virtual("java/text/SimpleDateFormat", "format", "(Ljava/util/Date;)Ljava/lang/String;", COMPAT, "date");
        virtual("java/lang/Thread", "stop", "()V", COMPAT, "threadStop");
        virtual("java/lang/Thread", "suspend", "()V", COMPAT, "threadSuspend");
        virtual("java/lang/Thread", "resume", "()V", COMPAT, "threadResume");
        virtual("sun/misc/Unsafe", "defineClass", "(Ljava/lang/String;[BIILjava/lang/ClassLoader;"
                + "Ljava/security/ProtectionDomain;)Ljava/lang/Class;", COMPAT, "unsafeDefineClass");

        if (Agent.MAC) {
            virtual("java/awt/Toolkit", "getSystemClipboard", "()Ljava/awt/datatransfer/Clipboard;", "org/lwjgl/MacClipboard", "of");
        }

        OWNER_SET = java.util.Set.copyOf(MAP.keySet().stream().map(k -> k.substring(0, k.indexOf('.'))).toList());
    }

    /** Same name and descriptor, static method on another class. */
    private static void same(String owner, String name, String desc, String newOwner) {
        to(owner, name, desc, newOwner, name, desc, false);
    }

    /** Instance method owner.name(desc) -> static newOwner.newName(owner, args...) (key "owner.!name desc"). */
    private static void virtual(String owner, String name, String desc, String newOwner, String newName) {
        String newDesc = "(L" + owner + ";" + desc.substring(1);
        MAP.put(owner + ".!" + name + desc,
                new Target(ClassDesc.ofInternalName(newOwner), newName, MethodTypeDesc.ofDescriptor(newDesc), false));
    }

    private static void to(String owner, String name, String desc, String newOwner, String newName, String newDesc,
                           boolean itf) {
        MAP.put(owner + "." + name + desc,
                new Target(ClassDesc.ofInternalName(newOwner), newName, MethodTypeDesc.ofDescriptor(newDesc), itf));
    }

    /**
     * Every call or field access has its own entry in the constant pool. The owner alone is not enough: many classes use another
     * method of it, and for them apply reads and writes the whole class for nothing.
     */
    static boolean needed(String[] cp, byte[] bytes) {
        for (String e : cp) {
            if (OWNER_SET.contains(e)) {
                return ConstantPool.anyMember(bytes, (owner, name, desc) -> OWNER_SET.contains(owner) && (MAP.containsKey(owner + "." + name + desc)
                        || MAP.containsKey(owner + ".!" + name + desc) || MAP.containsKey(owner + ".#" + name)));
            }
        }
        return false;
    }

    /** Returns the patched class, or the same array when nothing matched. */
    static byte[] apply(byte[] bytes) {
        boolean[] hit = {false};
        ClassFile cf = Agent.classFile();
        ClassModel model = cf.parse(bytes);
        // A call to its constructor is super(file), with nothing to put another object in place of.
        String parent = model.superclass().map(s -> s.asInternalName()).orElse("");
        CodeTransform ct = (cb, e) -> {
            if (e instanceof InvokeInstruction i && i.opcode() == Opcode.INVOKESPECIAL && i.name().equalsString("<init>")
                    && !i.owner().asInternalName().equals(parent)) {
                Target t = MAP.get(i.owner().asInternalName() + ".<init>" + i.type().stringValue());
                if (t != null) {
                    hit[0] = true;
                    // new, dup, argument: the one from the static method takes the place of both.
                    cb.invokestatic(t.owner(), t.name(), t.type(), t.isInterface()).dup_x2().pop().pop2();
                    return;
                }
            } else if (e instanceof InvokeInstruction i
                    && (i.opcode() == Opcode.INVOKESTATIC || i.opcode() == Opcode.INVOKEVIRTUAL)) {
                String sep = i.opcode() == Opcode.INVOKESTATIC ? "." : ".!";
                Target t = MAP.get(i.owner().asInternalName() + sep + i.name().stringValue() + i.type().stringValue());
                if (t != null) {
                    hit[0] = true;
                    cb.invokestatic(t.owner(), t.name(), t.type(), t.isInterface());
                    return;
                }
            } else if (e instanceof FieldInstruction fi && fi.opcode() == Opcode.GETSTATIC) {
                // static constant that became a factory method (key "owner.#NAME")
                Target t = MAP.get(fi.owner().asInternalName() + ".#" + fi.name().stringValue());
                if (t != null) {
                    hit[0] = true;
                    cb.invokestatic(t.owner(), t.name(), t.type(), t.isInterface());
                    return;
                }
            }
            cb.with(e);
        };
        byte[] out = cf.transformClass(model, ClassTransform.transformingMethodBodies(ct));
        return hit[0] ? out : bytes;
    }
}

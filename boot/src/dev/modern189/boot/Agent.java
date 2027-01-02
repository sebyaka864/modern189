package dev.modern189.boot;

import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassHierarchyResolver;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.CodeTransform;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.ReturnInstruction;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Java agent applying the bytecode fixes Forge 1.8.9 / Minecraft 1.8.9 need on Java 25.
 * Each patch is keyed by internal class name.
 */
public final class Agent implements ClassFileTransformer {
    static final ClassDesc HOOKS = ClassDesc.of("dev.modern189.boot.Hooks");
    /** -Dm189.debug=true: log every class the agent rewrites. */
    static final boolean DEBUG = Boolean.getBoolean("m189.debug");
    private static final Map<String, Function<byte[], byte[]>> PATCHES = new HashMap<>();
    /**
     * The modern189 Forge build (forge/ in the repo) already carries the Forge fixes marked officialForgeOnly below;
     * FMLTweaker, the first Forge class to load, says so with a MODERN189_FORK field.
     */
    static volatile boolean forgeFork;

    static Function<byte[], byte[]> officialForgeOnly(Function<byte[], byte[]> patch) {
        return b -> forgeFork ? b : patch.apply(b);
    }

    static {
        // FML recognises libraries by a fixed list of 2015 file names, so it scans every new jar (LWJGL 3, Guava 33,
        // our shims, ...) for @Mod classes on each start. Anything under a libraries/ folder (except Forge) is a library.
        PATCHES.put("net/minecraftforge/fml/common/ModClassLoader", officialForgeOnly(b -> returnTrueIf(b,
                "isDefaultLibrary", "isKnownLibrary", "(Ljava/io/File;)Z")));
        // Client tweaks (config/modern189.properties): no hit delay, 1.12-style keybind handling. Classes arrive
        // here after FML's deobfuscation (and after Mixin/OptiFine), so SRG names; unmatched code is left as is.
        PATCHES.put("net/minecraft/client/Minecraft", Agent::patchMinecraft);
        // The crash report's OpenGL lines: with no context (the window never opened) LWJGL 3 aborts the JVM there,
        // and the error that stopped the start is lost. Its callable's number differs between jars, so all of them.
        for (int i = 1; i <= 40; i++) {
            PATCHES.put("net/minecraft/client/Minecraft$" + i, b -> redirect(b, "org/lwjgl/opengl/GL11", "glGetString",
                    "(I)Ljava/lang/String;", "glGetString", "(I)Ljava/lang/String;"));
        }
        PATCHES.put("net/minecraft/util/ScreenShotHelper", b -> redirectStatic(b, "javax/imageio/ImageIO", "write",
                "(Ljava/awt/image/RenderedImage;Ljava/lang/String;Ljava/io/File;)Z", "writeScreenshot"));
        PATCHES.put("net/minecraft/client/gui/GuiCustomizeWorldScreen", b -> redirectStatic(b, "java/lang/String", "format",
                "(Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;", "withPoint"));
        PATCHES.put("net/minecraft/client/gui/GuiSelectWorld$List", b -> redirect(b, "java/text/DateFormat", "format",
                "(Ljava/util/Date;)Ljava/lang/String;", ClassDesc.ofInternalName("dev/modern189/boot/ModCompat"), "shownDate",
                "(Ljava/text/DateFormat;Ljava/util/Date;)Ljava/lang/String;"));
        // Both Forge jars: the official one says "Powered by Forge", and the mod count leaves out MCP, FML and Forge.
        PATCHES.put("net/minecraftforge/fml/common/FMLCommonHandler", b -> beforeReturn(b, "computeBranding", "rebrand"));
        PATCHES.put("net/minecraft/client/gui/GuiOverlayDebug", b -> redirectStatic(b, "net/minecraft/client/ClientBrandRetriever",
                "getClientModName", "()Ljava/lang/String;", "debugBrand"));
        // The F3 screen's "Native" line stayed at 0.
        PATCHES.put("net/optifine/util/NativeMemory", b -> redirectStatic(b, "java/lang/Class", "forName",
                "(Ljava/lang/String;)Ljava/lang/Class;", "javaClass"));
        // Forge's lang file has "fml.menu.mods.search=Search\:", and Minecraft does not unescape lang values.
        PATCHES.put("net/minecraftforge/fml/client/GuiModList", officialForgeOnly(b -> afterCall(b,
                "net/minecraft/client/resources/I18n", "func_135052_a", "unescapeLang")));
        // Forge stored the position's Y as skyZ, so the sky colour cache never matched (forge/patches/0009).
        PATCHES.put("net/minecraftforge/client/ForgeHooksClient", officialForgeOnly(Agent::skyColourCache));
        // Log4Shell defence in depth: should an old Log4j ever be on the classpath, JNDI lookups resolve to nothing.
        PATCHES.put("org/apache/logging/log4j/core/lookup/JndiLookup", b -> returnNull(b, "lookup"));
        // Java 18+ throws on setSecurityManager. FML only uses it to trap System.exit from mods.
        PATCHES.put("net/minecraftforge/fml/common/launcher/FMLTweaker", b -> {
            forgeFork = ClassFile.of().parse(b).fields().stream()
                    .anyMatch(f -> f.fieldName().equalsString("MODERN189_FORK"));
            System.out.println("[modern189] Forge: " + (forgeFork ? "modern189 build, its own fixes apply"
                    : "official build, patching it"));
            return forgeFork ? b : redirect(b, "java/lang/System", "setSecurityManager",
                    "(Ljava/lang/SecurityManager;)V", "setSecurityManager", "(Ljava/lang/SecurityManager;)V");
        });
        // Let classes loaded by LaunchClassLoader see our hooks (one shared copy, from the app loader).
        PATCHES.put("net/minecraft/launchwrapper/LaunchClassLoader", b -> findJava(addHookExclusion(b)));
        // Mixin 0.7 (shaded by client mods) reads class bytes through here, the JDK's Java 25 classes included.
        PATCHES.put("org/spongepowered/asm/service/mojang/MixinServiceLaunchWrapper", b -> passReturn(b, "getClassBytes",
                "(Ljava/lang/String;Ljava/lang/String;)[B", "legacyClassBytes", "([B)[B"));
        // @ObjectHolder and @ItemStackHolder wrote static finals via sun.reflect.FieldAccessor (gone since Java 9).
        for (String ref : List.of("ObjectHolderRef", "ItemStackHolderRef")) {
            PATCHES.put("net/minecraftforge/fml/common/registry/" + ref, b -> redirect(emptyMethod(b, "makeWritable"),
                    "java/lang/reflect/Method", "invoke", "(Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;",
                    "objectHolderInvoke", "(Ljava/lang/Object;Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;"));
        }
        // Class loading: FML's transformers skip classes that cannot hold what they look for (see Hooks.noSideOnly).
        String fml = "net/minecraftforge/fml/common/asm/transformers/";
        PATCHES.put(fml + "SideTransformer", b -> returnBytesIf(b, "noSideOnly"));
        PATCHES.put(fml + "EventSubscriberTransformer", b -> returnBytesIf(b, "noSubscribeEvent"));
        PATCHES.put(fml + "TerminalTransformer", b -> returnBytesIf(b, "noExit"));
        // EnumHelper relied on sun.reflect.ReflectionFactory and Field.modifiers (both gone).
        PATCHES.put("net/minecraftforge/common/util/EnumHelper", b -> {
            b = emptyMethod(b, "setup");
            b = delegate(b, "makeEnum", "enumMake");
            b = delegate(b, "setFailsafeFieldValue", "setFailsafeFieldValue");
            return delegate(b, "cleanEnumCache", "cleanEnumCache");
        });
    }

    /**
     * Replace the body of the static method `name` with a call to Hooks.hookName taking the same
     * arguments and returning the same type (a checkcast is added for reference returns).
     */
    static byte[] delegate(byte[] bytes, String name, String hookName) {
        ClassFile cf = classFile();
        ClassTransform ct = (clb, ce) -> {
            if (!(ce instanceof MethodModel m) || !m.methodName().equalsString(name)) {
                clb.with(ce);
                return;
            }
            MethodTypeDesc type = m.methodTypeSymbol();
            clb.withMethod(m.methodName(), m.methodType(), m.flags().flagsMask(), mb -> {
                for (var me : m) {
                    if (!(me instanceof java.lang.classfile.CodeModel)) {
                        mb.with(me);
                    }
                }
                mb.withCode(cb -> {
                    int slot = 0;
                    for (ClassDesc p : type.parameterList()) {
                        java.lang.classfile.TypeKind k = java.lang.classfile.TypeKind.from(p);
                        cb.loadLocal(k, slot);
                        slot += k.slotSize();
                    }
                    ClassDesc ret = type.returnType();
                    cb.invokestatic(HOOKS, hookName, type);
                    cb.return_(java.lang.classfile.TypeKind.from(ret));
                });
            });
        };
        return cf.transformClass(cf.parse(bytes), ct);
    }

    private static final ClassDesc CLIENT_TWEAKS = ClassDesc.of("dev.modern189.boot.ClientTweaks");

    /**
     * A patch that calls a hook which does not exist would only fail when the game reaches that code (a screenshot
     * crashed this way in 0.3.0 to 0.7.0), so every patch checks its hooks first and is skipped if one is missing.
     */
    static boolean hookExists(ClassDesc owner, String name, String desc) {
        String className = owner.descriptorString().substring(1, owner.descriptorString().length() - 1).replace('/', '.');
        try {
            for (java.lang.reflect.Method m : Class.forName(className, false, Agent.class.getClassLoader()).getDeclaredMethods()) {
                if (m.getName().equals(name) && java.lang.reflect.Modifier.isStatic(m.getModifiers())
                        && java.lang.invoke.MethodType.methodType(m.getReturnType(), m.getParameterTypes())
                                .toMethodDescriptorString().equals(desc)) {
                    return true;
                }
            }
        } catch (ClassNotFoundException e) {
        }
        System.err.println("[modern189] ERROR missing hook " + className + "." + name + desc + ", patch skipped");
        return false;
    }
    /**
     * Minecraft.clickMouse (func_147116_af): every write to leftClickCounter (field_71429_W) passes through
     * ClientTweaks.missPenalty. Minecraft.displayGuiScreen (func_147108_a): ClientTweaks.afterDisplayGuiScreen
     * runs before each return.
     */
    /** Calls ClientTweaks.hook(this) before every return of the instance methods with this name. */
    static byte[] beforeReturn(byte[] bytes, String method, String hook) {
        if (!hookExists(CLIENT_TWEAKS, hook, "(Ljava/lang/Object;)V")) {
            return bytes;
        }
        ClassFile cf = classFile();
        return cf.transformClass(cf.parse(bytes), ClassTransform.transformingMethodBodies(
                (MethodModel m) -> m.methodName().equalsString(method),
                (cb, e) -> {
                    if (e instanceof java.lang.classfile.instruction.ReturnInstruction) {
                        cb.aload(0);
                        cb.invokestatic(CLIENT_TWEAKS, hook, MethodTypeDesc.ofDescriptor("(Ljava/lang/Object;)V"));
                    }
                    cb.with(e);
                }));
    }

    /** Passes the String result of every call to owner.name through ClientTweaks.hook(String). */
    static byte[] afterCall(byte[] bytes, String owner, String name, String hook) {
        if (!hookExists(CLIENT_TWEAKS, hook, "(Ljava/lang/String;)Ljava/lang/String;")) {
            return bytes;
        }
        ClassFile cf = classFile();
        return cf.transformClass(cf.parse(bytes), ClassTransform.transformingMethodBodies((cb, e) -> {
            cb.with(e);
            if (e instanceof java.lang.classfile.instruction.InvokeInstruction inv
                    && inv.owner().asInternalName().equals(owner) && inv.name().equalsString(name)
                    && inv.typeSymbol().returnType().descriptorString().equals("Ljava/lang/String;")) {
                cb.invokestatic(CLIENT_TWEAKS, hook, MethodTypeDesc.ofDescriptor("(Ljava/lang/String;)Ljava/lang/String;"));
            }
        }));
    }

    /** Sends every call to the static method owner.name(desc) to ClientTweaks.hook, which has the same descriptor. */
    static byte[] redirectStatic(byte[] bytes, String owner, String name, String desc, String hook) {
        if (!hookExists(CLIENT_TWEAKS, hook, desc)) {
            return bytes;
        }
        ClassFile cf = classFile();
        return cf.transformClass(cf.parse(bytes), ClassTransform.transformingMethodBodies((cb, e) -> {
            if (e instanceof java.lang.classfile.instruction.InvokeInstruction inv
                    && inv.opcode() == java.lang.classfile.Opcode.INVOKESTATIC
                    && inv.owner().asInternalName().equals(owner) && inv.name().equalsString(name)
                    && inv.type().equalsString(desc)) {
                cb.invokestatic(CLIENT_TWEAKS, hook, MethodTypeDesc.ofDescriptor(desc));
            } else {
                cb.with(e);
            }
        }));
    }

    static byte[] patchMinecraft(byte[] bytes) {
        if (!hookExists(CLIENT_TWEAKS, "missPenalty", "(I)I")
                || !hookExists(CLIENT_TWEAKS, "afterDisplayGuiScreen", "(Ljava/lang/Object;)V")
                || !hookExists(CLIENT_TWEAKS, "menuFramerate", "(Ljava/lang/Object;)I")
                || !hookExists(CLIENT_TWEAKS, "backgroundFramerate", "(I)I")) {
            return bytes;
        }
        int[] hits = new int[6];
        boolean darkLogo = hookExists(CLIENT_TWEAKS, "loadingLogo", "(Ljava/io/InputStream;)Ljava/awt/image/BufferedImage;");
        ClassFile cf = classFile();
        ClassTransform ct = (clb, ce) -> {
            if (ce instanceof MethodModel m && m.methodName().equalsString("func_147116_af")
                    && m.methodType().equalsString("()V")) {
                clb.transformMethod(m, java.lang.classfile.MethodTransform.transformingCode((cb, e) -> {
                    if (e instanceof java.lang.classfile.instruction.FieldInstruction fi
                            && fi.opcode() == java.lang.classfile.Opcode.PUTFIELD
                            && fi.owner().asInternalName().equals("net/minecraft/client/Minecraft")
                            && fi.name().equalsString("field_71429_W")) {
                        cb.invokestatic(CLIENT_TWEAKS, "missPenalty", MethodTypeDesc.ofDescriptor("(I)I"));
                        hits[0]++;
                    }
                    cb.with(e);
                }));
            } else if (ce instanceof MethodModel m && m.methodName().equalsString("func_147108_a")) {
                clb.transformMethod(m, java.lang.classfile.MethodTransform.transformingCode((cb, e) -> {
                    if (e instanceof java.lang.classfile.instruction.ReturnInstruction) {
                        cb.aload(0);
                        cb.invokestatic(CLIENT_TWEAKS, "afterDisplayGuiScreen",
                                MethodTypeDesc.ofDescriptor("(Ljava/lang/Object;)V"));
                        hits[1]++;
                    }
                    cb.with(e);
                }));
            } else if (ce instanceof MethodModel m && m.methodName().equalsString("func_90020_K")
                    && m.methodType().equalsString("()I")) {
                clb.transformMethod(m, java.lang.classfile.MethodTransform.transformingCode((cb, e) -> {
                    if (e instanceof java.lang.classfile.instruction.ConstantInstruction c
                            && Integer.valueOf(30).equals(c.constantValue())) {
                        cb.aload(0);
                        cb.invokestatic(CLIENT_TWEAKS, "menuFramerate", MethodTypeDesc.ofDescriptor("(Ljava/lang/Object;)I"));
                        hits[2]++;
                    } else if (e instanceof ReturnInstruction) {
                        cb.invokestatic(CLIENT_TWEAKS, "backgroundFramerate", MethodTypeDesc.ofDescriptor("(I)I"));
                        cb.with(e);
                        hits[3]++;
                    } else {
                        cb.with(e);
                    }
                }));
            } else if (ce instanceof MethodModel m && m.methodName().equalsString("func_175595_al")
                    && m.methodType().equalsString("()V")) {
                // Twitch broadcasting was shut down in 2016: the stream is the game's own NullStream from the start,
                // so the Twitch SDK and its native libraries are never loaded.
                clb.transformMethod(m, (mb, me) -> {
                    if (me instanceof java.lang.classfile.CodeModel) {
                        ClassDesc nullStream = ClassDesc.ofInternalName("net/minecraft/client/stream/NullStream");
                        ClassDesc throwable = ClassDesc.ofInternalName("java/lang/Throwable");
                        mb.withCode(cb -> cb.aload(0)
                                .new_(nullStream).dup()
                                .new_(throwable).dup().ldc("Twitch broadcasting was shut down in 2016")
                                .invokespecial(throwable, "<init>", MethodTypeDesc.ofDescriptor("(Ljava/lang/String;)V"))
                                .invokespecial(nullStream, "<init>", MethodTypeDesc.ofDescriptor("(Ljava/lang/Throwable;)V"))
                                .putfield(ClassDesc.ofInternalName("net/minecraft/client/Minecraft"), "field_152353_at",
                                        ClassDesc.ofInternalName("net/minecraft/client/stream/IStream"))
                                .return_());
                        hits[4]++;
                    } else {
                        mb.with(me);
                    }
                });
            } else if (darkLogo && ce instanceof MethodModel m && m.methodName().equalsString("func_180510_a")) {
                // The Mojang screen before and after Forge's loading screen: its logo image, and so its background.
                clb.transformMethod(m, java.lang.classfile.MethodTransform.transformingCode((cb, e) -> {
                    if (e instanceof InvokeInstruction inv && inv.owner().asInternalName().equals("javax/imageio/ImageIO")
                            && inv.name().equalsString("read")
                            && inv.typeSymbol().descriptorString().equals("(Ljava/io/InputStream;)Ljava/awt/image/BufferedImage;")) {
                        cb.invokestatic(CLIENT_TWEAKS, "loadingLogo",
                                MethodTypeDesc.ofDescriptor("(Ljava/io/InputStream;)Ljava/awt/image/BufferedImage;"));
                        hits[5]++;
                    } else {
                        cb.with(e);
                    }
                }));
            } else {
                clb.with(ce);
            }
        };
        byte[] out = cf.transformClass(cf.parse(bytes), ct);
        System.out.println("[modern189] client tweaks: hit-delay sites=" + hits[0] + ", gui-close hooks=" + hits[1]
                + ", menu framerate sites=" + hits[2] + ", background framerate sites=" + hits[3]
                + ", Twitch skipped=" + hits[4] + ", dark Mojang screen=" + hits[5]);
        return out;
    }

    /**
     * Prepend to the boolean instance method `name(arg1)` : {@code if (Hooks.hookName(arg1)) return true;}.
     * The original body runs unchanged when the hook says false.
     */
    static byte[] returnTrueIf(byte[] bytes, String name, String hookName, String hookDesc) {
        if (!hookExists(HOOKS, hookName, hookDesc)) {
            return bytes;
        }
        ClassFile cf = classFile();
        CodeTransform prefix = new CodeTransform() {
            @Override
            public void atStart(java.lang.classfile.CodeBuilder cb) {
                java.lang.classfile.Label orig = cb.newLabel();
                cb.aload(1);
                cb.invokestatic(HOOKS, hookName, MethodTypeDesc.ofDescriptor(hookDesc));
                cb.ifeq(orig);
                cb.iconst_1();
                cb.ireturn();
                cb.labelBinding(orig);
            }

            @Override
            public void accept(java.lang.classfile.CodeBuilder cb, java.lang.classfile.CodeElement e) {
                cb.with(e);
            }
        };
        return cf.transformClass(cf.parse(bytes), ClassTransform.transformingMethodBodies(
                (MethodModel m) -> m.methodName().equalsString(name), prefix));
    }

    /** Prepends to transform(String, String, byte[]): {@code if (Hooks.hookName(bytes)) return bytes;}. */
    static byte[] returnBytesIf(byte[] bytes, String hookName) {
        if (!hookExists(HOOKS, hookName, "([B)Z")) {
            return bytes;
        }
        ClassFile cf = classFile();
        CodeTransform prefix = new CodeTransform() {
            @Override
            public void atStart(java.lang.classfile.CodeBuilder cb) {
                java.lang.classfile.Label orig = cb.newLabel();
                cb.aload(3);
                cb.invokestatic(HOOKS, hookName, MethodTypeDesc.ofDescriptor("([B)Z"));
                cb.ifeq(orig);
                cb.aload(3);
                cb.areturn();
                cb.labelBinding(orig);
            }

            @Override
            public void accept(java.lang.classfile.CodeBuilder cb, java.lang.classfile.CodeElement e) {
                cb.with(e);
            }
        };
        return cf.transformClass(cf.parse(bytes), ClassTransform.transformingMethodBodies(
                (MethodModel m) -> m.methodName().equalsString("transform")
                        && m.methodType().equalsString("(Ljava/lang/String;Ljava/lang/String;[B)[B"), prefix));
    }

    /** Passes every value the method name(desc) returns through Hooks.hook(hookDesc). */
    static byte[] passReturn(byte[] bytes, String name, String desc, String hook, String hookDesc) {
        if (!hookExists(HOOKS, hook, hookDesc)) {
            return bytes;
        }
        ClassFile cf = classFile();
        return cf.transformClass(cf.parse(bytes), ClassTransform.transformingMethodBodies(
                (MethodModel m) -> m.methodName().equalsString(name) && m.methodType().equalsString(desc),
                (cb, e) -> {
                    if (e instanceof java.lang.classfile.instruction.ReturnInstruction) {
                        cb.invokestatic(HOOKS, hook, MethodTypeDesc.ofDescriptor(hookDesc));
                    }
                    cb.with(e);
                }));
    }

    /** Replace the body of every method with this name that returns an object by `return null`. */
    static byte[] returnNull(byte[] bytes, String name) {
        ClassFile cf = classFile();
        CodeTransform nul = new CodeTransform() {
            @Override
            public void accept(java.lang.classfile.CodeBuilder cb, java.lang.classfile.CodeElement e) {
            }

            @Override
            public void atEnd(java.lang.classfile.CodeBuilder cb) {
                cb.aconst_null();
                cb.areturn();
            }
        };
        return cf.transformClass(cf.parse(bytes), ClassTransform.transformingMethodBodies(
                (MethodModel m) -> m.methodName().equalsString(name)
                        && m.methodTypeSymbol().returnType().descriptorString().startsWith("L"),
                nul));
    }

    /** Replace the body of every void method with this name by a bare return. */
    static byte[] emptyMethod(byte[] bytes, String name) {
        ClassFile cf = classFile();
        CodeTransform drop = new CodeTransform() {
            @Override
            public void accept(java.lang.classfile.CodeBuilder cb, java.lang.classfile.CodeElement e) {
            }

            @Override
            public void atEnd(java.lang.classfile.CodeBuilder cb) {
                cb.return_();
            }
        };
        return cf.transformClass(cf.parse(bytes), ClassTransform.transformingMethodBodies(
                (MethodModel m) -> m.methodName().equalsString(name) && m.methodTypeSymbol().returnType().descriptorString().equals("V"),
                drop));
    }

    static final boolean MAC = System.getProperty("os.name", "").startsWith("Mac");

    public static void premain(String args, Instrumentation inst) {
        ReflectionUnlock.run();
        System.getProperties().putIfAbsent("java.util.concurrent.ForkJoinPool.common.threadFactory", PoolThreads.class.getName());
        if (MAC) {
            // Java's windows want the thread that runs the game: the first font or picture would wait for it forever.
            System.setProperty("java.awt.headless", "true");
        }
        inst.addTransformer(new Agent());
    }

    /** The loader of the class being patched: stack maps need supertypes of game and mod classes, which the JDK cannot see. */
    private static final ThreadLocal<ClassLoader> LOADER = new ThreadLocal<>();

    static ClassFile classFile() {
        // Mods switch a method off with a return at its start. The code left behind is blanked here and its variables are
        // gone, but a list of their names would still be there: Java refuses such a class.
        ClassFile.Option names = ClassFile.DebugElementsOption.DROP_DEBUG;
        ClassLoader loader = LOADER.get();
        if (loader == null) {
            return ClassFile.of(names);
        }
        // Resources first: they are read without loading anything. Minecraft's own classes have other names in its jar,
        // so those are loaded (a failure there leaves the class unpatched, as before).
        return ClassFile.of(names, ClassFile.ClassHierarchyResolverOption.of(ClassHierarchyResolver.defaultResolver()
                .orElse(ClassHierarchyResolver.ofResourceParsing(loader))
                .orElse(ClassHierarchyResolver.ofClassLoading(loader)).cached()));
    }

    @Override
    public byte[] transform(Module module, ClassLoader loader, String name, Class<?> cls,
                            ProtectionDomain pd, byte[] bytes) {
        // Java's own classes need no patch and cannot see this package: sent here, its web server and its statistics failed.
        if (name == null || module.isNamed() || name.startsWith("dev/modern189/")) {
            return null;
        }
        ClassLoader outer = LOADER.get();
        LOADER.set(loader);
        try {
            return patch(loader, name, bytes);
        } finally {
            LOADER.set(outer);
        }
    }

    private byte[] patch(ClassLoader loader, String name, byte[] bytes) {
        byte[] out = bytes;
        try {
            if (Lwjgl3Compat.handles(name)) {
                byte[] patched = Lwjgl3Compat.patch(loader, name, out);
                if (patched != null) {
                    out = patched;
                }
            }
            Function<byte[], byte[]> patch = PATCHES.get(name);
            if (patch != null) {
                byte[] before = out;
                out = patch.apply(out);
                if (out != before) {
                    System.out.println("[modern189] patched " + name);
                }
            }
            byte[] fixed = ConstantPool.interfaceMethodrefs(out, loader);
            if (fixed != null) {
                out = fixed;
            }
            // One cheap pass over the constant pool decides whether the expensive transforms below are needed.
            String[] cp = ConstantPool.utf8(out);
            if (cp == null) {
                return out == bytes ? null : out;
            }
            // Library methods removed/moved in the versions we ship (Log4j 2, Guava 33): before Remaps renames types.
            if (MethodRedirects.needed(cp, out) && !name.startsWith("com/google/common/") && !name.startsWith("org/apache/logging/")) {
                out = MethodRedirects.apply(out);
            }
            if (Remaps.needed(cp)) {
                // Callers of the JDK unpacker expect output without closing the stream (see Hooks).
                out = redirect(out, "java/util/jar/Pack200$Unpacker", "unpack",
                        "(Ljava/io/InputStream;Ljava/util/jar/JarOutputStream;)V",
                        "unpackPack200", "(Ljava/lang/Object;Ljava/io/InputStream;Ljava/util/jar/JarOutputStream;)V");
                out = Remaps.apply(out);
                if (DEBUG) {
                    // off by default: under FML every println captures a stack trace (TracingPrintStream)
                    System.out.println("[modern189] remapped removed APIs in " + name);
                }
            }
        } catch (Throwable t) {
            System.err.println("[modern189] FAILED to patch " + name);
            t.printStackTrace();
            // Steps that worked before the failing one stay (the interface Methodref fix keeps a class loadable).
            return out == bytes ? null : out;
        }
        return out == bytes ? null : out;
    }

    /** Replace every call owner.name(desc) with a static call Hooks.hookName(hookDesc). */
    static byte[] redirect(byte[] bytes, String owner, String name, String desc, String hookName, String hookDesc) {
        return redirect(bytes, owner, name, desc, HOOKS, hookName, hookDesc);
    }

    /** Replace every call owner.name(desc) with a static call hookOwner.hookName(hookDesc); unchanged bytes if none. */
    static byte[] redirect(byte[] bytes, String owner, String name, String desc, ClassDesc hookOwner, String hookName,
                           String hookDesc) {
        if (!hookExists(hookOwner, hookName, hookDesc)) {
            return bytes;
        }
        ClassDesc ownerDesc = ClassDesc.ofInternalName(owner);
        MethodTypeDesc target = MethodTypeDesc.ofDescriptor(desc);
        MethodTypeDesc hook = MethodTypeDesc.ofDescriptor(hookDesc);
        CodeTransform ct = (cb, e) -> {
            if (e instanceof InvokeInstruction i && i.owner().asSymbol().equals(ownerDesc)
                    && i.name().equalsString(name) && i.typeSymbol().equals(target)) {
                cb.invokestatic(hookOwner, hookName, hook);
            } else {
                cb.with(e);
            }
        };
        ClassFile cf = classFile();
        return cf.transformClass(cf.parse(bytes), ClassTransform.transformingMethodBodies(ct));
    }

    /** In getSkyBlendColour the one getY() call is the one stored as skyZ; it becomes getZ(). */
    private static byte[] skyColourCache(byte[] bytes) {
        ClassFile cf = classFile();
        ClassTransform ct = ClassTransform.transformingMethodBodies(
                (MethodModel m) -> m.methodName().equalsString("getSkyBlendColour"),
                (cb, e) -> {
                    if (e instanceof InvokeInstruction i && (i.name().equalsString("func_177956_o") || i.name().equalsString("getY"))
                            && i.typeSymbol().descriptorString().equals("()I")) {
                        cb.invokevirtual(i.owner().asSymbol(), i.name().equalsString("getY") ? "getZ" : "func_177952_p",
                                i.typeSymbol());
                    } else {
                        cb.with(e);
                    }
                });
        return cf.transformClass(cf.parse(bytes), ct);
    }

    /** findClass asks for Java's own classes and LWJGL first, see {@link ModCompat#javaClass}. */
    private static byte[] findJava(byte[] bytes) {
        ClassFile cf = classFile();
        CodeTransform ask = new CodeTransform() {
            @Override
            public void atStart(java.lang.classfile.CodeBuilder cb) {
                java.lang.classfile.Label own = cb.newLabel();
                cb.aload(0).aload(1).invokestatic(ClassDesc.ofInternalName("dev/modern189/boot/ModCompat"), "javaClass",
                        MethodTypeDesc.ofDescriptor("(Ljava/lang/ClassLoader;Ljava/lang/String;)Ljava/lang/Class;"));
                cb.dup().ifnull(own).areturn().labelBinding(own).pop();
            }

            @Override
            public void accept(java.lang.classfile.CodeBuilder cb, java.lang.classfile.CodeElement e) {
                cb.with(e);
            }
        };
        return cf.transformClass(cf.parse(bytes), ClassTransform.transformingMethodBodies(
                (MethodModel m) -> m.methodName().equalsString("findClass"), ask));
    }

    private static byte[] addHookExclusion(byte[] bytes) {
        ClassFile cf = classFile();
        ClassDesc lcl = ClassDesc.ofInternalName("net/minecraft/launchwrapper/LaunchClassLoader");
        ClassTransform ct = ClassTransform.transformingMethodBodies(
                (MethodModel m) -> m.methodName().equalsString("<init>"),
                (cb, e) -> {
                    if (e instanceof ReturnInstruction) {
                        // JNA (Minecraft's system info) needs no transforming; through FML it only triggers a
                        // System.exit warning about Native.main, which nothing calls.
                        for (String exclusion : new String[] {"dev.modern189.", "com.sun.jna."}) {
                            cb.aload(0);
                            cb.ldc(exclusion);
                            cb.invokevirtual(lcl, "addClassLoaderExclusion",
                                    MethodTypeDesc.ofDescriptor("(Ljava/lang/String;)V"));
                        }
                    }
                    cb.with(e);
                });
        return cf.transformClass(cf.parse(bytes), ct);
    }
}

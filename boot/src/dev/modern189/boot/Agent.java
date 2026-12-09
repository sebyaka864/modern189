package dev.modern189.boot;

import java.lang.classfile.ClassFile;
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
import java.util.Map;
import java.util.function.Function;

/**
 * Java agent applying the bytecode fixes Forge 1.8.9 / Minecraft 1.8.9 need on Java 25.
 * Each patch is keyed by internal class name.
 */
public final class Agent implements ClassFileTransformer {
    static final ClassDesc HOOKS = ClassDesc.of("dev.modern189.boot.Hooks");
    private static final Map<String, Function<byte[], byte[]>> PATCHES = new HashMap<>();

    static {
        // Log4Shell defence in depth: should an old Log4j ever be on the classpath, JNDI lookups resolve to nothing.
        PATCHES.put("org/apache/logging/log4j/core/lookup/JndiLookup", b -> returnNull(b, "lookup"));
        // Java 18+ throws on setSecurityManager. FML only uses it to trap System.exit from mods.
        PATCHES.put("net/minecraftforge/fml/common/launcher/FMLTweaker", b -> redirect(b,
                "java/lang/System", "setSecurityManager", "(Ljava/lang/SecurityManager;)V",
                "setSecurityManager", "(Ljava/lang/SecurityManager;)V"));
        // Let classes loaded by LaunchClassLoader see our hooks (one shared copy, from the app loader).
        PATCHES.put("net/minecraft/launchwrapper/LaunchClassLoader", Agent::addHookExclusion);
        // @ObjectHolder injection wrote static finals via sun.reflect.FieldAccessor (gone since Java 9).
        PATCHES.put("net/minecraftforge/fml/common/registry/ObjectHolderRef", b -> redirect(emptyMethod(b, "makeWritable"),
                "java/lang/reflect/Method", "invoke", "(Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;",
                "objectHolderInvoke", "(Ljava/lang/Object;Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;"));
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
        ClassFile cf = ClassFile.of();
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

    /** Replace the body of every method with this name that returns an object by `return null`. */
    static byte[] returnNull(byte[] bytes, String name) {
        ClassFile cf = ClassFile.of();
        CodeTransform nul = new CodeTransform() {
            @Override
            public void accept(java.lang.classfile.CodeBuilder cb, java.lang.classfile.CodeElement e) {
                // drop everything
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
        ClassFile cf = ClassFile.of();
        CodeTransform drop = new CodeTransform() {
            @Override
            public void accept(java.lang.classfile.CodeBuilder cb, java.lang.classfile.CodeElement e) {
                // drop everything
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

    public static void premain(String args, Instrumentation inst) {
        ReflectionUnlock.run();
        inst.addTransformer(new Agent());
    }

    @Override
    public byte[] transform(Module module, ClassLoader loader, String name, Class<?> cls,
                            ProtectionDomain pd, byte[] bytes) {
        if (name == null || name.startsWith("java/") || name.startsWith("jdk/") || name.startsWith("sun/")
                || name.startsWith("dev/modern189/")) {
            return null;
        }
        byte[] out = bytes;
        try {
            if (Lwjgl3Compat.handles(name)) {
                byte[] patched = Lwjgl3Compat.patch(name, out);
                if (patched != null) {
                    out = patched;
                }
            }
            Function<byte[], byte[]> patch = PATCHES.get(name);
            if (patch != null) {
                out = patch.apply(out);
                System.out.println("[modern189] patched " + name);
            }
            // Library methods removed/moved in the versions we ship (Log4j 2, Guava 33): before Remaps renames types.
            if (MethodRedirects.needed(out) && !name.startsWith("com/google/common/") && !name.startsWith("org/apache/logging/")) {
                out = MethodRedirects.apply(out);
            }
            if (Remaps.needed(out)) {
                // Callers of the JDK unpacker expect output without closing the stream (see Hooks).
                out = redirect(out, "java/util/jar/Pack200$Unpacker", "unpack",
                        "(Ljava/io/InputStream;Ljava/util/jar/JarOutputStream;)V",
                        "unpackPack200", "(Ljava/lang/Object;Ljava/io/InputStream;Ljava/util/jar/JarOutputStream;)V");
                out = Remaps.apply(out);
                System.out.println("[modern189] remapped removed APIs in " + name);
            }
        } catch (Throwable t) {
            System.err.println("[modern189] FAILED to patch " + name);
            t.printStackTrace();
            return null;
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
        ClassFile cf = ClassFile.of();
        return cf.transformClass(cf.parse(bytes), ClassTransform.transformingMethodBodies(ct));
    }

    private static byte[] addHookExclusion(byte[] bytes) {
        ClassFile cf = ClassFile.of();
        ClassDesc lcl = ClassDesc.ofInternalName("net/minecraft/launchwrapper/LaunchClassLoader");
        ClassTransform ct = ClassTransform.transformingMethodBodies(
                (MethodModel m) -> m.methodName().equalsString("<init>"),
                (cb, e) -> {
                    if (e instanceof ReturnInstruction) {
                        cb.aload(0);
                        cb.ldc("dev.modern189.");
                        cb.invokevirtual(lcl, "addClassLoaderExclusion",
                                MethodTypeDesc.ofDescriptor("(Ljava/lang/String;)V"));
                    }
                    cb.with(e);
                });
        return cf.transformClass(cf.parse(bytes), ct);
    }
}

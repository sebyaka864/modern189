package dev.modern189.boot;

import java.lang.classfile.ClassBuilder;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.MethodModel;
import java.lang.classfile.TypeKind;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.reflect.AccessFlag;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Makes LWJGL 3 classes answer LWJGL 2 calls (used together with lwjgl2shim, which provides the
 * classes LWJGL 3 dropped: Display, Keyboard, Mouse, GLContext, ...).
 *
 * - LWJGL 2 named buffer variants without the GL type suffix: glGetFloat(int, FloatBuffer) is
 *   LWJGL 3's glGetFloatv, glUniform1(int, IntBuffer) is glUniform1iv, glLoadMatrix(FloatBuffer)
 *   is glLoadMatrixf. For every static method taking an NIO buffer we add the suffix-less alias.
 * - org.lwjgl.openal.AL gets LWJGL 2's create()/destroy()/isCreated().
 * - LWJGL 2's getters of one value, glGetShader(int, int), are LWJGL 3's glGetShaderi.
 * - What LWJGL 3 changed or removed (glVertexPointer without a type, ...) comes from lwjgl2shim's GLCompat.
 */
final class Lwjgl3Compat {
    private Lwjgl3Compat() {}

    private static final String SHIM = "org/lwjgl/legacy/";
    private static final Pattern VENDOR = Pattern.compile("(ARB|EXT|NV|NVX|AMD|ATI|APPLE|KHR|INTEL|OES|SGIS|IBM|SUN|MESA|GREMEDY)$");
    // leftmost match wins, so glGetFloatv -> "fv", alSourceStopv -> "v"; unsigned ones kept their u: glUniform1uiv -> "iv"
    private static final Pattern SUFFIX = Pattern.compile("(i64v|fv|iv|dv|sv|bv|f|d|v)$");
    private static final Pattern GETTER_SUFFIX = Pattern.compile("(i64|i|f)$");

    static boolean handles(String name) {
        return name.startsWith("org/lwjgl/opengl/") || name.startsWith("org/lwjgl/openal/");
    }

    static byte[] patch(ClassLoader loader, String name, byte[] bytes) throws java.io.IOException {
        ClassFile cf = Agent.classFile();
        ClassModel model = cf.parse(bytes);
        ClassDesc self = model.thisClass().asSymbol();
        Set<String> existing = new HashSet<>();
        for (MethodModel m : model.methods()) {
            existing.add(m.methodName().stringValue() + m.methodType().stringValue());
        }

        List<Alias> aliases = new ArrayList<>();
        boolean gl = name.startsWith("org/lwjgl/opengl/");
        boolean al = name.startsWith("org/lwjgl/openal/AL1") || name.startsWith("org/lwjgl/openal/ALC1")
                || name.equals("org/lwjgl/openal/EXTEfx");
        if (gl || al) {
            for (MethodModel m : model.methods()) {
                if (!m.flags().has(AccessFlag.STATIC) || !m.flags().has(AccessFlag.PUBLIC)) {
                    continue;
                }
                MethodTypeDesc t = m.methodTypeSymbol();
                boolean buffer = t.parameterList().stream().anyMatch(Lwjgl3Compat::isNioBuffer);
                if (!buffer && !(gl && m.methodName().stringValue().startsWith("glGet"))) {
                    continue;
                }
                String legacy = legacyName(m.methodName().stringValue(), buffer ? SUFFIX : GETTER_SUFFIX);
                if (legacy != null && existing.add(legacy + t.descriptorString())) {
                    aliases.add(new Alias(legacy, t, self, m.methodName().stringValue()));
                }
            }
        }
        String compat = SHIM + "GLCompat$" + name.substring(name.lastIndexOf('/') + 1);
        try (java.io.InputStream in = loader == null ? null : loader.getResourceAsStream(compat + ".class")) {
            if (in != null) {
                for (MethodModel m : cf.parse(in.readAllBytes()).methods()) {
                    String method = m.methodName().stringValue();
                    if (m.flags().has(AccessFlag.STATIC) && existing.add(method + m.methodType().stringValue())) {
                        aliases.add(new Alias(method, m.methodTypeSymbol(), ClassDesc.ofInternalName(compat), method));
                    }
                }
            }
        }

        boolean alMain = name.equals("org/lwjgl/openal/AL");
        if (alMain) {
            ClassDesc ext = ClassDesc.ofInternalName(SHIM + "ALExtensions");
            for (String d : new String[] {"()V", "(Ljava/lang/String;IIZ)V", "(Ljava/lang/String;IIZZ)V"}) {
                aliases.add(new Alias("create", MethodTypeDesc.ofDescriptor(d), ext, "create"));
            }
            aliases.add(new Alias("isCreated", MethodTypeDesc.ofDescriptor("()Z"), ext, "isCreated"));
            aliases.add(new Alias("destroy", MethodTypeDesc.ofDescriptor("()V"), ext, "destroy"));
        }
        if (aliases.isEmpty()) {
            return null;
        }

        ClassTransform ct = (ClassBuilder clb, java.lang.classfile.ClassElement ce) -> {
            // LWJGL 3's own AL.destroy() keeps working under another name; LWJGL 2's takes its place.
            if (alMain && ce instanceof MethodModel m && m.methodName().equalsString("destroy")
                    && m.methodType().equalsString("()V")) {
                clb.withMethod("destroy$lwjgl3", m.methodTypeSymbol(), m.flags().flagsMask(), mb -> {
                    for (var me : m) {
                        mb.with(me);
                    }
                });
            } else {
                clb.with(ce);
            }
        };
        ct = ct.andThen(ClassTransform.endHandler(clb -> {
            for (Alias a : aliases) {
                clb.withMethodBody(a.name, a.type, ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC,
                        cb -> forward(cb, a));
            }
        }));
        return cf.transformClass(model, ct);
    }

    private static void forward(CodeBuilder cb, Alias a) {
        int slot = 0;
        for (ClassDesc p : a.type.parameterList()) {
            TypeKind k = TypeKind.from(p);
            cb.loadLocal(k, slot);
            slot += k.slotSize();
        }
        cb.invokestatic(a.owner, a.target, a.type);
        cb.return_(TypeKind.from(a.type.returnType()));
    }

    /** glGetFloatv -> glGetFloat, glUniform1ivARB -> glUniform1ARB, glLoadMatrixf -> glLoadMatrix. */
    static String legacyName(String name, Pattern suffix) {
        String vendor = "";
        Matcher v = VENDOR.matcher(name);
        if (v.find()) {
            vendor = v.group(1);
            name = name.substring(0, v.start());
        }
        Matcher s = suffix.matcher(name);
        if (!s.find() || s.start() < 3) {
            return null;
        }
        return name.substring(0, s.start()) + vendor;
    }

    private static boolean isNioBuffer(ClassDesc d) {
        String s = d.descriptorString();
        return s.startsWith("Ljava/nio/") && s.endsWith("Buffer;");
    }

    private record Alias(String name, MethodTypeDesc type, ClassDesc owner, String target) {}
}

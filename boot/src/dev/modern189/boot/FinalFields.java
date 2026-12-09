package dev.modern189.boot;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Writes to final (including static final) fields, which old mods/Forge did by clearing
 * Field.modifiers or via sun.reflect.FieldAccessor. Both are gone on modern Java; we use
 * jdk.internal.misc.Unsafe (needs --add-opens java.base/jdk.internal.misc).
 */
public final class FinalFields {
    private FinalFields() {}

    private static final Object UNSAFE;
    private static final MethodHandle STATIC_BASE, STATIC_OFFSET, OBJECT_OFFSET, ENSURE_INIT;
    private static final MethodHandle PUT_REF, PUT_INT, PUT_LONG, PUT_BOOL, PUT_BYTE, PUT_SHORT, PUT_CHAR, PUT_FLOAT, PUT_DOUBLE;

    static {
        try {
            Class<?> u = Class.forName("jdk.internal.misc.Unsafe");
            MethodHandles.Lookup l = MethodHandles.privateLookupIn(u, MethodHandles.lookup());
            UNSAFE = l.findStatic(u, "getUnsafe", MethodType.methodType(u)).invoke();
            STATIC_BASE = l.findVirtual(u, "staticFieldBase", MethodType.methodType(Object.class, Field.class)).bindTo(UNSAFE);
            STATIC_OFFSET = l.findVirtual(u, "staticFieldOffset", MethodType.methodType(long.class, Field.class)).bindTo(UNSAFE);
            OBJECT_OFFSET = l.findVirtual(u, "objectFieldOffset", MethodType.methodType(long.class, Field.class)).bindTo(UNSAFE);
            ENSURE_INIT = l.findVirtual(u, "ensureClassInitialized", MethodType.methodType(void.class, Class.class)).bindTo(UNSAFE);
            PUT_REF = put(l, u, "putReferenceVolatile", Object.class);
            PUT_INT = put(l, u, "putIntVolatile", int.class);
            PUT_LONG = put(l, u, "putLongVolatile", long.class);
            PUT_BOOL = put(l, u, "putBooleanVolatile", boolean.class);
            PUT_BYTE = put(l, u, "putByteVolatile", byte.class);
            PUT_SHORT = put(l, u, "putShortVolatile", short.class);
            PUT_CHAR = put(l, u, "putCharVolatile", char.class);
            PUT_FLOAT = put(l, u, "putFloatVolatile", float.class);
            PUT_DOUBLE = put(l, u, "putDoubleVolatile", double.class);
        } catch (Throwable t) {
            throw new ExceptionInInitializerError(t);
        }
    }

    private static volatile MethodHandles.Lookup trusted;

    /** The JDK's fully trusted lookup (needs --add-opens java.base/java.lang.invoke). */
    public static MethodHandles.Lookup trustedLookup() {
        MethodHandles.Lookup l = trusted;
        if (l == null) {
            try {
                Field f = MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
                f.setAccessible(true);
                trusted = l = (MethodHandles.Lookup) f.get(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("modern189: IMPL_LOOKUP unavailable", e);
            }
        }
        return l;
    }

    /** Sets a field identified by declaring class + name, even if reflection hides it (e.g. java.lang.Class internals). */
    public static void setHidden(Class<?> owner, String name, Object target, Object value) {
        try {
            Class<?> u = UNSAFE.getClass();
            MethodHandle off = MethodHandles.privateLookupIn(u, MethodHandles.lookup())
                    .findVirtual(u, "objectFieldOffset", MethodType.methodType(long.class, Class.class, String.class));
            PUT_REF.invoke(target, (long) off.invoke(UNSAFE, owner, name), value);
        } catch (Throwable t) {
            throw new RuntimeException("modern189: cannot set " + owner.getName() + "." + name, t);
        }
    }

    private static MethodHandle put(MethodHandles.Lookup l, Class<?> u, String name, Class<?> type) throws ReflectiveOperationException {
        return l.findVirtual(u, name, MethodType.methodType(void.class, Object.class, long.class, type)).bindTo(UNSAFE);
    }

    /** Sets field f on target (null for static) to value, ignoring final and access checks. */
    public static void set(Field f, Object target, Object value) {
        try {
            Object base;
            long off;
            if (Modifier.isStatic(f.getModifiers())) {
                ENSURE_INIT.invoke(f.getDeclaringClass());
                base = STATIC_BASE.invoke(f);
                off = (long) STATIC_OFFSET.invoke(f);
            } else {
                base = target;
                off = (long) OBJECT_OFFSET.invoke(f);
            }
            Class<?> t = f.getType();
            if (!t.isPrimitive()) PUT_REF.invoke(base, off, value);
            else if (t == int.class) PUT_INT.invoke(base, off, ((Number) value).intValue());
            else if (t == long.class) PUT_LONG.invoke(base, off, ((Number) value).longValue());
            else if (t == boolean.class) PUT_BOOL.invoke(base, off, (boolean) (Boolean) value);
            else if (t == byte.class) PUT_BYTE.invoke(base, off, ((Number) value).byteValue());
            else if (t == short.class) PUT_SHORT.invoke(base, off, ((Number) value).shortValue());
            else if (t == char.class) PUT_CHAR.invoke(base, off, (char) (Character) value);
            else if (t == float.class) PUT_FLOAT.invoke(base, off, ((Number) value).floatValue());
            else PUT_DOUBLE.invoke(base, off, ((Number) value).doubleValue());
        } catch (Throwable t) {
            throw new RuntimeException("modern189: cannot set " + f, t);
        }
    }
}

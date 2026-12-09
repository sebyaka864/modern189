package org.lwjgl.legacy;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

import org.lwjgl.opengl.ARBShaderObjects;
import org.lwjgl.opengl.GL20;

/** LWJGL 2 GL entry points whose shape LWJGL 3 changed; the agent adds aliases that call these. */
public final class GLCompat {
    private GLCompat() {}

    private static String text(ByteBuffer source) {
        ByteBuffer b = source.duplicate();
        byte[] data = new byte[b.remaining()];
        b.get(data);
        return new String(data, StandardCharsets.UTF_8);
    }

    public static void glShaderSource(int shader, ByteBuffer source) {
        GL20.glShaderSource(shader, text(source));
    }

    public static void glShaderSourceARB(int shader, ByteBuffer source) {
        ARBShaderObjects.glShaderSourceARB(shader, text(source));
    }
}

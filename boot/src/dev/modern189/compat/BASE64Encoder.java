package dev.modern189.compat;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.Base64;

/** Drop-in for sun.misc.BASE64Encoder (removed in Java 9); old references are remapped here. */
public class BASE64Encoder {
    public BASE64Encoder() {}

    /** Single line, like the original encode(). */
    public String encode(byte[] data) {
        return Base64.getEncoder().encodeToString(data);
    }

    public String encode(ByteBuffer buf) {
        byte[] b = new byte[buf.remaining()];
        buf.get(b);
        return encode(b);
    }

    public void encode(byte[] data, OutputStream out) throws IOException {
        out.write(encode(data).getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
    }

    public void encode(InputStream in, OutputStream out) throws IOException {
        encode(in.readAllBytes(), out);
    }

    /** Wrapped at 76 characters with a trailing newline, like the original encodeBuffer(). */
    public String encodeBuffer(byte[] data) {
        String s = Base64.getMimeEncoder(76, "\n".getBytes()).encodeToString(data);
        return s + "\n";
    }

    public String encodeBuffer(ByteBuffer buf) {
        byte[] b = new byte[buf.remaining()];
        buf.get(b);
        return encodeBuffer(b);
    }

    public void encodeBuffer(byte[] data, OutputStream out) throws IOException {
        out.write(encodeBuffer(data).getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
    }

    public void encodeBuffer(InputStream in, OutputStream out) throws IOException {
        encodeBuffer(in.readAllBytes(), out);
    }
}

package dev.modern189.compat;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Drop-in for sun.misc.BASE64Decoder (removed in Java 9); old references are remapped here. */
public class BASE64Decoder {
    public BASE64Decoder() {}

    /** Lenient like the original: line breaks and other whitespace are ignored. */
    public byte[] decodeBuffer(String s) throws IOException {
        try {
            return Base64.getMimeDecoder().decode(s);
        } catch (IllegalArgumentException e) {
            throw new IOException(e.getMessage(), e);
        }
    }

    public byte[] decodeBuffer(InputStream in) throws IOException {
        return decodeBuffer(new String(in.readAllBytes(), StandardCharsets.ISO_8859_1));
    }

    public ByteBuffer decodeBufferToByteBuffer(String s) throws IOException {
        return ByteBuffer.wrap(decodeBuffer(s));
    }

    public ByteBuffer decodeBufferToByteBuffer(InputStream in) throws IOException {
        return ByteBuffer.wrap(decodeBuffer(in));
    }

    public void decodeBuffer(InputStream in, OutputStream out) throws IOException {
        out.write(decodeBuffer(in));
    }
}

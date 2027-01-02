import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Makes the fields a mod's access transformer names public in the jar the mod is compiled against, as Forge does
 * when the game runs: WidenAccess <x_at.cfg> <fields.csv> <in.jar> <out.jar>
 */
// shortcut: fields only, add methods when a port's _at.cfg names one
public class WidenAccess {
    public static void main(String[] args) throws Exception {
        Map<String, String> names = new HashMap<>();
        for (String line : Files.readAllLines(Path.of(args[1]))) {
            String[] parts = line.split(",", 3);
            names.put(parts[0], parts[1]);
        }
        Map<String, Set<String>> wanted = new HashMap<>();
        for (String line : Files.readAllLines(Path.of(args[0]))) {
            line = line.replaceAll("#.*", "").trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\s+");
            if (!parts[0].matches("public(-f)?") || parts.length != 3 || !parts[2].startsWith("field_")) {
                throw new IllegalArgumentException("not supported: " + line);
            }
            wanted.computeIfAbsent(parts[1].replace('.', '/') + ".class", k -> new HashSet<>())
                    .add(names.getOrDefault(parts[2], parts[2]) + parts[0].substring("public".length()));
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipFile in = new ZipFile(args[2]); ZipOutputStream out = new ZipOutputStream(bytes)) {
            out.setLevel(1);
            for (ZipEntry entry : Collections.list(in.entries())) {
                byte[] data;
                try (InputStream stream = in.getInputStream(entry)) {
                    data = stream.readAllBytes();
                }
                Set<String> fields = wanted.remove(entry.getName());
                if (fields != null) {
                    data = widen(data, fields);
                    if (!fields.isEmpty()) {
                        throw new IllegalArgumentException("no " + fields + " in " + entry.getName());
                    }
                }
                out.putNextEntry(new ZipEntry(entry.getName()));
                out.write(data);
            }
        }
        if (!wanted.isEmpty()) {
            throw new IllegalArgumentException("no " + wanted.keySet());
        }
        Files.write(Path.of(args[3]), bytes.toByteArray());
    }

    private static byte[] widen(byte[] data, Set<String> fields) {
        ClassWriter writer = new ClassWriter(0);
        new ClassReader(data).accept(new ClassVisitor(Opcodes.ASM5, writer) {
            @Override
            public FieldVisitor visitField(int access, String name, String desc, String signature, Object value) {
                boolean notFinal = fields.remove(name + "-f");
                if (notFinal || fields.remove(name)) {
                    access = access & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED | (notFinal ? Opcodes.ACC_FINAL : 0)) | Opcodes.ACC_PUBLIC;
                }
                return super.visitField(access, name, desc, signature, value);
            }
        }, 0);
        return writer.toByteArray();
    }
}

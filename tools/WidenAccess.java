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
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Makes the fields and methods a mod's access transformer names public in the jar the mod is compiled against, as Forge does
 * when the game runs: WidenAccess <x_at.cfg> <folder with fields.csv and methods.csv> <in.jar> <out.jar>
 */
public class WidenAccess {
    public static void main(String[] args) throws Exception {
        Map<String, String> names = new HashMap<>();
        for (String file : new String[] {"fields.csv", "methods.csv"}) {
            for (String line : Files.readAllLines(Path.of(args[1], file))) {
                String[] parts = line.split(",", 3);
                names.put(parts[0], parts[1]);
            }
        }
        Map<String, Set<String>> wanted = new HashMap<>();
        for (String line : Files.readAllLines(Path.of(args[0]))) {
            line = line.replaceAll("#.*", "").trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\s+");
            if (!parts[0].matches("public(-f)?") || parts.length != 3 || !parts[2].matches("field_\\w+|func_\\w+\\(.*")) {
                throw new IllegalArgumentException("not supported: " + line);
            }
            String name = parts[2].replaceAll("\\(.*", "");
            wanted.computeIfAbsent(parts[1].replace('.', '/') + ".class", k -> new HashSet<>())
                    .add(names.getOrDefault(name, name) + parts[2].substring(name.length()) + parts[0].substring("public".length()));
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipFile in = new ZipFile(args[2]); ZipOutputStream out = new ZipOutputStream(bytes)) {
            out.setLevel(1);
            for (ZipEntry entry : Collections.list(in.entries())) {
                byte[] data;
                try (InputStream stream = in.getInputStream(entry)) {
                    data = stream.readAllBytes();
                }
                Set<String> members = wanted.remove(entry.getName());
                if (members != null) {
                    data = widen(data, members);
                    if (!members.isEmpty()) {
                        throw new IllegalArgumentException("no " + members + " in " + entry.getName());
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

    private static byte[] widen(byte[] data, Set<String> members) {
        ClassWriter writer = new ClassWriter(0);
        new ClassReader(data).accept(new ClassVisitor(Opcodes.ASM5, writer) {
            @Override
            public FieldVisitor visitField(int access, String name, String desc, String signature, Object value) {
                return super.visitField(access(access, name), name, desc, signature, value);
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                return super.visitMethod(access(access, name + desc), name, desc, signature, exceptions);
            }

            private int access(int access, String member) {
                boolean notFinal = members.remove(member + "-f");
                return notFinal || members.remove(member)
                        ? access & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED | (notFinal ? Opcodes.ACC_FINAL : 0)) | Opcodes.ACC_PUBLIC : access;
            }
        }, 0);
        return writer.toByteArray();
    }
}

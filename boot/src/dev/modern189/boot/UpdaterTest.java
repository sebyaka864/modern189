package dev.modern189.boot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * java -cp build/boot.jar dev.modern189.boot.UpdaterTest <prism zip> <work dir> [<published version to download>]
 * Builds an "old" instance from the zip (older version names, a world, options, a custom instance.cfg, one old jar
 * held open like Windows does while the game runs), updates it with the zip and checks the result.
 */
public final class UpdaterTest {
    public static void main(String[] args) throws Exception {
        Path zip = Path.of(args[0]).toAbsolutePath();
        Path work = Path.of(args[1]).toAbsolutePath();
        List<String> failures = new ArrayList<>();
        deleteTree(work);
        Path instance = work.resolve("instance");
        Path game = instance.resolve("minecraft");
        List<String> newJars = new ArrayList<>();
        try (ZipFile z = new ZipFile(zip.toFile())) {
            String json = new String(z.getInputStream(z.getEntry("modern189/patches/dev.modern189.json")).readAllBytes());
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"version\":\\s*\"([^\"]+)\"").matcher(json);
            if (!m.find()) {
                throw new IllegalStateException("no version in patches/dev.modern189.json");
            }
            String version = "-" + m.group(1) + ".jar";
            for (Enumeration<? extends ZipEntry> it = z.entries(); it.hasMoreElements(); ) {
                ZipEntry e = it.nextElement();
                if (e.isDirectory()) {
                    continue;
                }
                String rel = e.getName().substring("modern189/".length());
                Path target = instance.resolve(rel);
                if (rel.endsWith(".jar")) {
                    newJars.add(rel);
                    String name = target.getFileName().toString();
                    name = name.endsWith(version) ? name.replace(version, "-0.0.1-old.jar")
                            : name.replaceFirst("-[0-9][^-]*\\.jar$", "-0.0.1-old.jar");
                    target = target.resolveSibling(name);
                }
                Files.createDirectories(target.getParent());
                Files.copy(z.getInputStream(e), target);
            }
        }
        Files.writeString(instance.resolve("patches/dev.modern189.json"), "{\"old\": true}");
        Files.writeString(instance.resolve("instance.cfg"), "MaxMemAlloc=6144\n");
        Files.createDirectories(game.resolve("saves/World"));
        Files.writeString(game.resolve("saves/World/level.dat"), "world");
        Files.writeString(game.resolve("options.txt"), "lang:ro_RO\n");
        Files.createDirectories(game.resolve("mods"));
        Files.writeString(game.resolve("mods/othermod-1.0.jar"), "other mod");
        Files.writeString(game.resolve("mods/ninefix-0.0.1-old.jar"), "NineFix, which came in the zip until 1.0.12");
        Path lockedJar = instance.resolve("libraries/fmlplugin-0.0.1-old.jar");

        List<Path> locked;
        try (ZipFile held = new ZipFile(lockedJar.toFile())) {
            locked = Updater.apply(instance, game, zip);
        }
        for (String rel : newJars) {
            Path p = rel.startsWith("minecraft/") ? game.resolve(rel.substring("minecraft/".length())) : instance.resolve(rel);
            check(Files.isRegularFile(p), "missing " + rel, failures);
        }
        try (ZipFile z = new ZipFile(zip.toFile())) {
            byte[] expected = z.getInputStream(z.getEntry("modern189/patches/dev.modern189.json")).readAllBytes();
            check(java.util.Arrays.equals(expected, Files.readAllBytes(instance.resolve("patches/dev.modern189.json"))),
                    "patches/dev.modern189.json not replaced", failures);
        }
        check(Files.readString(instance.resolve("instance.cfg")).equals("MaxMemAlloc=6144\n"), "instance.cfg changed", failures);
        check(Files.readString(game.resolve("saves/World/level.dat")).equals("world"), "world changed", failures);
        check(Files.readString(game.resolve("options.txt")).equals("lang:ro_RO\n"), "options.txt changed", failures);
        check(Files.isRegularFile(game.resolve("mods/othermod-1.0.jar")), "other mod removed", failures);
        check(!Files.exists(game.resolve("mods/ninefix-0.0.1-old.jar")), "old NineFix still in mods", failures);
        check(!Files.exists(instance.resolve("libraries/boot-0.0.1-old.jar")), "old boot jar kept", failures);
        check(!Files.exists(instance.resolve("libraries/forge-1.8.9-11.15.1.2318-1.8.9-universal-m189-0.0.1-old.jar")),
                "old Forge jar kept", failures);
        boolean lockSeen = !locked.isEmpty();
        // On systems that let open files go (not Windows), nothing is left for the next start.
        if (lockSeen) {
            check(locked.size() == 1 && locked.get(0).equals(lockedJar), "unexpected locked list " + locked, failures);
            check(Files.isRegularFile(instance.resolve(".modern189-update-pending.txt")), "pending list missing", failures);
            Updater.finishPending(instance, game);
            check(!Files.exists(lockedJar), "locked jar not removed on the next start", failures);
            check(!Files.exists(instance.resolve(".modern189-update-pending.txt")), "pending list left behind", failures);
        }
        String download = "";
        if (args.length > 2) {
            Path downloaded = work.resolve("download.zip");
            long start = System.nanoTime();
            Updater.download(args[2], downloaded);
            try (ZipFile z = new ZipFile(downloaded.toFile())) {
                check(z.getEntry("modern189/mmc-pack.json") != null, "downloaded zip has no mmc-pack.json", failures);
            }
            download = String.format(", downloaded v%s (%d KB, %d ms)", args[2], Files.size(downloaded) / 1024,
                    (System.nanoTime() - start) / 1_000_000);
        }
        System.out.println("[modern189] RESULT updater " + (failures.isEmpty() ? "PASS" : "FAIL " + failures) + " "
                + newJars.size() + " jars in place, old ones removed" + (lockSeen ? " (one held open until the next start)" : "")
                + ", world, options and instance.cfg kept" + download);
        deleteTree(work);
        System.exit(failures.isEmpty() ? 0 : 1);
    }

    private static void check(boolean ok, String message, List<String> failures) {
        if (!ok) {
            failures.add(message);
        }
    }

    private static void deleteTree(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path p : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(p);
            }
        }
    }
}

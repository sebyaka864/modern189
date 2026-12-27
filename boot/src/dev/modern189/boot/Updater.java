package dev.modern189.boot;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Updates a Prism Launcher / MultiMC instance in place from a release's Prism zip, while the game runs.
 *
 * Every jar the zip brings carries its version in its file name, so new jars never collide with the open ones;
 * then patches/*.json and mmc-pack.json point the launcher at them for the next start. Jars of older versions
 * that Windows keeps locked are listed in a pending file and deleted by the agent on the next start, before FML
 * opens anything (two versions of a jar must never meet). instance.cfg, saves and options stay untouched.
 */
public final class Updater {
    private Updater() {}

    private static final String DOWNLOAD = "https://github.com/sebyaka864/modern189/releases/download/v%1$s/modern189-%1$s-prism.zip";
    private static final String PREFIX = "modern189/";
    private static final String PENDING = ".modern189-update-pending.txt";
    private static final Pattern VERSION = Pattern.compile("[0-9A-Za-z.+-]{1,40}");
    private static final Pattern OWN_LIBRARY = Pattern.compile("(boot|lwjgl2shim|log4jshim|guavashim|fmlplugin)-.+\\.jar"
            + "|forge-1\\.8\\.9-11\\.15\\.1\\.2318-1\\.8\\.9-universal.*\\.jar");
    /** Its fixes are in modern189 since 1.0.13: an update takes the old jar out of mods/. */
    private static final Pattern OWN_MOD = Pattern.compile("ninefix-.+\\.jar");

    private static volatile String state = "idle";
    private static volatile int percent;

    /** The instance folder when the game runs from a Prism/MultiMC instance made from a modern189 zip, else null. */
    public static Path instanceDir() {
        Path instance = gameDir().getParent();
        return instance != null && Files.isRegularFile(instance.resolve("mmc-pack.json"))
                && Files.isRegularFile(instance.resolve("patches/dev.modern189.json")) ? instance : null;
    }

    private static Path gameDir() {
        return Path.of("").toAbsolutePath();
    }

    /** idle, downloading:<percent>, ready or failed:<reason>. */
    public static String status() {
        String s = state;
        return s.equals("downloading") ? "downloading:" + percent : s;
    }

    /** Downloads and applies the given release in the background; false when it cannot start. */
    public static synchronized boolean start(String version) {
        Path instance = instanceDir();
        if (instance == null || !VERSION.matcher(version).matches()
                || state.equals("downloading") || state.equals("ready")) {
            return false;
        }
        state = "downloading";
        percent = 0;
        Thread thread = new Thread(() -> {
            Path zip = instance.resolve(".modern189-update.zip");
            try {
                download(version, zip);
                apply(instance, gameDir(), zip);
                state = "ready";
                System.out.println("[modern189] update to " + version + " installed, it takes effect on the next start");
            } catch (Exception e) {
                state = "failed:" + e.getMessage();
                System.out.println("[modern189] update to " + version + " failed: " + e);
            } finally {
                try {
                    Files.deleteIfExists(zip);
                } catch (IOException ignored) {
                }
            }
        }, "modern189 updater");
        thread.setDaemon(true);
        thread.start();
        return true;
    }

    static void download(String version, Path target) throws IOException, InterruptedException {
        HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(java.time.Duration.ofSeconds(15)).build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(String.format(DOWNLOAD, version)))
                .header("User-Agent", "modern189-updater").build();
        HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream in = response.body()) {
            if (response.statusCode() != 200) {
                throw new IOException("HTTP " + response.statusCode() + " for " + request.uri());
            }
            long total = response.headers().firstValueAsLong("Content-Length").orElse(-1);
            Path tmp = target.resolveSibling(target.getFileName() + ".part");
            try (var out = Files.newOutputStream(tmp)) {
                byte[] buffer = new byte[1 << 16];
                long done = 0;
                for (int n; (n = in.read(buffer)) > 0; ) {
                    out.write(buffer, 0, n);
                    done += n;
                    if (total > 0) {
                        percent = (int) (done * 100 / total);
                    }
                }
            }
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Copies the zip's instance files into the instance; returns the old jars that could not be deleted yet. */
    static List<Path> apply(Path instance, Path gameDir, Path zip) throws IOException {
        Set<String> libraries = new HashSet<>(), mods = new HashSet<>();
        try (ZipFile z = new ZipFile(zip.toFile())) {
            if (z.getEntry(PREFIX + "mmc-pack.json") == null || z.getEntry(PREFIX + "patches/dev.modern189.json") == null) {
                throw new IOException("not a modern189 Prism zip");
            }
            List<ZipEntry> metadata = new ArrayList<>();
            for (Enumeration<? extends ZipEntry> it = z.entries(); it.hasMoreElements(); ) {
                ZipEntry e = it.nextElement();
                String rel = e.getName().startsWith(PREFIX) ? e.getName().substring(PREFIX.length()) : "";
                if (e.isDirectory() || rel.isEmpty() || rel.equals("instance.cfg")) {
                    continue;
                }
                Path target;
                if (rel.startsWith("minecraft/mods/")) {
                    target = inside(gameDir, rel.substring("minecraft/".length()));
                    mods.add(target.getFileName().toString());
                } else if (rel.startsWith("minecraft/")) {
                    continue;
                } else {
                    target = inside(instance, rel);
                    if (rel.startsWith("libraries/")) {
                        libraries.add(target.getFileName().toString());
                    }
                }
                if (rel.endsWith(".json")) {
                    metadata.add(e);
                } else if (!Files.exists(target)) {
                    write(z, e, target);
                }
            }
            // Launcher metadata last: until it is replaced, the instance still starts the old version.
            for (ZipEntry e : metadata) {
                write(z, e, inside(instance, e.getName().substring(PREFIX.length())));
            }
        }
        List<Path> locked = new ArrayList<>();
        removeOld(instance.resolve("libraries"), OWN_LIBRARY, libraries, locked);
        removeOld(gameDir.resolve("mods"), OWN_MOD, mods, locked);
        Path pending = instance.resolve(PENDING);
        if (locked.isEmpty()) {
            Files.deleteIfExists(pending);
        } else {
            List<String> lines = new ArrayList<>();
            for (Path p : locked) {
                lines.add(p.toAbsolutePath().toString());
            }
            Files.write(pending, lines, StandardCharsets.UTF_8);
        }
        return locked;
    }

    private static void removeOld(Path dir, Pattern own, Set<String> keep, List<Path> locked) throws IOException {
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> files = Files.list(dir)) {
            for (Path p : (Iterable<Path>) files::iterator) {
                String name = p.getFileName().toString();
                if (own.matcher(name).matches() && !keep.contains(name)) {
                    try {
                        Files.delete(p);
                    } catch (IOException e) {
                        locked.add(p);
                    }
                }
            }
        }
    }

    /** Called by the agent at start: deletes the old jars a previous update could not delete while they were open. */
    public static void finishPending() {
        Path instance = instanceDir();
        if (instance != null) {
            finishPending(instance, gameDir());
        }
    }

    static void finishPending(Path instance, Path gameDir) {
        Path pending = instance.resolve(PENDING);
        if (!Files.isRegularFile(pending)) {
            return;
        }
        try {
            for (String line : Files.readAllLines(pending, StandardCharsets.UTF_8)) {
                Path p = Path.of(line.trim()).toAbsolutePath().normalize();
                String name = p.getFileName().toString();
                if ((p.startsWith(instance) || p.startsWith(gameDir)) && (OWN_LIBRARY.matcher(name).matches()
                        || OWN_MOD.matcher(name).matches())) {
                    Files.deleteIfExists(p);
                    System.out.println("[modern189] update: removed old " + name);
                }
            }
            Files.delete(pending);
        } catch (IOException | RuntimeException e) {
            System.out.println("[modern189] update: cannot finish removing old files: " + e);
        }
    }

    private static Path inside(Path base, String rel) throws IOException {
        Path target = base.resolve(rel).normalize();
        if (!target.startsWith(base.normalize())) {
            throw new IOException("bad path in zip: " + rel);
        }
        return target;
    }

    private static void write(ZipFile z, ZipEntry e, Path target) throws IOException {
        Files.createDirectories(target.getParent());
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        try (InputStream in = z.getInputStream(e)) {
            Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
        }
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
    }
}

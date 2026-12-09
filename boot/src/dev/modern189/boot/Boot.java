package dev.modern189.boot;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Entry point for running Forge 1.8.9 on modern Java.
 *
 * LaunchWrapper casts its own class loader to URLClassLoader, which the JDK app loader
 * stopped being in Java 9. We load the game classpath (read from -Dm189.classpath=<file>)
 * into a real URLClassLoader and start LaunchWrapper from inside it.
 */
public final class Boot {
    private Boot() {}

    /** The loader holding the game classpath; handed to mods that ask for the "system" class loader. */
    static volatile URLClassLoader gameLoader;

    public static void main(String[] args) throws Throwable {
        String cpFile = System.getProperty("m189.classpath");
        if (cpFile == null) {
            throw new IllegalStateException("-Dm189.classpath=<file> is required");
        }
        List<URL> urls = new ArrayList<>();
        for (String entry : Files.readString(Path.of(cpFile)).trim().split(File.pathSeparator)) {
            if (!entry.isBlank()) {
                urls.add(new File(entry.trim()).toURI().toURL());
            }
        }
        // Make the game classpath visible to code that reads java.class.path (FML scans it).
        StringBuilder cp = new StringBuilder(System.getProperty("java.class.path"));
        for (URL u : urls) {
            cp.append(File.pathSeparator).append(new File(u.toURI()).getPath());
        }
        System.setProperty("java.class.path", cp.toString());

        URLClassLoader loader = new URLClassLoader("m189-game", urls.toArray(new URL[0]),
                ClassLoader.getSystemClassLoader()); // parent sees our Hooks; the app classpath holds only boot.jar
        gameLoader = loader;
        Thread.currentThread().setContextClassLoader(loader);
        Method main = loader.loadClass("net.minecraft.launchwrapper.Launch").getMethod("main", String[].class);
        main.invoke(null, (Object) args);
    }
}

package dev.modern189.boot;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Entry point for running Forge 1.8.9 on modern Java.
 *
 * LaunchWrapper casts its own class loader to URLClassLoader, which the JDK app loader stopped being in
 * Java 9, so LaunchWrapper is started from a URLClassLoader holding the game classpath. That classpath comes
 * from -Dm189.classpath=<file> (tools/launch.ps1) or, when the property is absent, from java.class.path
 * (Prism Launcher and other launchers that put every library on the JVM classpath).
 */
public final class Boot {
    private Boot() {}

    /** The loader holding the game classpath; handed to mods that ask for the "system" class loader. */
    static volatile URLClassLoader gameLoader;

    public static void main(String[] args) throws Throwable {
        dropLegacyLogConfig();
        String coreMods = System.getProperty("fml.coreMods.load", "");
        System.setProperty("fml.coreMods.load",
                coreMods.isEmpty() ? "modern189.fml.Modern189Plugin" : coreMods + ",modern189.fml.Modern189Plugin");
        String cpFile = System.getProperty("m189.classpath");
        List<URL> urls = new ArrayList<>();
        if (cpFile != null) {
            StringBuilder cp = new StringBuilder(System.getProperty("java.class.path"));
            for (String entry : Files.readString(Path.of(cpFile)).trim().split(File.pathSeparator)) {
                if (!entry.isBlank()) {
                    urls.add(new File(entry.trim()).toURI().toURL());
                    cp.append(File.pathSeparator).append(entry.trim());
                }
            }
            System.setProperty("java.class.path", cp.toString()); // FML scans java.class.path for mods
        } else {
            Path self = Path.of(Boot.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
                if (!entry.isBlank() && !Path.of(entry).toAbsolutePath().equals(self.toAbsolutePath())) {
                    urls.add(new File(entry).toURI().toURL());
                }
            }
        }
        URLClassLoader loader = new GameLoader(urls.toArray(new URL[0]));
        gameLoader = loader;
        Thread.currentThread().setContextClassLoader(loader);
        Method main = loader.loadClass("net.minecraft.launchwrapper.Launch").getMethod("main", String[].class);
        main.invoke(null, (Object) args);
    }

    /**
     * Launchers pass Mojang's client-1.7.xml, written for Log4j 2.0-beta9. Its XMLLayout needs Jackson in
     * current Log4j and it hides Forge's own log files, so Forge's log4j2.xml is used instead.
     */
    private static void dropLegacyLogConfig() {
        String cfg = System.getProperty("log4j.configurationFile");
        if (cfg == null) {
            return;
        }
        try {
            if (Files.readString(Path.of(cfg)).contains("<XMLLayout")) {
                System.clearProperty("log4j.configurationFile");
            }
        } catch (IOException | RuntimeException ignored) {
        }
    }

    /**
     * Child-first, so that the game classes are defined here even when the app loader holds the same jars.
     * Our own classes always come from the app loader, so hooks and their state exist once.
     */
    static final class GameLoader extends URLClassLoader {
        static {
            registerAsParallelCapable();
        }

        GameLoader(URL[] urls) {
            super("m189-game", urls, ClassLoader.getSystemClassLoader());
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (name.startsWith("java.") || name.startsWith("dev.modern189.boot.")) {
                return super.loadClass(name, resolve);
            }
            synchronized (getClassLoadingLock(name)) {
                Class<?> c = findLoadedClass(name);
                if (c == null) {
                    try {
                        c = findClass(name);
                    } catch (ClassNotFoundException e) {
                        return super.loadClass(name, resolve);
                    }
                }
                if (resolve) {
                    resolveClass(c);
                }
                return c;
            }
        }

        @Override
        public URL getResource(String name) {
            URL u = findResource(name);
            // The game asks for thousands of files that are not there (a .mcmeta for every picture and model), and Java
            // looks for each in every module of its own, which hold no assets.
            return u != null || name.startsWith("assets/") ? u : super.getResource(name);
        }

        @Override
        public Enumeration<URL> getResources(String name) throws IOException {
            Set<URL> all = new LinkedHashSet<>(Collections.list(findResources(name)));
            all.addAll(Collections.list(getParent().getResources(name)));
            return Collections.enumeration(all);
        }
    }
}

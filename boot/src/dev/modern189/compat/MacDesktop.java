package dev.modern189.compat;

import java.io.File;
import java.io.IOException;
import java.net.URI;

/**
 * java.awt.Desktop on macOS (see Remaps), where Java's own windows cannot run beside the game's: links and files are
 * opened by macOS's own command.
 */
public final class MacDesktop {
    public enum Action { OPEN, EDIT, PRINT, MAIL, BROWSE }

    private static final MacDesktop DESKTOP = new MacDesktop();

    private MacDesktop() {}

    public static boolean isDesktopSupported() {
        return true;
    }

    public static MacDesktop getDesktop() {
        return DESKTOP;
    }

    public boolean isSupported(Action action) {
        return action != Action.PRINT;
    }

    public void browse(URI uri) throws IOException {
        if (!uri.isAbsolute()) {
            throw new IOException("not a whole address: " + uri);
        }
        start(uri.toString());
    }

    public void mail(URI uri) throws IOException {
        browse(uri);
    }

    public void open(File file) throws IOException {
        start(file.getAbsolutePath());
    }

    public void edit(File file) throws IOException {
        open(file);
    }

    private static void start(String what) throws IOException {
        new ProcessBuilder("/usr/bin/open", what).start();
    }
}

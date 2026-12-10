package dev.modern189.boot;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;

/**
 * Dark or light window title bar matching the Windows "app mode" setting, like Cleanroom does.
 * Reads HKCU\...\Themes\Personalize\AppsUseLightTheme and sets DWMWA_USE_IMMERSIVE_DARK_MODE on the
 * game window through the Java FFM API (no extra natives). Called from lwjgl2shim's Display.
 */
public final class WindowTheme {
    private WindowTheme() {}

    private static final long HKEY_CURRENT_USER = 0x80000001L;
    private static final int RRF_RT_REG_DWORD = 0x10;
    private static final int DWMWA_USE_IMMERSIVE_DARK_MODE = 20;
    private static final int DWMWA_USE_IMMERSIVE_DARK_MODE_OLD = 19; // Windows 10 before 20H1

    private static MethodHandle regGetValue, dwmSetAttribute;
    private static boolean unavailable;
    private static Boolean lastDark;

    private static synchronized boolean init() {
        if (unavailable) {
            return false;
        }
        if (dwmSetAttribute != null) {
            return true;
        }
        try {
            Linker linker = Linker.nativeLinker();
            Arena global = Arena.global();
            SymbolLookup advapi = SymbolLookup.libraryLookup("advapi32", global);
            SymbolLookup dwm = SymbolLookup.libraryLookup("dwmapi", global);
            // LSTATUS RegGetValueW(HKEY, LPCWSTR subKey, LPCWSTR value, DWORD flags, LPDWORD type, PVOID data, LPDWORD size)
            regGetValue = linker.downcallHandle(advapi.find("RegGetValueW").orElseThrow(),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS,
                            ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS,
                            ValueLayout.ADDRESS));
            // HRESULT DwmSetWindowAttribute(HWND, DWORD attribute, LPCVOID value, DWORD size)
            dwmSetAttribute = linker.downcallHandle(dwm.find("DwmSetWindowAttribute").orElseThrow(),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.JAVA_INT,
                            ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
            return true;
        } catch (Throwable t) {
            unavailable = true;
            return false;
        }
    }

    /** True when Windows apps should use the dark theme (AppsUseLightTheme == 0). */
    public static boolean systemDark() {
        if (!init()) {
            return false;
        }
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment key = wide(arena, "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize");
            MemorySegment value = wide(arena, "AppsUseLightTheme");
            MemorySegment data = arena.allocate(ValueLayout.JAVA_INT);
            MemorySegment size = arena.allocate(ValueLayout.JAVA_INT);
            size.set(ValueLayout.JAVA_INT, 0, 4);
            int rc = (int) regGetValue.invokeExact(HKEY_CURRENT_USER, key, value, RRF_RT_REG_DWORD,
                    MemorySegment.NULL, data, size);
            return rc == 0 && data.get(ValueLayout.JAVA_INT, 0) == 0;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Applies the current Windows theme to the title bar of the window {@code hwnd}. */
    public static void apply(long hwnd) {
        if (hwnd == 0 || !ClientTweaks.config("windowTheme", true) || !init()) {
            return;
        }
        boolean dark = systemDark();
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment flag = arena.allocate(ValueLayout.JAVA_INT);
            flag.set(ValueLayout.JAVA_INT, 0, dark ? 1 : 0);
            int hr = (int) dwmSetAttribute.invokeExact(hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE, flag, 4);
            if (hr != 0) {
                hr = (int) dwmSetAttribute.invokeExact(hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE_OLD, flag, 4);
            }
            if (!Boolean.valueOf(dark).equals(lastDark)) {
                lastDark = dark;
                System.out.println("[modern189] title bar theme: " + (dark ? "dark" : "light")
                        + (hr == 0 ? "" : " (DWM refused, hr=0x" + Integer.toHexString(hr) + ")"));
            }
        } catch (Throwable t) {
            // cosmetic only
        }
    }

    private static MemorySegment wide(Arena arena, String s) {
        MemorySegment m = arena.allocate((s.length() + 1L) * 2);
        for (int i = 0; i < s.length(); i++) {
            m.set(ValueLayout.JAVA_CHAR_UNALIGNED, i * 2L, s.charAt(i));
        }
        return m; // zero-terminated: arena memory starts zeroed
    }
}

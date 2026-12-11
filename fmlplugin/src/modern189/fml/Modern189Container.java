package modern189.fml;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.Arrays;
import java.util.Scanner;

import com.google.common.eventbus.EventBus;
import com.google.common.eventbus.Subscribe;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.DummyModContainer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.ICrashCallable;
import net.minecraftforge.fml.common.LoadController;
import net.minecraftforge.fml.common.ModMetadata;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

public class Modern189Container extends DummyModContainer {
    public static final String VERSION = readVersion();

    private static String readVersion() {
        InputStream in = Modern189Container.class.getResourceAsStream("/modern189.version");
        if (in == null) {
            return "dev";
        }
        try {
            return new Scanner(in, "UTF-8").useDelimiter("\\A").next().trim();
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }

    public Modern189Container() {
        super(new ModMetadata());
        ModMetadata meta = getMetadata();
        meta.modId = "modern189";
        meta.name = "modern189";
        meta.version = VERSION;
        meta.description = "Forge 1.8.9 on Java 25 with LWJGL 3 and current libraries, in the spirit of Cleanroom.\n\n"
                + "Mods run unmodified: a Java agent patches Forge, LaunchWrapper and mods as their classes load.";
        meta.authorList = Arrays.asList("sebyaka864");
        meta.url = "https://github.com/sebyaka864/modern189";
        meta.credits = "Cleanroom (inspiration), legacy-lwjgl3 (LWJGL 2 API shim)";
        meta.logoFile = "/assets/modern189/logo.png";
        meta.screenshots = new String[0];
    }

    @Override
    public boolean registerBus(EventBus bus, LoadController controller) {
        bus.register(this);
        return true;
    }

    @Override
    public String getGuiClassName() {
        return "modern189.fml.ConfigGuiFactory";
    }

    @Override
    public URL getUpdateUrl() {
        try {
            return new URL("https://raw.githubusercontent.com/sebyaka864/modern189/main/update.json");
        } catch (MalformedURLException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The modern189 Forge build carries this field (forge/patches/0001); Forge's own jar does not. */
    static boolean forgeFork() {
        try {
            Class.forName("net.minecraftforge.fml.common.launcher.FMLTweaker").getDeclaredField("MODERN189_FORK");
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    @Subscribe
    public void preInit(FMLPreInitializationEvent event) {
        FMLCommonHandler.instance().registerCrashCallable(new ICrashCallable() {
            @Override
            public String getLabel() {
                return "modern189";
            }

            @Override
            public String call() {
                return VERSION + " on Java " + System.getProperty("java.version") + " ("
                        + System.getProperty("java.vendor") + "), LWJGL " + org.lwjgl.Sys.getVersion() + ", "
                        + (forgeFork() ? "modern189 Forge build" : "official Forge jar")
                        + (System.getProperty("java.class.path", "").contains("lwjgl-2.") ? ", LWJGL 2 fallback" : "");
            }
        });
        if (FMLCommonHandler.instance().getSide().isClient()) {
            MenuTweaks tweaks = new MenuTweaks();
            MinecraftForge.EVENT_BUS.register(tweaks);
            MinecraftForge.EVENT_BUS.register(new ModListTweaks());
            MinecraftForge.EVENT_BUS.register(new UpdateButton());
            MinecraftForge.EVENT_BUS.register(new ConfigGui.Saver());
            try {
                ClientExtras.registerZoom();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("modern189: zoom key", e);
            }
            ClientExtras extras = new ClientExtras();
            MinecraftForge.EVENT_BUS.register(extras);
            FMLCommonHandler.instance().bus().register(extras);
            MinecraftForge.EVENT_BUS.register(new FastDebugText());
            if (MovementToggles.enabled()) {
                MovementToggles toggles = new MovementToggles();
                MinecraftForge.EVENT_BUS.register(toggles);
                FMLCommonHandler.instance().bus().register(toggles);
            }
            if (ShiftDrag.enabled()) {
                MinecraftForge.EVENT_BUS.register(new ShiftDrag());
            }
            tweaks.setWindowTitle();
            tweaks.disableRealmsNotifications();
            tweaks.disableAnaglyph();
            tweaks.disableSnooper();
            tweaks.disableTwitchKeys();
        }
    }
}

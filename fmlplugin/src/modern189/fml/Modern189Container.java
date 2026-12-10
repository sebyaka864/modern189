package modern189.fml;

import java.util.Arrays;

import com.google.common.eventbus.EventBus;
import com.google.common.eventbus.Subscribe;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.DummyModContainer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.LoadController;
import net.minecraftforge.fml.common.ModMetadata;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

public class Modern189Container extends DummyModContainer {
    public static final String VERSION = "0.5.0";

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

    @Subscribe
    public void preInit(FMLPreInitializationEvent event) {
        if (FMLCommonHandler.instance().getSide().isClient()) {
            MenuTweaks tweaks = new MenuTweaks();
            MinecraftForge.EVENT_BUS.register(tweaks);
            tweaks.setWindowTitle();
        }
    }
}

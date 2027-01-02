package squeek.appleskin;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod(modid = AppleSkin.MODID, name = "AppleSkin", useMetadata = true, acceptedMinecraftVersions = "[1.8.9]", acceptableRemoteVersions = "*")
public class AppleSkin {
    public static final String MODID = "appleskin";

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) throws Exception {
        FoodSync.init();
        // AppleCore draws all of this itself.
        if (event.getSide() == Side.CLIENT && !Loader.isModLoaded("AppleCore")) {
            MinecraftForge.EVENT_BUS.register(new HungerBar());
            if (getClass().getResource("/net/minecraftforge/client/event/RenderTooltipEvent.class") != null) {
                // By name: on a Forge without the event, this class cannot be loaded.
                MinecraftForge.EVENT_BUS.register(Class.forName("squeek.appleskin.FoodTooltip").newInstance());
            }
        }
    }
}

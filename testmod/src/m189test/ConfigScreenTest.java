package m189test;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.Properties;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Mods > modern189 > Config: opens through Forge's gui factory, draws, and saves through the Done button's event. */
public final class ConfigScreenTest {
    static void register() {
        FMLCommonHandler.instance().bus().register(new ConfigScreenTest());
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        FMLCommonHandler.instance().bus().unregister(this);
        try {
            Class<?> minecraft = Class.forName("net.minecraft.client.Minecraft");
            Class<?> guiScreen = Class.forName("net.minecraft.client.gui.GuiScreen");
            Object mc = minecraft.getMethod("func_71410_x").invoke(null);
            Object handler = Class.forName("net.minecraftforge.fml.client.FMLClientHandler").getMethod("instance").invoke(null);
            Object factory = null;
            for (Method m : handler.getClass().getMethods()) {
                if (m.getName().equals("getGuiFactoryFor")) {
                    factory = m.invoke(handler, Loader.instance().getIndexedModList().get("modern189"));
                }
            }
            Class<?> screenClass = (Class<?>) factory.getClass().getMethod("mainConfigGuiClass").invoke(factory);
            Object screen = screenClass.getConstructor(guiScreen).newInstance(new Object[] {null});
            Method display = minecraft.getMethod("func_147108_a", guiScreen);
            display.invoke(mc, screen);
            screen.getClass().getMethod("func_73863_a", int.class, int.class, float.class).invoke(screen, 0, 0, 0f);
            boolean open = minecraft.getField("field_71462_r").get(mc) == screen;
            Method count = screenClass.getDeclaredMethod("shownCount");
            Method set = screenClass.getDeclaredMethod("setForTest", String.class, Object.class);
            count.setAccessible(true);
            set.setAccessible(true);
            int rows = (Integer) count.invoke(null);
            File file = new File(Loader.instance().getConfigDir(), "modern189.properties");
            set.invoke(null, "noHitDelayMultiplayer", Boolean.TRUE);
            MinecraftForge.EVENT_BUS.post(new ConfigChangedEvent.OnConfigChangedEvent("modern189", null, false, true));
            String on = read(file).getProperty("noHitDelayMultiplayer");
            set.invoke(null, "noHitDelayMultiplayer", Boolean.FALSE);
            MinecraftForge.EVENT_BUS.post(new ConfigChangedEvent.OnConfigChangedEvent("modern189", null, false, true));
            Properties after = read(file);
            display.invoke(mc, (Object) null);
            boolean comments = new java.util.Scanner(file, "ISO-8859-1").useDelimiter("\\A").next().contains("# noHitDelay");
            boolean ok = open && rows == 10 && "true".equals(on) && "false".equals(after.getProperty("noHitDelayMultiplayer"))
                    && "60".equals(after.getProperty("menuFramerate")) && comments;
            System.out.println("[m189test] RESULT modern189-config-screen " + (ok ? "PASS" : "FAIL") + " open: " + open + ", "
                    + rows + " options, noHitDelayMultiplayer saved as " + on + " then "
                    + after.getProperty("noHitDelayMultiplayer") + ", comments kept: " + comments);
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT modern189-config-screen FAIL " + t);
            t.printStackTrace();
        }
    }

    private static Properties read(File file) throws java.io.IOException {
        Properties props = new Properties();
        InputStream in = new FileInputStream(file);
        try {
            props.load(in);
        } finally {
            in.close();
        }
        return props;
    }
}
package m189test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * In-game benchmark, only with -Dm189.bench=true: opens (or creates) the fixed world "m189bench" as soon
 * as the main menu appears, then logs the FPS once per second ("[m189bench] fps N").
 * Minecraft classes are reached by reflection with their SRG names, since this mod is compiled
 * against the obfuscated jar.
 */
public final class Bench {
    private boolean started;
    private long lastLog;
    private long worldSince;

    static void install() {
        if (Boolean.getBoolean("m189.bench")) {
            Bench b = new Bench();
            MinecraftForge.EVENT_BUS.register(b);
            FMLCommonHandler.instance().bus().register(b);
            System.out.println("[m189bench] enabled");
        }
    }

    private static Object minecraft() throws Exception {
        return Class.forName("net.minecraft.client.Minecraft").getMethod("func_71410_x").invoke(null);
    }

    private boolean menuSeen;

    @SubscribeEvent
    public void onGui(GuiOpenEvent event) {
        if (event.gui != null && event.gui.getClass().getName().equals("net.minecraft.client.gui.GuiMainMenu")) {
            menuSeen = true;
        }
    }

    /** Called from the client tick once the main menu is really on screen (Minecraft fully initialised). */
    private void startWorld() throws Exception {
        started = true;
        Class<?> gameType = Class.forName("net.minecraft.world.WorldSettings$GameType");
        Class<?> worldType = Class.forName("net.minecraft.world.WorldType");
        Class<?> settings = Class.forName("net.minecraft.world.WorldSettings");
        @SuppressWarnings({"unchecked", "rawtypes"})
        Object creative = Enum.valueOf((Class) gameType, "CREATIVE");
        Object defaultType = worldType.getField("field_77137_b").get(null);
        Constructor<?> c = settings.getConstructor(long.class, gameType, boolean.class, boolean.class, worldType);
        Object ws = c.newInstance(189L, creative, true, false, defaultType);
        Object mc = minecraft();
        Method launch = mc.getClass().getMethod("func_71371_a", String.class, String.class, settings);
        System.out.println("[m189bench] loading world m189bench");
        launch.invoke(mc, "m189bench", "m189bench", ws);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Object mc = minecraft();
        if (!started) {
            Object screen = mc.getClass().getField("field_71462_r").get(mc);
            if (menuSeen && screen != null && screen.getClass().getName().equals("net.minecraft.client.gui.GuiMainMenu")) {
                startWorld();
            }
            return;
        }
        Field world = mc.getClass().getField("field_71441_e");
        if (world.get(mc) == null) {
            worldSince = 0;
            return;
        }
        long now = System.currentTimeMillis();
        if (worldSince == 0) {
            worldSince = now;
            System.out.println("[m189bench] in world");
        }
        if (now - lastLog >= 1000) {
            lastLog = now;
            Field fps = mc.getClass().getDeclaredField("field_71470_ab");
            fps.setAccessible(true);
            System.out.println("[m189bench] fps " + fps.getInt(null) + " t=" + (now - worldSince) / 1000);
        }
    }
}

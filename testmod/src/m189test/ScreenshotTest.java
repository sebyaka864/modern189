package m189test;

import java.io.File;
import java.lang.reflect.Method;

import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Takes a real screenshot (the F2 code path) once the game loop runs, and waits for the PNG to be written. */
public final class ScreenshotTest {
    static void register() {
        FMLCommonHandler.instance().bus().register(new ScreenshotTest());
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        FMLCommonHandler.instance().bus().unregister(this);
        try {
            Class<?> minecraftClass = Class.forName("net.minecraft.client.Minecraft");
            Object mc = minecraftClass.getMethod("func_71410_x").invoke(null);
            File gameDir = (File) minecraftClass.getField("field_71412_D").get(mc);
            int width = minecraftClass.getField("field_71443_c").getInt(mc);
            int height = minecraftClass.getField("field_71440_d").getInt(mc);
            Object framebuffer = minecraftClass.getMethod("func_147110_a").invoke(mc);
            Method save = null;
            for (Method m : Class.forName("net.minecraft.util.ScreenShotHelper").getMethods()) {
                if (m.getName().equals("func_148260_a") && m.getParameterTypes().length == 4) {
                    save = m;
                }
            }
            File dir = new File(gameDir, "screenshots");
            File[] before = dir.listFiles();
            int countBefore = before == null ? 0 : before.length;
            long start = System.nanoTime();
            Object message = save.invoke(null, gameDir, width, height, framebuffer);
            long callMs = (System.nanoTime() - start) / 1000000;
            File newest = null;
            long deadline = System.currentTimeMillis() + 10000;
            while (System.currentTimeMillis() < deadline) {
                File[] files = dir.listFiles();
                if (files != null && files.length > countBefore) {
                    for (File f : files) {
                        if (newest == null || f.lastModified() > newest.lastModified()) {
                            newest = f;
                        }
                    }
                    if (newest.length() > 0) {
                        break;
                    }
                }
                Thread.sleep(50);
            }
            boolean ok = newest != null && newest.length() > 0;
            System.out.println("[m189test] RESULT screenshot " + (ok ? "PASS" : "FAIL") + " " + width + "x" + height
                    + ", call " + callMs + " ms, " + (newest == null ? "no file" : newest.getName() + " " + newest.length() + " bytes")
                    + ", chat: " + message);
            if (ok) {
                newest.delete();
            }
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT screenshot FAIL " + t);
            t.printStackTrace();
        }
    }
}
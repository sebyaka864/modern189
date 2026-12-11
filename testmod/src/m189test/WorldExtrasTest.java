package m189test;

import java.lang.reflect.Field;

import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * In the test world: muting in the background, modern189's line in F3, and the F3 text drawn from a texture, with a
 * screenshot to look at and the FPS with F3 closed, open, and open as Forge draws it.
 */
final class WorldExtrasTest {
    private int step;
    private String debugLine, brandLine;
    private Field mute, background;
    private Object soundSystem;
    private float sliderVolume, mutedVolume;
    private int fpsFast, fpsSlow, fpsClosed;

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void onDebugText(RenderGameOverlayEvent.Text event) {
        if (!event.left.isEmpty()) {
            brandLine = event.left.get(0);
        }
        for (String line : event.right) {
            if (line.startsWith("modern189 ")) {
                debugLine = line;
            }
        }
    }

    /** One call per client tick; returns true when the checks are over. */
    boolean tick(Object mc) throws Exception {
        step++;
        if (step == 1) {
            Class<?> extras = Class.forName("modern189.fml.ClientExtras");
            mute = extras.getDeclaredField("mute");
            background = extras.getDeclaredField("testBackground");
            mute.setAccessible(true);
            background.setAccessible(true);
            mute.setBoolean(null, true);
            background.setBoolean(null, true);
            settings(mc).getClass().getField("field_74330_P").setBoolean(settings(mc), true);
            MinecraftForge.EVENT_BUS.register(this);
            return false;
        }
        if (step == 4) {
            Field handler = mc.getClass().getDeclaredField("field_147127_av");
            handler.setAccessible(true);
            Field manager = Class.forName("net.minecraft.client.audio.SoundHandler").getDeclaredField("field_147694_f");
            manager.setAccessible(true);
            Field system = Class.forName("net.minecraft.client.audio.SoundManager").getDeclaredField("field_148620_e");
            system.setAccessible(true);
            soundSystem = system.get(manager.get(handler.get(mc)));
            mutedVolume = volume();
            background.setBoolean(null, false);
            return false;
        }
        if (step == 26) {
            screenshot(mc, "m189test-f3.png");
            return false;
        }
        if (step == 28) {
            profileDebugLines(mc);
            return false;
        }
        if (step == 30) {
            fastSwitch(false);
            return false;
        }
        if (step == 72) {
            fpsSlow = debugFps();
            fastSwitch(true);
            return false;
        }
        if (step == 114) {
            fpsFast = debugFps();
            return false;
        }
        if (step < 116 || debugLine == null && step < 140) {
            return false;
        }
        if (fpsClosed == 0 && settings(mc).getClass().getField("field_74330_P").getBoolean(settings(mc))) {
            mute.setBoolean(null, false);
            settings(mc).getClass().getField("field_74330_P").setBoolean(settings(mc), false);
            MinecraftForge.EVENT_BUS.unregister(this);
            step = 200;
            return false;
        }
        if (step < 242) {
            return false;
        }
        fpsClosed = debugFps();
        Class<?> category = Class.forName("net.minecraft.client.audio.SoundCategory");
        sliderVolume = (Float) settings(mc).getClass().getMethod("func_151438_a", category)
                .invoke(settings(mc), category.getField("MASTER").get(null));
        float restored = volume();
        boolean muteOk = mutedVolume == 0 && restored == sliderVolume;
        System.out.println("[m189test] RESULT mute-in-background " + (muteOk ? "PASS" : "FAIL") + " master volume "
                + mutedVolume + " in the background, " + restored + " back in front (slider " + sliderVolume + ")");
        boolean f3Ok = debugLine != null && debugLine.contains("LWJGL 3.");
        System.out.println("[m189test] RESULT f3-line " + (f3Ok ? "PASS" : "FAIL") + " " + debugLine);
        String sent = (String) Class.forName("net.minecraft.client.ClientBrandRetriever").getMethod("getClientModName").invoke(null);
        boolean brandOk = brandLine != null && brandLine.contains("/modern189)") && sent.contains("forge");
        System.out.println("[m189test] RESULT f3-brand " + (brandOk ? "PASS" : "FAIL") + " " + brandLine + "; sent to servers: " + sent);
        Class<?> fast = Class.forName("modern189.fml.FastDebugText");
        Field renders = fast.getDeclaredField("renders"), frames = fast.getDeclaredField("frames");
        renders.setAccessible(true);
        frames.setAccessible(true);
        int r = renders.getInt(null), f = frames.getInt(null);
        System.out.println("[m189test] RESULT fast-f3 " + (r >= 1 && f > r ? "PASS" : "FAIL") + " F3 text drawn " + r
                + " times for " + f + " frames; " + fpsClosed + " FPS with F3 closed, " + fpsFast + " open, " + fpsSlow
                + " open as Forge draws it");
        return true;
    }

    /** How long collecting the F3 lines takes, Forge's part and every mod's (the Text event), apart from drawing them. */
    private static void profileDebugLines(Object mc) throws Exception {
        Object ingame = mc.getClass().getField("field_71456_v").get(mc);
        Field overlayField = ingame.getClass().getDeclaredField("debugOverlay");
        overlayField.setAccessible(true);
        Object overlay = overlayField.get(ingame);
        java.lang.reflect.Method left = overlay.getClass().getDeclaredMethod("getLeft");
        java.lang.reflect.Method right = overlay.getClass().getDeclaredMethod("getRight");
        left.setAccessible(true);
        right.setAccessible(true);
        int n = 2000;
        for (int i = 0; i < 200; i++) {
            left.invoke(overlay);
            right.invoke(overlay);
        }
        long t0 = System.nanoTime();
        for (int i = 0; i < n; i++) {
            left.invoke(overlay);
        }
        long t1 = System.nanoTime();
        for (int i = 0; i < n; i++) {
            right.invoke(overlay);
        }
        long t2 = System.nanoTime();
        System.out.println("[m189test] F3 lines: left " + (t1 - t0) / n / 1000.0 + " us, right " + (t2 - t1) / n / 1000.0
                + " us per frame");
    }

    private static int debugFps() throws Exception {
        return (Integer) Class.forName("net.minecraft.client.Minecraft").getMethod("func_175610_ah").invoke(null);
    }

    private static void fastSwitch(boolean on) throws Exception {
        Field enabled = Class.forName("modern189.fml.FastDebugText").getDeclaredField("enabled");
        enabled.setAccessible(true);
        enabled.setBoolean(null, on);
    }

    /** A picture of the screen in screenshots/, to look at the F3 text by eye. */
    static void screenshot(Object mc, String name) throws Exception {
        Class<?> mcClass = mc.getClass();
        Object framebuffer = mcClass.getMethod("func_147110_a").invoke(mc);
        Class.forName("net.minecraft.util.ScreenShotHelper").getMethod("func_148259_a", java.io.File.class, String.class,
                int.class, int.class, framebuffer.getClass()).invoke(null, mcClass.getField("field_71412_D").get(mc), name,
                mcClass.getField("field_71443_c").getInt(mc), mcClass.getField("field_71440_d").getInt(mc), framebuffer);
    }

    private float volume() throws Exception {
        return soundSystem == null ? -1 : (Float) soundSystem.getClass().getMethod("getMasterVolume").invoke(soundSystem);
    }

    private static Object settings(Object mc) throws Exception {
        return mc.getClass().getField("field_71474_y").get(mc);
    }
}

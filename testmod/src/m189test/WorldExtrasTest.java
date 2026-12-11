package m189test;

import java.lang.reflect.Field;
import java.util.List;

import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** In the test world: muting in the background and modern189's line in F3. */
final class WorldExtrasTest {
    private int step;
    private String debugLine;
    private Field mute, background;
    private Object soundSystem;
    private float sliderVolume, mutedVolume;

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void onDebugText(RenderGameOverlayEvent.Text event) {
        for (String line : event.left) {
            if (line.endsWith(" FPS")) {
                fpsLine = line;
            }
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
        if (step == 10) {
            sneakToggle(mc, true);
            return false;
        }
        if (step == 14) {
            sneakingWhileToggled = sneaking(mc);
            sneakToggle(mc, false);
            return false;
        }
        if (step == 18) {
            boolean ok = sneakingWhileToggled && !sneaking(mc);
            System.out.println("[m189test] RESULT toggle-sneak " + (ok ? "PASS" : "FAIL") + " sneaking " + sneakingWhileToggled
                    + " after one press, " + sneaking(mc) + " after the second");
            return false;
        }
        if (step == 20) {
            zoomAndTooltip(mc);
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
        mute.setBoolean(null, false);
        settings(mc).getClass().getField("field_74330_P").setBoolean(settings(mc), false);
        Class<?> category = Class.forName("net.minecraft.client.audio.SoundCategory");
        sliderVolume = (Float) settings(mc).getClass().getMethod("func_151438_a", category)
                .invoke(settings(mc), category.getField("MASTER").get(null));
        float restored = volume();
        boolean muteOk = mutedVolume == 0 && restored == sliderVolume;
        System.out.println("[m189test] RESULT mute-in-background " + (muteOk ? "PASS" : "FAIL") + " master volume "
                + mutedVolume + " in the background, " + restored + " back in front (slider " + sliderVolume + ")");
        boolean f3Ok = debugLine != null && debugLine.contains("LWJGL 3.");
        System.out.println("[m189test] RESULT f3-line " + (f3Ok ? "PASS" : "FAIL") + " " + debugLine);
        Class<?> fast = Class.forName("modern189.fml.FastDebugText");
        Field renders = fast.getDeclaredField("renders"), frames = fast.getDeclaredField("frames");
        renders.setAccessible(true);
        frames.setAccessible(true);
        int r = renders.getInt(null), f = frames.getInt(null);
        System.out.println("[m189test] RESULT fast-f3 " + (r >= 1 && f > r ? "PASS" : "FAIL") + " F3 text drawn " + r
                + " times for " + f + " frames; with F3 open " + fpsFast + " FPS, " + fpsSlow + " FPS drawn every frame");
        extras();
        return true;
    }

    private Object toggles;
    private boolean sneakingWhileToggled;

    /** A press of the sneak key with toggleSneak on: the first switches sneaking on, the second off. */
    private void sneakToggle(Object mc, boolean on) throws Exception {
        Class<?> cls = Class.forName("modern189.fml.MovementToggles");
        Field sneak = cls.getDeclaredField("sneak");
        sneak.setAccessible(true);
        sneak.setBoolean(null, true);
        if (toggles == null) {
            toggles = cls.getConstructor().newInstance();
        }
        Object key = settings(mc).getClass().getField("field_74311_E").get(settings(mc));
        int code = (Integer) key.getClass().getMethod("func_151463_i").invoke(key);
        java.lang.reflect.Method toggle = cls.getDeclaredMethod("toggle", int.class);
        java.lang.reflect.Method apply = cls.getDeclaredMethod("apply");
        toggle.setAccessible(true);
        apply.setAccessible(true);
        toggle.invoke(toggles, code);
        apply.invoke(toggles);
        if (!on) {
            Field pressed = Class.forName("net.minecraft.client.settings.KeyBinding").getDeclaredField("field_74513_e");
            pressed.setAccessible(true);
            pressed.setBoolean(key, false);
            sneak.setBoolean(null, false);
        }
    }

    private static boolean sneaking(Object mc) throws Exception {
        Object player = mc.getClass().getField("field_71439_g").get(mc);
        return (Boolean) player.getClass().getMethod("func_70093_af").invoke(player);
    }

    private String fpsLine;
    private int fpsFast, fpsSlow;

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
    private static void screenshot(Object mc, String name) throws Exception {
        Class<?> mcClass = mc.getClass();
        Object framebuffer = mcClass.getMethod("func_147110_a").invoke(mc);
        Class.forName("net.minecraft.util.ScreenShotHelper").getMethod("func_148259_a", java.io.File.class, String.class,
                int.class, int.class, framebuffer.getClass()).invoke(null, mcClass.getField("field_71412_D").get(mc), name,
                mcClass.getField("field_71443_c").getInt(mc), mcClass.getField("field_71440_d").getInt(mc), framebuffer);
    }

    /** Holding zoom quarters the field of view with the smooth camera, which comes back after; tooltips show durability. */
    private void zoomAndTooltip(Object mc) throws Exception {
        Class<?> extras = Class.forName("modern189.fml.ClientExtras");
        Field testZoom = extras.getDeclaredField("testZoom");
        testZoom.setAccessible(true);
        Object player = mc.getClass().getField("field_71439_g").get(mc);
        java.lang.reflect.Constructor<?> make = null;
        for (java.lang.reflect.Constructor<?> c : Class.forName("net.minecraftforge.client.event.EntityViewRenderEvent$FOVModifier").getConstructors()) {
            if (c.getParameterTypes().length == 5) {
                make = c;
            }
        }
        Object renderer = mc.getClass().getField("field_71460_t").get(mc);
        Field smooth = settings(mc).getClass().getField("field_74326_T");
        boolean smoothBefore = smooth.getBoolean(settings(mc));
        testZoom.setBoolean(null, true);
        Object zoomed = make.newInstance(renderer, player, null, 0.0, 70f);
        MinecraftForge.EVENT_BUS.post((net.minecraftforge.fml.common.eventhandler.Event) zoomed);
        boolean smoothWhileZoomed = smooth.getBoolean(settings(mc));
        testZoom.setBoolean(null, false);
        Object normal = make.newInstance(renderer, player, null, 0.0, 70f);
        MinecraftForge.EVENT_BUS.post((net.minecraftforge.fml.common.eventhandler.Event) normal);
        float fovZoomed = (Float) zoomed.getClass().getMethod("getFOV").invoke(zoomed);
        float fovNormal = (Float) normal.getClass().getMethod("getFOV").invoke(normal);
        boolean zoomOk = fovZoomed == 17.5f && fovNormal == 70f && smoothWhileZoomed && smooth.getBoolean(settings(mc)) == smoothBefore;
        System.out.println("[m189test] RESULT zoom " + (zoomOk ? "PASS" : "FAIL") + " field of view " + fovZoomed + " zoomed, "
                + fovNormal + " after; smooth camera " + smoothWhileZoomed + " while zoomed, back to " + smooth.getBoolean(settings(mc)));

        Class<?> itemClass = Class.forName("net.minecraft.item.Item");
        Object sword = Class.forName("net.minecraft.init.Items").getField("field_151048_u").get(null);
        Object stack = Class.forName("net.minecraft.item.ItemStack").getConstructor(itemClass).newInstance(sword);
        stack.getClass().getMethod("func_77964_b", int.class).invoke(stack, 100);
        List<?> tooltip = (List<?>) stack.getClass().getMethod("func_82840_a", Class.forName("net.minecraft.entity.player.EntityPlayer"),
                boolean.class).invoke(stack, player, false);
        boolean tooltipOk = tooltip.contains("\u00a77Durability: 1461 / 1561");
        System.out.println("[m189test] RESULT durability-tooltip " + (tooltipOk ? "PASS" : "FAIL") + " " + tooltip);

        Field timestamps = extras.getDeclaredField("timestamps");
        timestamps.setAccessible(true);
        timestamps.setBoolean(null, true);
        Object text = Class.forName("net.minecraft.util.ChatComponentText").getConstructor(String.class).newInstance("m189test hello");
        Object chat = null;
        for (java.lang.reflect.Constructor<?> c : net.minecraftforge.client.event.ClientChatReceivedEvent.class.getConstructors()) {
            if (c.getParameterTypes().length == 2) {
                chat = c.newInstance((byte) 0, text);
            }
        }
        MinecraftForge.EVENT_BUS.post((net.minecraftforge.fml.common.eventhandler.Event) chat);
        timestamps.setBoolean(null, false);
        Object message = chat.getClass().getField("message").get(chat);
        String shown = (String) Class.forName("net.minecraft.util.IChatComponent").getMethod("func_150260_c").invoke(message);
        boolean stampOk = shown.matches("\u00a77\\[\\d\\d:\\d\\d\\]\u00a7r m189test hello");
        System.out.println("[m189test] RESULT chat-timestamps " + (stampOk ? "PASS" : "FAIL") + " " + shown.replace('\u00a7', '&'));
    }

    /** After F3 is off: the FPS counter in the corner. */
    private void extras() throws Exception {
        Field showFps = Class.forName("modern189.fml.ClientExtras").getDeclaredField("showFps");
        showFps.setAccessible(true);
        showFps.setBoolean(null, true);
        fpsWait = 0;
    }

    private int fpsWait = -1;

    /** Ticks after the F3 checks until the FPS line was drawn; true when done. */
    boolean fpsTick() throws Exception {
        if (fpsWait < 0) {
            return true;
        }
        if (fpsLine == null && ++fpsWait < 40) {
            return false;
        }
        Field showFps = Class.forName("modern189.fml.ClientExtras").getDeclaredField("showFps");
        showFps.setAccessible(true);
        showFps.setBoolean(null, false);
        MinecraftForge.EVENT_BUS.unregister(this);
        System.out.println("[m189test] RESULT show-fps " + (fpsLine != null ? "PASS" : "FAIL") + " " + fpsLine
                + " (F3 closed: " + debugFps() + " FPS)");
        fpsWait = -1;
        return true;
    }

    private float volume() throws Exception {
        return soundSystem == null ? -1 : (Float) soundSystem.getClass().getMethod("getMasterVolume").invoke(soundSystem);
    }

    private static Object settings(Object mc) throws Exception {
        return mc.getClass().getField("field_71474_y").get(mc);
    }
}

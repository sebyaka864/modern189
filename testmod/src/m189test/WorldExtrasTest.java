package m189test;

import java.lang.reflect.Field;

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

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDebugText(RenderGameOverlayEvent.Text event) {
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
        if (step < 30 || debugLine == null && step < 60) {
            return false;
        }
        mute.setBoolean(null, false);
        MinecraftForge.EVENT_BUS.unregister(this);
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

    private float volume() throws Exception {
        return soundSystem == null ? -1 : (Float) soundSystem.getClass().getMethod("getMasterVolume").invoke(soundSystem);
    }

    private static Object settings(Object mc) throws Exception {
        return mc.getClass().getField("field_71474_y").get(mc);
    }
}

package modern189.fml;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import org.lwjgl.legacy.Modern189Config;
import org.lwjgl.opengl.Display;

/**
 * No sound while the window is in the background, and modern189's version in the F3 screen. Registered on both the Forge and the FML event bus. A feature that fails (another mod changed what
 * it relies on) turns itself off with one line in the log; the game goes on.
 */
public class ClientExtras {
    /** Tests turn muting on, and stand in for another window having the focus. */
    static volatile boolean mute = Modern189Config.get("muteInBackground", false);
    static volatile boolean testBackground;

    private Object minecraft;
    private Field showDebug, settings, soundHandler, soundManager, soundSystem;
    private Method setMasterVolume, getMasterVolume;
    private boolean muted, soundUnavailable, debugLineUnavailable;
    private String debugLine;

    private Object minecraft() throws ReflectiveOperationException {
        if (minecraft == null) {
            minecraft = Class.forName("net.minecraft.client.Minecraft").getMethod("func_71410_x").invoke(null);
        }
        return minecraft;
    }

    private static void off(String feature, Throwable e) {
        System.out.println("[modern189] " + feature + " off: " + e);
    }

    @SubscribeEvent
    public void onDebugText(RenderGameOverlayEvent.Text event) {
        if (debugLineUnavailable) {
            return;
        }
        try {
            if (showDebug == null) {
                settings = minecraft().getClass().getField("field_71474_y");
                showDebug = Class.forName("net.minecraft.client.settings.GameSettings").getField("field_74330_P");
                debugLine = "modern189 " + Modern189Container.VERSION + ", LWJGL " + org.lwjgl.Sys.getVersion();
            }
            if (showDebug.getBoolean(settings.get(minecraft()))) {
                event.right.add("");
                event.right.add(debugLine);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            debugLineUnavailable = true;
            off("F3 line", e);
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (!mute && !muted || soundUnavailable || event.phase != TickEvent.Phase.END) {
            return;
        }
        try {
            boolean background = mute && (!Display.isActive() || testBackground);
            if (background) {
                silence();
            } else if (muted) {
                restore();
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            soundUnavailable = true;
            off("mute in background", e);
        }
    }

    /** The sound library, or null while it is not loaded (no sound device, or a resource reload under way). */
    private Object soundSystem() throws ReflectiveOperationException {
        if (soundHandler == null) {
            soundHandler = minecraft().getClass().getDeclaredField("field_147127_av");
            soundHandler.setAccessible(true);
            soundManager = Class.forName("net.minecraft.client.audio.SoundHandler").getDeclaredField("field_147694_f");
            soundManager.setAccessible(true);
            soundSystem = Class.forName("net.minecraft.client.audio.SoundManager").getDeclaredField("field_148620_e");
            soundSystem.setAccessible(true);
        }
        Object handler = soundHandler.get(minecraft());
        Object system = handler == null ? null : soundSystem.get(soundManager.get(handler));
        if (system != null && setMasterVolume == null) {
            setMasterVolume = system.getClass().getMethod("setMasterVolume", float.class);
            getMasterVolume = system.getClass().getMethod("getMasterVolume");
        }
        return system;
    }

    /**
     * Master volume 0 while in the background. Checked every tick but set only when it is not 0 yet: a resource reload
     * restarts the library at the slider's volume.
     */
    private void silence() throws ReflectiveOperationException {
        Object system = soundSystem();
        if (system != null && (Float) getMasterVolume.invoke(system) != 0f) {
            setMasterVolume.invoke(system, 0f);
        }
        muted = true;
    }

    /** Back in front: the Master slider's volume, which is what vanilla gives the library. */
    private void restore() throws ReflectiveOperationException {
        Object system = soundSystem();
        if (system != null) {
            Class<?> category = Class.forName("net.minecraft.client.audio.SoundCategory");
            Object gameSettings = settings == null ? minecraft().getClass().getField("field_71474_y").get(minecraft())
                    : settings.get(minecraft());
            setMasterVolume.invoke(system, gameSettings.getClass().getMethod("func_151438_a", category)
                    .invoke(gameSettings, category.getField("MASTER").get(null)));
        }
        muted = false;
    }
}

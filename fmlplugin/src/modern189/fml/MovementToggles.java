package modern189.fml;

import java.lang.reflect.Field;

import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.legacy.Modern189Config;

/**
 * Toggle sprint and toggle sneak: a press of the key switches it on, the next press off. While on, the key counts as
 * held, so the game does exactly what it does for a held key (and a server sees the same movement packets).
 * Registered on both the Forge and the FML event bus, only when one of the two switches is on.
 */
public class MovementToggles {
    /** The switches; tests turn them on for an instance of their own. */
    static volatile boolean sprint = Modern189Config.get("toggleSprint", false);
    static volatile boolean sneak = Modern189Config.get("toggleSneak", false);

    static boolean sprintOn, sneakOn;
    private Object minecraft, settings;
    private Field player, screen, pressed, sprintKey, sneakKey;

    static boolean enabled() {
        return sprint || sneak;
    }

    private void init() throws ReflectiveOperationException {
        Class<?> mc = Class.forName("net.minecraft.client.Minecraft");
        minecraft = mc.getMethod("func_71410_x").invoke(null);
        player = mc.getField("field_71439_g");
        screen = mc.getField("field_71462_r");
        settings = mc.getField("field_71474_y").get(minecraft);
        sprintKey = settings.getClass().getField("field_151444_V");
        sneakKey = settings.getClass().getField("field_74311_E");
        pressed = Class.forName("net.minecraft.client.settings.KeyBinding").getDeclaredField("field_74513_e");
        pressed.setAccessible(true);
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        if (Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent()) {
            toggle(Keyboard.getEventKey());
        }
        apply();
    }

    @SubscribeEvent
    public void onMouse(InputEvent.MouseInputEvent event) {
        if (Mouse.getEventButton() >= 0 && Mouse.getEventButtonState()) {
            toggle(Mouse.getEventButton() - 100);
        }
        apply();
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            apply();
        }
    }

    /** A pressed toggle key, as the game numbers keys: keyboard codes, mouse buttons from -100. */
    void toggle(int code) {
        try {
            if (minecraft == null) {
                init();
            }
            if (screen.get(minecraft) != null || player.get(minecraft) == null) {
                return;
            }
            if (sprint && code != 0 && code == keyCode(sprintKey)) {
                sprintOn = !sprintOn;
            }
            if (sneak && code != 0 && code == keyCode(sneakKey)) {
                sneakOn = !sneakOn;
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("modern189: toggle sprint/sneak", e);
        }
    }

    private int keyCode(Field key) throws ReflectiveOperationException {
        Object binding = key.get(settings);
        return (Integer) binding.getClass().getMethod("func_151463_i").invoke(binding);
    }

    /** Out of a world the toggles reset; in a screen they rest, as a held key would be let go. */
    void apply() {
        try {
            if (minecraft == null) {
                init();
            }
            if (player.get(minecraft) == null) {
                sprintOn = sneakOn = false;
                return;
            }
            if (screen.get(minecraft) != null) {
                return;
            }
            if (sprintOn) {
                pressed.setBoolean(sprintKey.get(settings), true);
            }
            if (sneakOn) {
                pressed.setBoolean(sneakKey.get(settings), true);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("modern189: toggle sprint/sneak", e);
        }
    }

    /** Top left, like the clients players know it from: what is switched on. */
    @SubscribeEvent
    public void onText(RenderGameOverlayEvent.Text event) {
        if (sprintOn) {
            event.left.add("[Sprinting (Toggled)]");
        }
        if (sneakOn) {
            event.left.add("[Sneaking (Toggled)]");
        }
    }
}

package modern189.fml;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Shift held with the left button down in a container: every slot the mouse passes over is shift-clicked, so a
 * whole row moves in one sweep. Each one goes through the screen's own shift-click, the same packet a player sends by
 * hand, so servers see nothing new. Off when Mouse Tweaks is installed, which does the same.
 */
public class ShiftDrag {
    private static final int QUICK_MOVE = 1;
    /** Set by the in-world test, which cannot press real keys. */
    public static boolean testButton, testShift;

    private final Set<Object> done = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
    private Class<?> container;
    private Method slotAt, click, hasStack, heldStack;
    private Field player, inventory;
    private Object minecraft;
    private boolean unavailable, wasDown;

    static boolean enabled() {
        return org.lwjgl.legacy.Modern189Config.get("shiftDrag", true) && !Loader.isModLoaded("MouseTweaks");
    }

    @SubscribeEvent
    public void onDraw(GuiScreenEvent.DrawScreenEvent.Pre event) {
        if (unavailable) {
            return;
        }
        try {
            if (container == null) {
                init();
            }
            boolean down = Mouse.isButtonDown(0) || testButton;
            if (!down || !container.isInstance(event.gui)
                    || event.gui.getClass().getName().equals("net.minecraft.client.gui.inventory.GuiContainerCreative")) {
                wasDown = false;
                done.clear();
                return;
            }
            Object slot = slotAt.invoke(event.gui, event.mouseX, event.mouseY);
            if (!wasDown) {
                // The press itself was handled by the game: a shift-click on this slot, or a normal click.
                wasDown = true;
                done.clear();
                if (slot != null) {
                    done.add(slot);
                }
                return;
            }
            boolean shift = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT) || testShift;
            if (slot == null || !shift || !done.add(slot) || !(Boolean) hasStack.invoke(slot)
                    || heldStack.invoke(inventory.get(player.get(minecraft))) != null) {
                return;
            }
            click.invoke(event.gui, slot, slotNumber(slot), 0, QUICK_MOVE);
        } catch (ReflectiveOperationException | RuntimeException e) {
            unavailable = true;
            System.out.println("[modern189] shift-drag off: " + e);
        }
    }

    private int slotNumber(Object slot) throws IllegalAccessException, NoSuchFieldException {
        return slot.getClass().getField("field_75222_d").getInt(slot);
    }

    private void init() throws ReflectiveOperationException {
        container = Class.forName("net.minecraft.client.gui.inventory.GuiContainer");
        Class<?> slot = Class.forName("net.minecraft.inventory.Slot");
        slotAt = container.getDeclaredMethod("func_146975_c", int.class, int.class);
        slotAt.setAccessible(true);
        click = container.getDeclaredMethod("func_146984_a", slot, int.class, int.class, int.class);
        click.setAccessible(true);
        hasStack = slot.getMethod("func_75216_d");
        Class<?> mc = Class.forName("net.minecraft.client.Minecraft");
        minecraft = mc.getMethod("func_71410_x").invoke(null);
        player = mc.getField("field_71439_g");
        inventory = Class.forName("net.minecraft.entity.player.EntityPlayer").getField("field_71071_by");
        heldStack = Class.forName("net.minecraft.entity.player.InventoryPlayer").getMethod("func_70445_o");
    }
}

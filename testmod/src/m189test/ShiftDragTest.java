package m189test;

import java.lang.reflect.Field;
import java.util.List;

/**
 * In the test world: three stacks of stone in the top row of the inventory, the inventory screen open, and the
 * left button "held" with shift while the mouse passes over them. The first slot is the press itself, which the game
 * handles; the next two must move to the hotbar on the integrated server, the same as two shift-clicks.
 */
final class ShiftDragTest {
    private static final int[] SLOTS = {9, 10, 11};
    private int step;
    private Object gui;

    /** One call per client tick; returns true when the check is over. */
    boolean tick(Object mc) throws Exception {
        Class<?> mcClass = Class.forName("net.minecraft.client.Minecraft");
        Object serverPlayer = serverPlayer(mc);
        Object[] main = (Object[]) inventoryOf(serverPlayer).getClass().getField("field_70462_a").get(inventoryOf(serverPlayer));
        step++;
        if (step == 1) {
            Object stone = Class.forName("net.minecraft.init.Blocks").getField("field_150348_b").get(null);
            for (int i = 0; i < main.length; i++) {
                main[i] = null;
            }
            for (int slot : SLOTS) {
                main[slot] = Class.forName("net.minecraft.item.ItemStack")
                        .getConstructor(Class.forName("net.minecraft.block.Block"), int.class).newInstance(stone, 64);
            }
        } else if (step == 10) {
            Object player = mcClass.getField("field_71439_g").get(mc);
            gui = Class.forName("net.minecraft.client.gui.inventory.GuiInventory")
                    .getConstructor(Class.forName("net.minecraft.entity.player.EntityPlayer")).newInstance(player);
            mcClass.getMethod("func_147108_a", Class.forName("net.minecraft.client.gui.GuiScreen")).invoke(mc, gui);
        } else if (step == 15) {
            Class<?> drag = Class.forName("modern189.fml.ShiftDrag");
            Object handler = drag.getConstructor().newInstance();
            drag.getField("testButton").setBoolean(null, true);
            drag.getField("testShift").setBoolean(null, true);
            try {
                for (int slot : SLOTS) {
                    int[] at = slotCenter(gui, slot);
                    drag.getMethod("onDraw", Class.forName("net.minecraftforge.client.event.GuiScreenEvent$DrawScreenEvent$Pre"))
                            .invoke(handler, event(gui, at[0], at[1]));
                }
            } finally {
                drag.getField("testButton").setBoolean(null, false);
                drag.getField("testShift").setBoolean(null, false);
            }
        } else if (step == 30) {
            int hotbar = 0;
            for (int i = 0; i < 9; i++) {
                hotbar += main[i] == null ? 0 : main[i].getClass().getField("field_77994_a").getInt(main[i]);
            }
            boolean ok = main[9] != null && main[10] == null && main[11] == null && hotbar == 128;
            System.out.println("[m189test] RESULT shift-drag " + (ok ? "PASS" : "FAIL") + " after a shift-drag over slots 9-11: "
                    + "slot 9 " + (main[9] == null ? "empty" : "kept (the press itself)") + ", 10 and 11 "
                    + (main[10] == null && main[11] == null ? "moved" : "not moved") + ", " + hotbar + " stone in the hotbar (server side)");
            mcClass.getMethod("func_147108_a", Class.forName("net.minecraft.client.gui.GuiScreen")).invoke(mc, (Object) null);
            return true;
        }
        return false;
    }

    private static Object event(Object gui, int x, int y) throws Exception {
        for (java.lang.reflect.Constructor<?> c : Class.forName("net.minecraftforge.client.event.GuiScreenEvent$DrawScreenEvent$Pre").getConstructors()) {
            if (c.getParameterCount() == 4) {
                return c.newInstance(gui, x, y, 0f);
            }
        }
        throw new NoSuchMethodException("DrawScreenEvent.Pre(GuiScreen, int, int, float)");
    }

    private static int[] slotCenter(Object gui, int index) throws Exception {
        Class<?> container = Class.forName("net.minecraft.client.gui.inventory.GuiContainer");
        Object inventorySlots = field(container, "field_147002_h").get(gui);
        Object slot = ((List<?>) inventorySlots.getClass().getField("field_75151_b").get(inventorySlots)).get(index);
        int left = field(container, "field_147003_i").getInt(gui), top = field(container, "field_147009_r").getInt(gui);
        return new int[] {left + slot.getClass().getField("field_75223_e").getInt(slot) + 8,
                top + slot.getClass().getField("field_75221_f").getInt(slot) + 8};
    }

    private static Object serverPlayer(Object mc) throws Exception {
        Class<?> server = Class.forName("net.minecraft.server.MinecraftServer");
        Object s = server.getMethod("func_71276_C").invoke(null);
        Object list = server.getMethod("func_71203_ab").invoke(s);
        Object player = Class.forName("net.minecraft.client.Minecraft").getField("field_71439_g").get(mc);
        String name = (String) player.getClass().getMethod("func_70005_c_").invoke(player);
        return list.getClass().getMethod("func_152612_a", String.class).invoke(list, name);
    }

    private static Object inventoryOf(Object player) throws Exception {
        return Class.forName("net.minecraft.entity.player.EntityPlayer").getField("field_71071_by").get(player);
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}

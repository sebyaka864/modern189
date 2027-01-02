package yalter.mousetweaks;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ContainerRepair;
import net.minecraft.inventory.Slot;
import net.minecraft.inventory.SlotCrafting;
import net.minecraft.inventory.SlotFurnaceFuel;
import net.minecraft.inventory.SlotFurnaceOutput;
import net.minecraft.inventory.SlotMerchantResult;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityFurnace;
import org.lwjgl.input.Mouse;
import yalter.mousetweaks.api.IMTModGuiContainer;

/** What the tweaks need from a screen with slots. */
abstract class Slots {
    abstract List<Slot> all();

    abstract Slot underMouse();

    /** The click the game itself would send. */
    abstract void click(Slot slot, int button, boolean shift);

    abstract boolean isOutput(Slot slot);

    /** Takes the drag with the right button from the game. True when the game had begun one and has not clicked its slot. */
    abstract boolean takeRightDrag();

    boolean wheelWorks() {
        return true;
    }

    boolean isIgnored(Slot slot) {
        return false;
    }

    /** 1: this item goes here first. -1: here as anywhere else. 0: here when there is no better place. */
    int priority(Slot slot, ItemStack stack) {
        return TileEntityFurnace.getItemBurnTime(stack) == 0 ? -1 : slot instanceof SlotFurnaceFuel ? 1 : 0;
    }

    InventoryPlayer player() {
        return Minecraft.getMinecraft().thePlayer.inventory;
    }

    /** Null where there is nothing to do. */
    static Slots of(GuiScreen screen) {
        if (screen instanceof IMTModGuiContainer) {
            return ((IMTModGuiContainer) screen).isMouseTweaksDisabled() ? null : new OfMod((IMTModGuiContainer) screen);
        }
        // ProjectE's condenser shows its target in a slot that must not be clicked.
        return !(screen instanceof GuiContainer) || screen.getClass().getName().startsWith("moze_intel.projecte.gameObjs.gui.GUICondenser")
                ? null : new OfGame((GuiContainer) screen);
    }

    private static final class OfGame extends Slots {
        private final GuiContainer screen;

        OfGame(GuiContainer screen) {
            this.screen = screen;
        }

        @Override
        List<Slot> all() {
            return screen.inventorySlots.inventorySlots;
        }

        @Override
        Slot underMouse() {
            Minecraft mc = Minecraft.getMinecraft();
            return screen.getSlotAtPosition(Mouse.getX() * screen.width / mc.displayWidth,
                    screen.height - Mouse.getY() * screen.height / mc.displayHeight - 1);
        }

        @Override
        void click(Slot slot, int button, boolean shift) {
            screen.handleMouseClick(slot, slot.slotNumber, button, shift ? 1 : 0);
        }

        @Override
        boolean isOutput(Slot slot) {
            return slot instanceof SlotCrafting || slot instanceof SlotFurnaceOutput || slot instanceof SlotMerchantResult
                    || screen.inventorySlots instanceof ContainerRepair && slot.slotNumber == 2;
        }

        @Override
        boolean takeRightDrag() {
            screen.ignoreMouseUp = true;
            boolean begun = screen.dragSplitting && screen.dragSplittingButton == 1;
            if (begun) {
                screen.dragSplitting = false;
            }
            return begun;
        }

        @Override
        boolean isIgnored(Slot slot) {
            return screen instanceof GuiContainerCreative && slot.inventory != player();
        }
    }

    /** A screen of another mod that says itself how its slots work. */
    private static final class OfMod extends Slots {
        private final IMTModGuiContainer screen;

        OfMod(IMTModGuiContainer screen) {
            this.screen = screen;
        }

        @Override
        List<Slot> all() {
            Object container = screen.getModContainer();
            int count = screen.getModSlotCount(container);
            List<Slot> slots = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                slots.add((Slot) screen.getModSlot(container, i));
            }
            return slots;
        }

        @Override
        Slot underMouse() {
            Object container = screen.getModContainer();
            return (Slot) screen.getModSelectedSlot(container, screen.getModSlotCount(container));
        }

        @Override
        void click(Slot slot, int button, boolean shift) {
            screen.clickModSlot(screen.getModContainer(), slot, button, shift);
        }

        @Override
        boolean isOutput(Slot slot) {
            return screen.isCraftingOutputSlot(screen.getModContainer(), slot);
        }

        @Override
        boolean takeRightDrag() {
            screen.disableRMBDragIfRequired(screen.getModContainer(), null, false);
            return false;
        }

        @Override
        boolean wheelWorks() {
            return !screen.isWheelTweakDisabled();
        }

        @Override
        int priority(Slot slot, ItemStack stack) {
            return -1;
        }
    }
}

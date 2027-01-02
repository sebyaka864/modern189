package yalter.mousetweaks;

import java.util.List;

import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/** What dragging and scrolling do on one open screen. Everything ends in clicks a player could make by hand. */
final class Tweaks {
    private static final int LEFT = 0, RIGHT = 1, NOTCH = 120;

    private final Slots slots;
    private final boolean[] held = new boolean[2];
    private Slot last, first;
    private boolean rightBefore;
    private int turned;

    Tweaks(Slots slots) {
        this.slots = slots;
    }

    void press(int button, boolean down) {
        held[button] = down;
    }

    void turn(int wheel) {
        turned += TweakConfig.oneItem ? Integer.signum(wheel) * NOTCH : wheel;
    }

    /** Once for each picture, as the mouse can pass several slots between two ticks. */
    void frame(boolean shift) {
        int notches = turned / NOTCH;
        turned -= notches * NOTCH;
        if (!held[LEFT] && !held[RIGHT] && notches == 0) {
            rightBefore = false;
            first = null;
            last = slots.underMouse();
            return;
        }
        Slot slot = slots.underMouse();
        if (held[RIGHT]) {
            if (!rightBefore) {
                first = slot;
            }
            // The game would click the first slot when the button is let go, and its drag was just taken away.
            if (TweakConfig.rightDrag && slots.takeRightDrag() && first != null && (first != slot || last == slot)) {
                putOne(first);
            }
        } else {
            first = null;
        }
        rightBefore = held[RIGHT];
        if (slot != last) {
            last = slot;
            if (slot != null) {
                if (first == slot) {
                    first = null; // Already clicked above.
                }
                pass(slot, shift);
            }
        }
        if (notches != 0 && slot != null && TweakConfig.wheel && slots.wheelWorks()
                && (TweakConfig.wheelWithShift == TweakConfig.WithShift.ALWAYS
                || shift == (TweakConfig.wheelWithShift == TweakConfig.WithShift.ONLY_WITH_SHIFT))) {
            scroll(slot, notches);
        }
    }

    private void pass(Slot slot, boolean shift) {
        ItemStack inHand = slots.player().getItemStack();
        ItemStack here = slot.getStack();
        if (held[RIGHT]) {
            if (TweakConfig.rightDrag) {
                putOne(slot);
            }
        } else if (held[LEFT] && here != null && !slots.isIgnored(slot)) {
            if (inHand == null) {
                if (TweakConfig.leftDragWithoutItem && shift) {
                    slots.click(slot, LEFT, true);
                }
            } else if (TweakConfig.leftDragWithItem && same(inHand, here)) {
                if (shift) {
                    slots.click(slot, LEFT, true);
                } else if (inHand.stackSize + here.stackSize <= inHand.getMaxStackSize()) {
                    // Into the slot and back out with all of it. What was crafted comes to the hand with the first click.
                    slots.click(slot, LEFT, false);
                    if (!slots.isOutput(slot)) {
                        slots.click(slot, LEFT, false);
                    }
                }
            }
        }
    }

    private void putOne(Slot slot) {
        ItemStack inHand = slots.player().getItemStack();
        if (inHand != null && !slots.isIgnored(slot) && !slots.isOutput(slot)
                && (slot.getStack() == null || same(inHand, slot.getStack())) && slot.isItemValid(inHand)) {
            slots.click(slot, RIGHT, false);
        }
    }

    private void scroll(Slot slot, int notches) {
        ItemStack inHand = slots.player().getItemStack();
        ItemStack here = slot.getStack();
        boolean output = slots.isOutput(slot);
        if (here == null || slots.isIgnored(slot) || inHand != null && output != same(here, inHand)) {
            return;
        }
        List<Slot> all = slots.all();
        boolean away = notches < 0;
        if (TweakConfig.wheelDirection.ordinal() >= TweakConfig.Direction.BY_POSITION.ordinal() && otherIsAbove(slot, all)) {
            away = !away;
        }
        if (TweakConfig.wheelDirection.ordinal() % 2 == 1) {
            away = !away;
        }
        int count = Math.abs(notches);
        if (output) {
            if (away) {
                Slot to = find(all, slot, true);
                for (int i = 0; i < count; i++) {
                    slots.click(slot, LEFT, false);
                }
                if (to != null && inHand == null) {
                    slots.click(to, LEFT, false);
                }
            }
            return;
        }
        while (count > 0) {
            Slot other = slot.getHasStack() ? find(all, slot, away) : null;
            if (other == null) {
                return;
            }
            Slot from = away ? slot : other, to = away ? other : slot;
            boolean made = slots.isOutput(from);
            int there = size(to), have = size(from);
            int room = Math.min(to.getItemStackLimit(here), here.getMaxStackSize()) - there;
            int move = made ? have : Math.min(Math.min(count, have), room);
            if (move <= 0 || made && (move > room || inHand != null)) {
                return;
            }
            slots.click(from, LEFT, false);
            ItemStack taken = slots.player().getItemStack();
            if (taken == null || !same(taken, here)) {
                return; // A slot that gives nothing: the next click would take from the other one.
            }
            if (move == have || move == room) {
                slots.click(to, LEFT, false);
            } else {
                for (int i = 0; i < move; i++) {
                    slots.click(to, RIGHT, false);
                }
            }
            if (!made) {
                slots.click(from, LEFT, false); // The rest goes back, and what was in the hand returns to it.
            }
            if (size(to) == there) {
                return;
            }
            count -= made ? 1 : move;
        }
    }

    private static int size(Slot slot) {
        return slot.getHasStack() ? slot.getStack().stackSize : 0;
    }

    private boolean isPlayers(Slot slot) {
        return slot.inventory == slots.player();
    }

    private boolean otherIsAbove(Slot slot, List<Slot> all) {
        for (Slot other : all) {
            if (isPlayers(other) != isPlayers(slot) && other.yDisplayPosition < slot.yDisplayPosition) {
                return true;
            }
        }
        return false;
    }

    /** The slot of the other inventory that an item goes to, or comes from. */
    private Slot find(List<Slot> all, Slot slot, boolean away) {
        ItemStack stack = slot.getStack();
        boolean fromFirst = away || TweakConfig.wheelOrder == TweakConfig.Order.FIRST_SLOT;
        Slot empty = null, unwanted = null;
        for (int i = 0; i < all.size(); i++) {
            Slot other = all.get(fromFirst ? i : all.size() - 1 - i);
            if (slots.isIgnored(other) || isPlayers(other) == isPlayers(slot)) {
                continue;
            }
            ItemStack there = other.getStack();
            if (!away) {
                if (there != null && same(stack, there)) {
                    return other;
                }
            } else if (!slots.isOutput(other) && other.isItemValid(stack) && (there == null
                    || same(stack, there) && there.stackSize < Math.min(there.getMaxStackSize(), other.getItemStackLimit(stack)))) {
                if (slots.priority(other, stack) == 0) {
                    if (unwanted == null) {
                        unwanted = other;
                    }
                } else if (there != null) {
                    return other;
                } else if (empty == null) {
                    empty = other;
                }
            }
        }
        return empty != null ? empty : unwanted;
    }

    private static boolean same(ItemStack a, ItemStack b) {
        return a.isItemEqual(b) && ItemStack.areItemStackTagsEqual(a, b);
    }
}

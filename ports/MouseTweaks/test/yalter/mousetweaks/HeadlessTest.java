package yalter.mousetweaks;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.TreeMap;

import modern189.ports.Headless;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.ContainerFurnace;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.inventory.SlotCrafting;
import net.minecraft.inventory.SlotFurnaceOutput;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityFurnace;
import yalter.mousetweaks.TweakConfig.Direction;
import yalter.mousetweaks.TweakConfig.Order;
import yalter.mousetweaks.TweakConfig.WithShift;

/** The game's own chest, furnace and crafting grid, clicked as the server would see it, with no window. */
public final class HeadlessTest {
    private static boolean failed;
    private static EntityPlayer player;
    private static Container container;
    private static Slot under;
    private static Tweaks tweaks;
    private static int clicks;
    private static boolean gameDrag;

    private HeadlessTest() {
    }

    public static void main(String[] args) throws Exception {
        Headless.start();
        player = Headless.player(Headless.world());

        chest();
        put(0, Items.diamond, 10);
        put(54, Items.diamond, 5);
        put(55, Items.iron_ingot, 5);
        put(80, Items.diamond, 3);
        hover(0);
        scroll(-4);
        check("wheel-away", "4 of 10", size(0) == 6 && size(54) == 9 && clicks == 6);
        scroll(6);
        check("wheel-back", "from the last slot first", size(80) == 0 && size(54) == 6 && size(0) == 12);
        TweakConfig.wheelOrder = Order.FIRST_SLOT;
        scroll(2);
        check("wheel-first-slot", "from the first", size(54) == 4 && size(0) == 14);
        TweakConfig.wheelOrder = Order.LAST_SLOT;
        TweakConfig.wheelDirection = Direction.BY_POSITION;
        scroll(1);
        boolean upStays = size(0) == 15;
        hover(54);
        scroll(1);
        check("wheel-by-position", "up goes up from both", upStays && size(0) == 16);
        TweakConfig.wheelDirection = Direction.UP_MOVES_AWAY;
        scroll(-1);
        check("wheel-inverted", "down brings back", size(0) == 15);
        TweakConfig.wheelDirection = Direction.DOWN_MOVES_AWAY;
        TweakConfig.wheelWithShift = WithShift.ONLY_WITH_SHIFT;
        clicks = 0;
        scroll(1);
        check("wheel-needs-shift", clicks + " clicks without it", clicks == 0);
        TweakConfig.wheelWithShift = WithShift.ALWAYS;
        TweakConfig.oneItem = true;
        hover(0);
        int before = size(0);
        tweaks.turn(-600);
        tweaks.frame(false);
        check("one-item", "a turn of 5", size(0) == before - 1);
        TweakConfig.oneItem = false;
        player.inventory.setItemStack(new ItemStack(Blocks.stone, 7));
        before = size(0);
        scroll(-3);
        check("wheel-with-another-item", "it stays in the hand", size(0) == before - 3 && inHand() == 7);

        chest();
        for (int i = 0; i < 4; i++) {
            put(i, Items.diamond, 20);
        }
        hover(8);
        tweaks.press(0, true);
        tweaks.frame(true);
        for (int i = 3; i >= 0; i--) {
            hover(i);
            tweaks.frame(true);
            tweaks.frame(true);
        }
        check("shift-drag", clicks + " clicks", clicks == 4 && size(0) + size(1) + size(2) + size(3) == 0);

        chest();
        for (int i = 0; i < 4; i++) {
            put(i, Items.diamond, 20);
        }
        put(4, Items.iron_ingot, 20);
        player.inventory.setItemStack(new ItemStack(Items.diamond, 10));
        hover(8);
        tweaks.press(0, true);
        tweaks.frame(false);
        for (int i = 4; i >= 0; i--) {
            hover(i);
            tweaks.frame(false);
        }
        check("gather", inHand() + " in the hand", inHand() == 50 && size(3) + size(2) == 0 && size(1) == 20 && size(4) == 20);

        chest();
        player.inventory.setItemStack(new ItemStack(Items.diamond, 10));
        put(2, Items.iron_ingot, 1);
        hover(0);
        tweaks.frame(false);
        gameDrag = true;
        tweaks.press(1, true);
        tweaks.frame(false);
        tweaks.frame(false);
        boolean once = size(0) == 1;
        for (int slot : new int[] {1, 2, 1, 0}) {
            hover(slot);
            tweaks.frame(false);
        }
        tweaks.press(1, false);
        hover(5);
        tweaks.frame(false);
        check("right-drag", "2, 2 and 6 left", once && size(0) == 2 && size(1) == 2 && size(2) == 1 && size(5) == 0 && inHand() == 6);

        TileEntityFurnace furnace = new TileEntityFurnace();
        open(new ContainerFurnace(player.inventory, furnace));
        put(3, Items.coal, 10);
        put(4, Blocks.log, 10);
        hover(3);
        scroll(-2);
        boolean fuel = size(1) == 2 && size(0) == 0;
        hover(4);
        scroll(-2);
        check("furnace", "coal to burn, wood to smelt first when the fuel is taken", fuel && size(0) == 2);
        put(2, Items.iron_ingot, 3);
        hover(10);
        put(10, Items.iron_ingot, 1);
        scroll(1);
        check("furnace-result", size(10) + " in the slot", size(10) == 4 && size(2) == 0 && inHand() == 0);

        open(new ContainerPlayer(player.inventory, false, player));
        put(1, Blocks.log, 5);
        container.onCraftMatrixChanged(null);
        hover(0);
        scroll(-3);
        int planks = 0;
        for (int i = 9; i < 45; i++) {
            planks += size(i);
        }
        check("craft", planks + " planks", planks == 12 && size(1) == 2 && inHand() == 0);

        random();
        old();
        System.exit(failed ? 1 : 0);
    }

    /** Whatever is done, nothing is lost or made, and the wheel leaves the hand as it was. */
    private static void random() {
        Random random = new Random(7);
        Item[] items = {Items.diamond, Items.ender_pearl, Items.diamond_sword, Items.coal};
        int most = 0;
        for (int round = 0; round < 4000; round++) {
            chest();
            for (int i = 0; i < 40; i++) {
                Item item = items[random.nextInt(items.length)];
                put(random.nextInt(90), item, 1 + random.nextInt(item.getItemStackLimit()));
            }
            if (random.nextBoolean()) {
                player.inventory.setItemStack(new ItemStack(items[random.nextInt(items.length)]));
            }
            TweakConfig.wheelDirection = Direction.values()[random.nextInt(4)];
            TweakConfig.wheelOrder = Order.values()[random.nextInt(2)];
            String all = count();
            for (int i = 0; i < 10; i++) {
                hover(random.nextInt(90));
                boolean shift = random.nextBoolean();
                if (random.nextBoolean()) {
                    tweaks.press(random.nextInt(2), random.nextBoolean());
                }
                tweaks.frame(shift);
                String hand = String.valueOf(player.inventory.getItemStack());
                clicks = 0;
                tweaks.turn((random.nextInt(41) - 20) * 120);
                tweaks.frame(shift);
                most = Math.max(most, clicks);
                if (!hand.equals(String.valueOf(player.inventory.getItemStack())) || !all.equals(count())) {
                    check("random", "round " + round + ": " + hand + " / " + player.inventory.getItemStack() + ", " + all + " / " + count(), false);
                    return;
                }
            }
        }
        TweakConfig.wheelDirection = Direction.DOWN_MOVES_AWAY;
        TweakConfig.wheelOrder = Order.LAST_SLOT;
        check("random", "40000 steps, at most " + most + " clicks for 20 notches", most < 60);
    }

    /** The old mod's file. */
    private static void old() throws Exception {
        File file = File.createTempFile("old", ".cfg");
        Files.write(file.toPath(), Arrays.asList("#Sat Mar 05 2016", "RMBTweak=0", "WheelSearchOrder=1"));
        boolean read = "0".equals(TweakConfig.read(file).getProperty("RMBTweak"));
        Files.write(file.toPath(), Arrays.asList("\\uBAD"));
        check("old-settings", "read, and a broken file left out", read && TweakConfig.read(file).isEmpty() && TweakConfig.rightDrag);
        file.delete();
    }

    private static String count() {
        TreeMap<String, Integer> all = new TreeMap<>();
        for (Object slot : container.inventorySlots) {
            add(all, ((Slot) slot).getStack());
        }
        add(all, player.inventory.getItemStack());
        return all.toString();
    }

    private static void add(TreeMap<String, Integer> all, ItemStack stack) {
        if (stack != null) {
            all.merge(stack.getUnlocalizedName(), stack.stackSize, Integer::sum);
        }
    }

    private static void chest() {
        open(new ContainerChest(player.inventory, new InventoryBasic("chest", false, 54), player));
    }

    private static void open(Container opened) {
        container = opened;
        Arrays.fill(player.inventory.mainInventory, null);
        player.inventory.setItemStack(null);
        clicks = 0;
        under = null;
        tweaks = new Tweaks(new Clicked());
    }

    private static void put(int slot, Object what, int count) {
        container.getSlot(slot).putStack(what instanceof Item ? new ItemStack((Item) what, count) : new ItemStack((net.minecraft.block.Block) what, count));
    }

    private static int size(int slot) {
        return container.getSlot(slot).getHasStack() ? container.getSlot(slot).getStack().stackSize : 0;
    }

    private static int inHand() {
        return player.inventory.getItemStack() == null ? 0 : player.inventory.getItemStack().stackSize;
    }

    private static void hover(int slot) {
        under = container.getSlot(slot);
    }

    private static void scroll(int notches) {
        clicks = 0;
        tweaks.turn(notches * 120);
        tweaks.frame(false);
    }

    private static void check(String name, String more, boolean ok) {
        failed |= !ok;
        System.out.println("RESULT tweaks-" + name + (ok ? " PASS " : " FAIL ") + more);
    }

    private static final class Clicked extends Slots {
        @Override
        List<Slot> all() {
            return container.inventorySlots;
        }

        @Override
        Slot underMouse() {
            return under;
        }

        @Override
        void click(Slot slot, int button, boolean shift) {
            clicks++;
            container.slotClick(slot.slotNumber, button, shift ? 1 : 0, player);
        }

        @Override
        boolean isOutput(Slot slot) {
            return slot instanceof SlotCrafting || slot instanceof SlotFurnaceOutput;
        }

        @Override
        boolean takeRightDrag() {
            boolean begun = gameDrag;
            gameDrag = false;
            return begun;
        }

        @Override
        InventoryPlayer player() {
            return player.inventory;
        }
    }
}

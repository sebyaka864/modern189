package com.buuz135.findme;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import modern189.ports.Headless;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.LockCode;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.ItemStackHandler;

/** What the server finds, in a world with no window. */
public final class HeadlessTest {
    private static ItemStack iron;
    private static boolean failed;

    private HeadlessTest() {
    }

    public static void main(String[] args) throws Exception {
        Headless.start();
        iron = new ItemStack(Items.iron_ingot);
        CapabilityItemHandler.register();
        againstEveryBlock();
        kinds();
        places();
        messages();
        typing();
        System.exit(failed ? 1 : 0);
    }

    /** 300 chests around a player at a corner of four chunks, against looking at every block as FindMe did. */
    private static void againstEveryBlock() {
        World world = Headless.world();
        EntityPlayer player = Headless.player(world);
        player.setPosition(-0.5, 70, 0.5);
        Random random = new Random(189);
        for (int i = 0; i < 300; i++) {
            BlockPos pos = new BlockPos(random.nextInt(49) - 24, 50 + random.nextInt(41), random.nextInt(49) - 24);
            chest(world, pos, random.nextInt(3) == 0 ? iron.copy() : new ItemStack(Blocks.dirt));
        }
        int wrong = 0, most = 0;
        long ours = 0, theirs = 0;
        for (int round = 0; round < 40; round++) {
            for (int radius : new int[] {0, 1, 8, 20}) {
                long start = System.nanoTime();
                List<BlockPos> found = Search.around(player, iron, radius);
                long middle = System.nanoTime();
                Set<BlockPos> wanted = everyBlock(player, radius);
                if (radius == 8 && round > 20) {
                    ours += middle - start;
                    theirs += System.nanoTime() - middle;
                }
                most = Math.max(most, found.size());
                wrong += found.size() != wanted.size() || !wanted.equals(new HashSet<>(found)) ? 1 : 0;
            }
        }
        result("every-block", wrong == 0 && most > 30, most + " found, " + wrong + " wrong, " + ours / 19000 + " us and not " + theirs / 19000);
    }

    private static Set<BlockPos> everyBlock(EntityPlayer player, int radius) {
        Set<BlockPos> found = new HashSet<>();
        BlockPos at = new BlockPos(player);
        for (BlockPos pos : radius == 0 ? new HashSet<BlockPos>() : BlockPos.getAllInBox(at.add(-radius, -radius, -radius), at.add(radius, radius, radius))) {
            TileEntity tile = player.worldObj.getTileEntity(pos);
            if (tile instanceof IInventory && Search.same(((IInventory) tile).getStackInSlot(13), iron)) {
                found.add(pos);
            }
        }
        return found;
    }

    private static void kinds() {
        ItemStack worn = new ItemStack(Items.diamond_sword, 1, 400);
        worn.addEnchantment(Enchantment.sharpness, 3);
        ItemStack sharp = Items.enchanted_book.getEnchantedItemStack(new net.minecraft.enchantment.EnchantmentData(Enchantment.sharpness, 1));
        ItemStack power = Items.enchanted_book.getEnchantedItemStack(new net.minecraft.enchantment.EnchantmentData(Enchantment.power, 1));
        boolean sword = Search.same(worn, new ItemStack(Items.diamond_sword));
        boolean wool = Search.same(new ItemStack(Blocks.wool, 3, 14), new ItemStack(Blocks.wool, 1, 14)) && !Search.same(new ItemStack(Blocks.wool), new ItemStack(Blocks.wool, 1, 14));
        boolean books = Search.same(sharp.copy(), sharp) && !Search.same(power, sharp);
        result("kinds", sword && wool && books && !Search.same(null, iron), "sword " + sword + ", wool " + wool + ", books " + books);
    }

    private static void places() {
        World world = Headless.world();
        EntityPlayer player = Headless.player(world);
        player.setPosition(0.5, 70, 0.5);
        chest(world, new BlockPos(2, 70, 0), iron.copy()).setLockCode(new LockCode("secret"));
        boolean locked = Search.around(player, iron, 8).isEmpty();
        player.inventory.setInventorySlotContents(0, new ItemStack(Items.stick).setStackDisplayName("secret"));
        boolean opened = Search.around(player, iron, 8).size() == 1;

        world.setBlockState(new BlockPos(0, 70, 3), Blocks.ender_chest.getDefaultState());
        boolean empty = Search.around(player, iron, 8).size() == 1;
        player.getInventoryEnderChest().setInventorySlotContents(5, iron.copy());
        boolean ender = Search.around(player, iron, 8).size() == 2;

        final ItemStackHandler items = new ItemStackHandler(3);
        items.setStackInSlot(2, iron.copy());
        world.setBlockState(new BlockPos(0, 72, 0), Blocks.chest.getDefaultState());
        world.setTileEntity(new BlockPos(0, 72, 0), new TileEntity() {
            @Override
            public boolean hasCapability(Capability<?> capability, EnumFacing facing) {
                return facing == EnumFacing.DOWN;
            }

            @Override
            @SuppressWarnings("unchecked")
            public <T> T getCapability(Capability<T> capability, EnumFacing facing) {
                return (T) items;
            }
        });
        boolean handler = Search.around(player, iron, 8).size() == 3;
        int before = world.getChunkProvider().getLoadedChunkCount();
        player.setPosition(1000, 70, 1000);
        boolean loadsNone = Search.around(player, iron, 32).isEmpty() && world.getChunkProvider().getLoadedChunkCount() == before;
        result("places", locked && opened && empty && ender && handler && loadsNone,
                "locked " + locked + ", with its key " + opened + ", ender chest " + ender + ", handler " + handler + ", loads none " + loadsNone);
    }

    private static void messages() {
        ItemStack book = Items.enchanted_book.getEnchantedItemStack(new net.minecraft.enchantment.EnchantmentData(Enchantment.sharpness, 1));
        ByteBuf buf = Unpooled.buffer();
        new Messages.Ask(book).toBytes(buf);
        Messages.Ask ask = new Messages.Ask();
        ask.fromBytes(buf);
        buf = Unpooled.buffer();
        List<BlockPos> found = Arrays.asList(new BlockPos(-30000000, 0, 29999999), new BlockPos(3, 255, -4));
        new Messages.Answer(32, found).toBytes(buf);
        Messages.Answer answer = new Messages.Answer();
        answer.fromBytes(buf);
        result("messages", ItemStack.areItemStacksEqual(book, ask.wanted) && answer.radius == 32 && answer.found.equals(found), ask.wanted + ", " + answer.found);
    }

    private static void typing() {
        WithText screen = new WithText();
        boolean none = !Finder.typing(screen);
        screen.text = new GuiTextField(0, null, 0, 0, 10, 10);
        boolean unfocused = !Finder.typing(screen);
        screen.text.setFocused(true);
        boolean focused = Finder.typing(screen);
        screen.text.setVisible(false);
        result("typing", none && unfocused && focused && !Finder.typing(screen), "focused " + focused);
    }

    private static class WithText extends GuiScreen {
        GuiTextField text;
    }

    private static TileEntityChest chest(World world, BlockPos pos, ItemStack in) {
        world.setBlockState(pos, Blocks.chest.getDefaultState(), 0);
        TileEntityChest chest = (TileEntityChest) world.getTileEntity(pos);
        chest.setInventorySlotContents(13, in);
        return chest;
    }

    private static void result(String test, boolean ok, String more) {
        failed |= !ok;
        System.out.println("RESULT findme-" + test + (ok ? " PASS " : " FAIL ") + more);
    }
}

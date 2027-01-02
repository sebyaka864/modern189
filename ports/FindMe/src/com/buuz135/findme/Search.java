package com.buuz135.findme;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityEnderChest;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.ILockableContainer;
import net.minecraft.world.World;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;

/** On the server: the blocks around a player that hold an item. */
final class Search {
    static final int MOST_RADIUS = 32;
    static final int MOST_FOUND = 500;

    private Search() {
    }

    /** Asks the chunks for what they hold and not every block, and loads none. */
    static List<BlockPos> around(EntityPlayer player, ItemStack wanted, int radius) {
        List<BlockPos> found = new ArrayList<>();
        World world = player.worldObj;
        BlockPos at = new BlockPos(player);
        for (int x = at.getX() - radius >> 4; x <= at.getX() + radius >> 4; x++) {
            for (int z = at.getZ() - radius >> 4; z <= at.getZ() + radius >> 4; z++) {
                if (radius == 0 || !world.getChunkProvider().chunkExists(x, z)) {
                    continue;
                }
                // A copy: what a mod does when its inventory is read may change the chunk's own.
                for (TileEntity tile : new ArrayList<>(world.getChunkFromChunkCoords(x, z).getTileEntityMap().values())) {
                    BlockPos pos = tile.getPos();
                    if (Math.abs(pos.getX() - at.getX()) <= radius && Math.abs(pos.getY() - at.getY()) <= radius && Math.abs(pos.getZ() - at.getZ()) <= radius
                            && !tile.isInvalid() && found.size() < MOST_FOUND && holds(tile, player, wanted)) {
                        found.add(pos);
                    }
                }
            }
        }
        return found;
    }

    private static boolean holds(TileEntity tile, EntityPlayer player, ItemStack wanted) {
        if (tile instanceof ILockableContainer) {
            ILockableContainer container = (ILockableContainer) tile;
            if (container.isLocked() && !player.canOpen(container.getLockCode())) {
                return false;
            }
        }
        if (tile instanceof IInventory || tile instanceof TileEntityEnderChest) {
            IInventory inventory = tile instanceof IInventory ? (IInventory) tile : player.getInventoryEnderChest();
            for (int i = 0; i < inventory.getSizeInventory(); i++) {
                if (same(inventory.getStackInSlot(i), wanted)) {
                    return true;
                }
            }
            return false;
        }
        for (int side = -1; side < 6; side++) {
            EnumFacing facing = side < 0 ? null : EnumFacing.getFront(side);
            IItemHandler handler = tile.hasCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, facing)
                    ? tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, facing) : null;
            for (int i = 0; handler != null && i < handler.getSlots(); i++) {
                if (same(handler.getStackInSlot(i), wanted)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A tool is found however worn, enchanted or named. Of anything else, the kind and the data count: potions, books. */
    static boolean same(ItemStack stack, ItemStack wanted) {
        return stack != null && stack.getItem() == wanted.getItem()
                && (wanted.getItem().isDamageable() || stack.getMetadata() == wanted.getMetadata() && ItemStack.areItemStackTagsEqual(stack, wanted));
    }
}

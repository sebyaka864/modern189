package mezz.jei.transfer;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

import mezz.jei.Internal;
import mezz.jei.JustEnoughItems;
import mezz.jei.api.gui.IGuiItemStackGroup;
import mezz.jei.api.gui.IRecipeLayout;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.IRecipeTransferInfo;
import mezz.jei.config.SessionData;
import mezz.jei.gui.ingredients.IGuiIngredient;
import mezz.jei.network.packets.PacketRecipeTransfer;
import mezz.jei.util.Log;
import mezz.jei.util.StackHelper;
import mezz.jei.util.Translator;

public class BasicRecipeTransferHandler implements IRecipeTransferHandler {
	@Nonnull
	private final IRecipeTransferInfo transferHelper;

	public BasicRecipeTransferHandler(@Nonnull IRecipeTransferInfo transferHelper) {
		this.transferHelper = transferHelper;
	}

	@Override
	public Class<? extends Container> getContainerClass() {
		return transferHelper.getContainerClass();
	}

	@Override
	public String getRecipeCategoryUid() {
		return transferHelper.getRecipeCategoryUid();
	}

	@Nullable
	@Override
	public IRecipeTransferError transferRecipe(@Nonnull Container container, @Nonnull IRecipeLayout recipeLayout, @Nonnull EntityPlayer player, boolean maxTransfer, boolean doTransfer) {
		IRecipeTransferHandlerHelper handlerHelper = Internal.getHelpers().recipeTransferHandlerHelper();
		StackHelper stackHelper = Internal.getStackHelper();

		if (!SessionData.isJeiOnServer()) {
			return handlerHelper.createInternalError();
		}
		
		Map<Integer, Slot> inventorySlots = new HashMap<>();
		for (Slot slot : transferHelper.getInventorySlots(container)) {
			inventorySlots.put(slot.slotNumber, slot);
		}

		Map<Integer, Slot> craftingSlots = new HashMap<>();
		for (Slot slot : transferHelper.getRecipeSlots(container)) {
			craftingSlots.put(slot.slotNumber, slot);
		}

		int inputCount = 0;
		IGuiItemStackGroup itemStackGroup = recipeLayout.getItemStacks();
		for (IGuiIngredient<ItemStack> ingredient : itemStackGroup.getGuiIngredients().values()) {
			if (ingredient.isInput() && !ingredient.getAllIngredients().isEmpty()) {
				inputCount++;
			}
		}

		if (inputCount > craftingSlots.size()) {
			Log.error("Recipe Transfer helper {} does not work for container {}", transferHelper.getClass(), container.getClass());
			return handlerHelper.createInternalError();
		}

		List<ItemStack> availableItemStacks = new ArrayList<>();
		int filledCraftSlotCount = 0;
		int emptySlotCount = 0;

		for (Slot slot : craftingSlots.values()) {
			if (slot.getHasStack()) {
				if (!slot.canTakeStack(player)) {
					Log.error("Recipe Transfer helper {} does not work for container {}. Player can't move item out of Crafting Slot number {}", transferHelper.getClass(), container.getClass(), slot.slotNumber);
					return handlerHelper.createInternalError();
				}
				filledCraftSlotCount++;
				availableItemStacks.add(slot.getStack().copy());
			}
		}

		for (Slot slot : inventorySlots.values()) {
			if (slot.getHasStack()) {
				availableItemStacks.add(slot.getStack().copy());
			} else {
				emptySlotCount++;
			}
		}

		// check if we have enough inventory space to shuffle items around to their final locations
		if (filledCraftSlotCount - inputCount > emptySlotCount) {
			String message = Translator.translateToLocal("jei.tooltip.error.recipe.transfer.inventory.full");
			return handlerHelper.createUserErrorWithTooltip(message);
		}

		StackHelper.MatchingItemsResult matchingItemsResult = stackHelper.getMatchingItems(availableItemStacks, itemStackGroup.getGuiIngredients());

		if (matchingItemsResult.missingItems.size() > 0) {
			String message = Translator.translateToLocal("jei.tooltip.error.recipe.transfer.missing");
			return handlerHelper.createUserErrorForSlots(message, matchingItemsResult.missingItems);
		}

		List<Integer> craftingSlotIndexes = new ArrayList<>(craftingSlots.keySet());
		Collections.sort(craftingSlotIndexes);

		List<Integer> inventorySlotIndexes = new ArrayList<>(inventorySlots.keySet());
		Collections.sort(inventorySlotIndexes);

		// check that the slots exist and can be altered
		for (Map.Entry<Integer, ItemStack> entry : matchingItemsResult.matchingItems.entrySet()) {
			int craftNumber = entry.getKey();
			int slotNumber = craftingSlotIndexes.get(craftNumber);
			if (slotNumber >= container.inventorySlots.size()) {
				Log.error("Recipes Transfer Helper {} references slot {} outside of the inventory's size {}", transferHelper.getClass(), slotNumber, container.inventorySlots.size());
				return handlerHelper.createInternalError();
			}
			Slot slot = container.getSlot(slotNumber);
			ItemStack stack = entry.getValue();
			if (slot == null) {
				Log.error("The slot number {} does not exist in the container.", slotNumber);
				return handlerHelper.createInternalError();
			}
			if (!slot.isItemValid(stack)) {
				Log.error("The ItemStack {} is not valid for the slot number {}", stack, slotNumber);
				return handlerHelper.createInternalError();
			}
		}

		if (doTransfer) {
			PacketRecipeTransfer packet = new PacketRecipeTransfer(matchingItemsResult.matchingItems, craftingSlotIndexes, inventorySlotIndexes, maxTransfer);
			JustEnoughItems.getProxy().sendPacketToServer(packet);
		}

		return null;
	}

	/**
	 * Runs on the server. The packet only says which items go where: what is placed are the player's own stacks,
	 * and only moves the player could make by hand are allowed.
	 */
	public static void setItems(@Nonnull EntityPlayer player, @Nonnull Map<Integer, ItemStack> slotMap, @Nonnull List<Integer> craftingSlots, @Nonnull List<Integer> inventorySlots, boolean maxTransfer) {
		Container container = player.openContainer;
		if (!container.canInteractWith(player) || !canTransfer(container, player, slotMap, craftingSlots, inventorySlots)) {
			Log.warning("Ignored a recipe transfer from {} that does not fit {}", player.getName(), container.getClass());
			return;
		}

		List<Integer> sourceSlots = new ArrayList<>(craftingSlots);
		sourceSlots.addAll(inventorySlots);
		Map<Integer, ItemStack> moved = takeSets(container, player, slotMap, craftingSlots, sourceSlots, maxTransfer);
		if (moved.isEmpty()) {
			return;
		}

		// clear the crafting grid
		List<ItemStack> clearedCraftingItems = new ArrayList<>();
		for (Integer craftingSlotNumber : craftingSlots) {
			Slot craftingSlot = container.getSlot(craftingSlotNumber);
			if (craftingSlot.getHasStack()) {
				clearedCraftingItems.add(craftingSlot.decrStackSize(Integer.MAX_VALUE));
			}
		}

		// put items into the crafting grid
		for (Map.Entry<Integer, ItemStack> entry : moved.entrySet()) {
			container.getSlot(craftingSlots.get(entry.getKey())).putStack(entry.getValue());
		}

		// put cleared items back into the player's inventory
		StackHelper stackHelper = Internal.getStackHelper();
		for (ItemStack oldCraftingItem : clearedCraftingItems) {
			int added = stackHelper.addStack(container, inventorySlots, oldCraftingItem, true);
			if (added < oldCraftingItem.stackSize) {
				oldCraftingItem.stackSize -= added;
				player.dropPlayerItemWithRandomChoice(oldCraftingItem, false);
			}
		}

		container.detectAndSendChanges();
	}

	private static boolean canTransfer(@Nonnull Container container, @Nonnull EntityPlayer player, @Nonnull Map<Integer, ItemStack> slotMap, @Nonnull List<Integer> craftingSlots, @Nonnull List<Integer> inventorySlots) {
		int slotCount = container.inventorySlots.size();
		for (Integer slotNumber : inventorySlots) {
			if (slotNumber < 0 || slotNumber >= slotCount) {
				return false;
			}
		}
		for (Integer slotNumber : craftingSlots) {
			if (slotNumber < 0 || slotNumber >= slotCount) {
				return false;
			}
			Slot slot = container.getSlot(slotNumber);
			if (slot.getHasStack() && !canTake(slot, player)) {
				return false;
			}
		}
		for (Map.Entry<Integer, ItemStack> entry : slotMap.entrySet()) {
			int craftNumber = entry.getKey();
			ItemStack stack = entry.getValue();
			if (craftNumber < 0 || craftNumber >= craftingSlots.size() || stack == null || stack.getItem() == null) {
				return false;
			}
			if (!container.getSlot(craftingSlots.get(craftNumber)).isItemValid(stack)) {
				return false;
			}
		}
		return new HashSet<>(craftingSlots).size() == craftingSlots.size();
	}

	/** A slot that refuses its own item is an output, and taking from it by other ways skips paying for the recipe. */
	private static boolean canTake(@Nonnull Slot slot, @Nonnull EntityPlayer player) {
		return slot.canTakeStack(player) && slot.isItemValid(slot.getStack());
	}

	/** Takes what one recipe needs, or as many as fit in the slots, and returns it by place in the recipe. */
	@Nonnull
	private static Map<Integer, ItemStack> takeSets(@Nonnull Container container, @Nonnull EntityPlayer player, @Nonnull Map<Integer, ItemStack> slotMap, @Nonnull List<Integer> craftingSlots, @Nonnull List<Integer> sourceSlots, boolean maxTransfer) {
		Map<Integer, ItemStack> moved = new HashMap<>();
		Map<Integer, ItemStack> wanted = new HashMap<>(slotMap);
		do {
			Map<Integer, ItemStack> set = takeSet(container, player, wanted, moved, sourceSlots);
			if (set == null) {
				break;
			}
			for (Map.Entry<Integer, ItemStack> entry : set.entrySet()) {
				ItemStack stack = moved.get(entry.getKey());
				if (stack == null) {
					stack = entry.getValue();
					moved.put(entry.getKey(), stack);
				} else {
					stack.stackSize++;
				}
				int limit = Math.min(stack.getMaxStackSize(), container.getSlot(craftingSlots.get(entry.getKey())).getSlotStackLimit());
				if (!stack.isStackable() || stack.stackSize >= limit) {
					wanted.remove(entry.getKey());
				}
			}
		} while (maxTransfer && !wanted.isEmpty());
		return moved;
	}

	/** Takes one of each wanted item, or nothing at all when one is missing. */
	@Nullable
	private static Map<Integer, ItemStack> takeSet(@Nonnull Container container, @Nonnull EntityPlayer player, @Nonnull Map<Integer, ItemStack> wanted, @Nonnull Map<Integer, ItemStack> moved, @Nonnull List<Integer> sourceSlots) {
		Map<Integer, ItemStack> set = new HashMap<>();
		Map<Slot, ItemStack> originalSlotContents = new HashMap<>();
		for (Map.Entry<Integer, ItemStack> entry : wanted.entrySet()) {
			ItemStack sameAs = moved.get(entry.getKey());
			Slot slot = findSlot(container, player, sourceSlots, entry.getValue(), sameAs);
			ItemStack taken = null;
			if (slot != null) {
				if (!originalSlotContents.containsKey(slot)) {
					originalSlotContents.put(slot, slot.getStack().copy());
				}
				taken = slot.decrStackSize(1);
			}
			if (taken == null) {
				// abort! put removed items back where the came from
				for (Map.Entry<Slot, ItemStack> slotEntry : originalSlotContents.entrySet()) {
					slotEntry.getKey().putStack(slotEntry.getValue());
				}
				return null;
			}
			set.put(entry.getKey(), taken);
		}
		return set;
	}

	/** @param sameAs what is already in the place of the recipe: more of it must be the very same item */
	@Nullable
	private static Slot findSlot(@Nonnull Container container, @Nonnull EntityPlayer player, @Nonnull List<Integer> slotNumbers, @Nonnull ItemStack wanted, @Nullable ItemStack sameAs) {
		StackHelper stackHelper = Internal.getStackHelper();
		for (Integer slotNumber : slotNumbers) {
			Slot slot = container.getSlot(slotNumber);
			ItemStack stack = slot.getStack();
			if (stack == null || !canTake(slot, player)) {
				continue;
			}
			if (sameAs == null ? stackHelper.isEquivalent(wanted, stack) : stack.isItemEqual(sameAs) && ItemStack.areItemStackTagsEqual(stack, sameAs)) {
				return slot;
			}
		}
		return null;
	}
}

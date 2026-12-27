package net.minecraft.item.crafting;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

public interface IRecipe {
    boolean func_77569_a(InventoryCrafting inv, World world);

    ItemStack func_77572_b(InventoryCrafting inv);

    ItemStack[] func_179532_b(InventoryCrafting inv);
}

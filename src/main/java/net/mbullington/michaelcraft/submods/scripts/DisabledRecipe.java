package net.mbullington.michaelcraft.submods.scripts;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;
import net.minecraftforge.registries.IForgeRegistryEntry;

/**
 * A "disabled" recipe that can never be crafted.
 * Used to replace removed recipes while keeping their registry name
 * so that advancements that reference those recipes don't break.
 */
public class DisabledRecipe extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {

    private final ItemStack originalOutput;

    public DisabledRecipe(ItemStack originalOutput) {
        this.originalOutput = originalOutput.copy();
    }

    @Override
    public boolean matches(InventoryCrafting inv, World worldIn) {
        // Never matches - recipe is disabled
        return false;
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting inv) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canFit(int width, int height) {
        return false;
    }

    @Override
    public ItemStack getRecipeOutput() {
        // Return the original output so JEI/advancements can still reference it
        // But the recipe can never actually be crafted
        return originalOutput;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inv) {
        return NonNullList.withSize(inv.getSizeInventory(), ItemStack.EMPTY);
    }

    @Override
    public boolean isDynamic() {
        // Mark as dynamic so it doesn't show in recipe book
        return true;
    }
}


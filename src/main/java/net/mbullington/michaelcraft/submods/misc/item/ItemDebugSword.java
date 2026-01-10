package net.mbullington.michaelcraft.submods.misc.item;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Debug sword with 3x faster enchantment glint animation.
 */
public class ItemDebugSword extends ItemSword {

    public ItemDebugSword(ToolMaterial material) {
        super(material);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean hasEffect(ItemStack stack) {
        return true; // Always show enchantment glint
    }

}

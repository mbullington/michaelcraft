package net.mbullington.michaelcraft.submods.adventure.handler;

import net.mbullington.michaelcraft.submods.adventure.util.CompassNBTHelper;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Adds tooltip information for magnetized compasses.
 */
@SideOnly(Side.CLIENT)
public class CompassTooltipHandler {

    @SubscribeEvent
    public void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();

        // Only handle compasses
        if (stack.getItem() != Items.COMPASS) {
            return;
        }

        // Check if magnetized
        if (CompassNBTHelper.isMagnetized(stack)) {
            BlockPos pos = CompassNBTHelper.getLodestonePos(stack);
            int dimension = CompassNBTHelper.getLodestoneDimension(stack);
            boolean tracked = CompassNBTHelper.isLodestoneTracked(stack);

            // Add "Magnetized" label
            event.getToolTip().add(TextFormatting.LIGHT_PURPLE + "Magnetized");

            // Add position info
            if (pos != null) {
                String dimName = getDimensionName(dimension);
                event.getToolTip().add(TextFormatting.GRAY + "Lodestone: " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ());
                event.getToolTip().add(TextFormatting.GRAY + "Dimension: " + dimName);

                if (!tracked) {
                    event.getToolTip().add(TextFormatting.RED + "Lodestone missing!");
                }
            }
        }
    }

    private String getDimensionName(int dimension) {
        switch (dimension) {
            case 0:
                return "Overworld";
            case -1:
                return "Nether";
            case 1:
                return "End";
            default:
                return "Dimension " + dimension;
        }
    }
}

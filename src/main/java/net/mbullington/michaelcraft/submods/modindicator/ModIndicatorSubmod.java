package net.mbullington.michaelcraft.submods.modindicator;

import net.mbullington.michaelcraft.submod.Submod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/**
 * Shows which mod an item comes from in the tooltip.
 * Based on LiMi (Lightweight Mod Indicator) by Vazkii.
 * https://gist.github.com/Vazkii/2608fe308a46a16172e0
 */
public class ModIndicatorSubmod extends Submod {

    private static final String FORMATTING = "\u00a7e\u00a7o"; // Yellow italic

    @Override
    public String getId() {
        return "modindicator";
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onTooltip(ItemTooltipEvent event) {
        String itemName = ForgeRegistries.ITEMS.getKey(event.getItemStack().getItem()).toString();
        String modId = itemName.split(":")[0];
        ModContainer mod = Loader.instance().getIndexedModList().get(modId);
        String name = mod == null ? "Minecraft" : mod.getName();
        event.getToolTip().add(FORMATTING + name);
    }
}

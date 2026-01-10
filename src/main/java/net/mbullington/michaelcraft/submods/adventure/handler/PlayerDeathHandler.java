package net.mbullington.michaelcraft.submods.adventure.handler;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.submods.adventure.AdventureSubmod;
import net.mbullington.michaelcraft.submods.adventure.tileentity.TileEntityGravestone;
import net.mbullington.michaelcraft.submods.adventure.util.PlayerDeathHelper;
import net.mbullington.michaelcraft.submods.adventure.util.PositionedItemStack;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import net.mbullington.michaelcraft.submods.adventure.network.DeathPositionPacket;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles player death to spawn gravestones and item pickup for slot restoration.
 */
public class PlayerDeathHandler {

    /**
     * Handle player death - collect items directly from inventory and store in gravestone.
     * Uses LivingDeathEvent to access inventory BEFORE vanilla creates drops.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLivingDeath(LivingDeathEvent event) {
        // Only handle player deaths
        if (!(event.getEntity() instanceof EntityPlayerMP)) {
            return;
        }

        EntityPlayerMP player = (EntityPlayerMP) event.getEntity();
        World world = player.world;

        if (world.isRemote) {
            return;
        }

        // Send death position to client for compass marker
        BlockPos deathPos = player.getPosition();
        AdventureSubmod.NETWORK.sendTo(
                new DeathPositionPacket(deathPos, player.dimension),
                player
        );

        // Check if keepInventory is enabled
        GameRules rules = world.getGameRules();
        if (rules.getBoolean("keepInventory")) {
            return;
        }

        // Find a valid position for the gravestone
        PlayerDeathHelper.BlockCheckResult result = PlayerDeathHelper.findGravePosition(world, deathPos, 6);

        if (!result.allowed || result.pos == null) {
            Michaelcraft.LOGGER.warn("Could not find valid gravestone position for {} near {}",
                    player.getName(), deathPos);
            return;  // Let vanilla handle drops
        }

        // Collect items DIRECTLY from inventory with slot indices
        List<PositionedItemStack> inventory = new ArrayList<>();
        InventoryPlayer inv = player.inventory;

        // Main inventory (slots 0-35)
        for (int i = 0; i < inv.mainInventory.size(); i++) {
            ItemStack stack = inv.mainInventory.get(i);
            if (!stack.isEmpty() && !hasVanishingCurse(stack)) {
                inventory.add(new PositionedItemStack(stack.copy(), i, null));
                inv.mainInventory.set(i, ItemStack.EMPTY);  // Clear to prevent vanilla drop
            }
        }

        // Armor (slots 36-39)
        for (int i = 0; i < inv.armorInventory.size(); i++) {
            ItemStack stack = inv.armorInventory.get(i);
            if (!stack.isEmpty() && !hasVanishingCurse(stack)) {
                inventory.add(new PositionedItemStack(stack.copy(), 36 + i, null));
                inv.armorInventory.set(i, ItemStack.EMPTY);
            }
        }

        // Offhand (slot 40)
        for (int i = 0; i < inv.offHandInventory.size(); i++) {
            ItemStack stack = inv.offHandInventory.get(i);
            if (!stack.isEmpty() && !hasVanishingCurse(stack)) {
                inventory.add(new PositionedItemStack(stack.copy(), 40 + i, null));
                inv.offHandInventory.set(i, ItemStack.EMPTY);
            }
        }

        // Baubles support via reflection
        if (Loader.isModLoaded("baubles")) {
            collectBaubles(player, inventory);
        }

        if (inventory.isEmpty()) {
            return;  // Nothing to store
        }

        // Place the gravestone
        BlockPos gravePos = result.pos;
        world.setBlockState(gravePos, AdventureSubmod.GRAVESTONE.getDefaultState());

        TileEntity te = world.getTileEntity(gravePos);
        if (te instanceof TileEntityGravestone) {
            TileEntityGravestone gravestone = (TileEntityGravestone) te;
            gravestone.setInventory(inventory);
            gravestone.setOwner(player.getGameProfile());

            Michaelcraft.LOGGER.info("Placed gravestone for {} at {} with {} items",
                    player.getName(), gravePos, inventory.size());
        } else {
            Michaelcraft.LOGGER.error("Failed to get gravestone tile entity at {}", gravePos);
        }

        // Don't cancel event - player still dies, but inventory is cleared so no vanilla drops
    }

    /**
     * Collect items from Baubles inventory via reflection.
     */
    private void collectBaubles(EntityPlayer player, List<PositionedItemStack> inventory) {
        try {
            Class<?> baublesApiClass = Class.forName("baubles.api.BaublesApi");
            java.lang.reflect.Method getBaublesHandler = baublesApiClass.getMethod("getBaublesHandler", EntityPlayer.class);
            Object handler = getBaublesHandler.invoke(null, player);

            if (handler != null) {
                Class<?> handlerClass = handler.getClass();
                java.lang.reflect.Method getSlots = handlerClass.getMethod("getSlots");
                java.lang.reflect.Method getStackInSlot = handlerClass.getMethod("getStackInSlot", int.class);
                java.lang.reflect.Method setStackInSlot = handlerClass.getMethod("setStackInSlot", int.class, ItemStack.class);

                int slots = (int) getSlots.invoke(handler);
                String[] baubleSlotNames = {"AMULET", "RING1", "RING2", "BELT", "HEAD", "BODY", "CHARM"};

                for (int i = 0; i < slots; i++) {
                    ItemStack stack = (ItemStack) getStackInSlot.invoke(handler, i);
                    if (stack != null && !stack.isEmpty() && !hasVanishingCurse(stack)) {
                        String baubleSlot = i < baubleSlotNames.length ? baubleSlotNames[i] : "BAUBLE_" + i;
                        inventory.add(new PositionedItemStack(stack.copy(), -1, baubleSlot));
                        setStackInSlot.invoke(handler, i, ItemStack.EMPTY);
                    }
                }
            }
        } catch (Exception e) {
            Michaelcraft.LOGGER.debug("Could not collect baubles: {}", e.getMessage());
        }
    }

    /**
     * Check if item has Curse of Vanishing.
     */
    private boolean hasVanishingCurse(ItemStack stack) {
        return EnchantmentHelper.getEnchantmentLevel(Enchantments.VANISHING_CURSE, stack) > 0;
    }

    /**
     * Handle item pickup to restore items to original slots.
     */
    @SubscribeEvent
    public void onItemPickup(EntityItemPickupEvent event) {
        EntityPlayer player = event.getEntityPlayer();
        ItemStack stack = event.getItem().getItem();

        if (!PositionedItemStack.hasSlotData(stack)) {
            return;  // Not a gravestone item, let vanilla handle it
        }

        // Try to restore to original slot
        int slot = PositionedItemStack.getSlotFromStack(stack);
        String baubleSlot = PositionedItemStack.getBaubleSlotFromStack(stack);

        boolean restored = false;

        // Try Baubles slot first
        if (baubleSlot != null && Loader.isModLoaded("baubles")) {
            restored = tryRestoreToBaubleSlot(player, stack, baubleSlot);
        }

        // Try regular inventory slot
        if (!restored && slot >= 0) {
            restored = tryRestoreToSlot(player, stack, slot);
        }

        if (restored) {
            // Clear slot data since item is restored
            PositionedItemStack.clearSlotData(stack);

            // Cancel the event since we handled the item
            event.getItem().setDead();
            event.setCanceled(true);
        } else {
            // Clear slot data but let vanilla handle pickup
            PositionedItemStack.clearSlotData(stack);
        }
    }

    /**
     * Try to restore item to original inventory slot.
     */
    private boolean tryRestoreToSlot(EntityPlayer player, ItemStack stack, int slot) {
        InventoryPlayer inventory = player.inventory;

        // Handle different slot ranges
        if (slot >= 0 && slot < 36) {
            // Main inventory (0-35)
            if (inventory.mainInventory.get(slot).isEmpty()) {
                inventory.mainInventory.set(slot, stack.copy());
                return true;
            }
        } else if (slot >= 36 && slot < 40) {
            // Armor slots (36-39)
            int armorSlot = slot - 36;
            if (inventory.armorInventory.get(armorSlot).isEmpty()) {
                inventory.armorInventory.set(armorSlot, stack.copy());
                return true;
            }
        } else if (slot >= 40 && slot < 41) {
            // Offhand (40)
            int offhandSlot = slot - 40;
            if (inventory.offHandInventory.get(offhandSlot).isEmpty()) {
                inventory.offHandInventory.set(offhandSlot, stack.copy());
                return true;
            }
        }

        return false;
    }

    /**
     * Try to restore item to Baubles slot (soft dependency).
     */
    private boolean tryRestoreToBaubleSlot(EntityPlayer player, ItemStack stack, String baubleSlot) {
        try {
            Class<?> baublesApiClass = Class.forName("baubles.api.BaublesApi");
            java.lang.reflect.Method getBaublesHandler = baublesApiClass.getMethod("getBaublesHandler", EntityPlayer.class);
            Object handler = getBaublesHandler.invoke(null, player);

            if (handler != null) {
                Class<?> handlerClass = handler.getClass();
                java.lang.reflect.Method getSlots = handlerClass.getMethod("getSlots");
                java.lang.reflect.Method getStackInSlot = handlerClass.getMethod("getStackInSlot", int.class);
                java.lang.reflect.Method setStackInSlot = handlerClass.getMethod("setStackInSlot", int.class, ItemStack.class);
                java.lang.reflect.Method isItemValidForSlot = handlerClass.getMethod("isItemValidForSlot", int.class, ItemStack.class);

                int slot = getBaubleSlotIndex(baubleSlot);
                int slots = (int) getSlots.invoke(handler);

                if (slot >= 0 && slot < slots) {
                    ItemStack existing = (ItemStack) getStackInSlot.invoke(handler, slot);
                    boolean valid = (boolean) isItemValidForSlot.invoke(handler, slot, stack);

                    if ((existing == null || existing.isEmpty()) && valid) {
                        setStackInSlot.invoke(handler, slot, stack.copy());
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            // Baubles not available or API changed
        }

        return false;
    }

    /**
     * Convert bauble slot name to index.
     */
    private int getBaubleSlotIndex(String slotName) {
        switch (slotName) {
            case "AMULET": return 0;
            case "RING1": return 1;
            case "RING2": return 2;
            case "BELT": return 3;
            case "HEAD": return 4;
            case "BODY": return 5;
            case "CHARM": return 6;
            default:
                if (slotName.startsWith("BAUBLE_")) {
                    try {
                        return Integer.parseInt(slotName.substring(7));
                    } catch (NumberFormatException e) {
                        return -1;
                    }
                }
                return -1;
        }
    }

}

package net.mbullington.michaelcraft.submods.adventure.util;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.border.WorldBorder;
import net.minecraftforge.fml.common.Loader;

import javax.annotation.Nullable;

/**
 * Helper utilities for player death handling and gravestone placement.
 */
public class PlayerDeathHelper {

    /**
     * Functional interface for consuming items during inventory collection.
     */
    @FunctionalInterface
    public interface ItemConsumer {
        void addItem(ItemStack stack, int slot, @Nullable String baubleSlot);
    }

    /**
     * Collect all items from a player's inventory.
     * Clears the inventory after collecting.
     *
     * @param player   The player to collect items from
     * @param consumer The consumer to receive each item
     */
    public static void getPlayerItemStacks(EntityPlayerMP player, ItemConsumer consumer) {
        InventoryPlayer inventory = player.inventory;

        // Main inventory (0-35: hotbar 0-8, main 9-35)
        for (int slot = 0; slot < inventory.mainInventory.size(); slot++) {
            ItemStack stack = inventory.mainInventory.get(slot);
            if (!stack.isEmpty()) {
                consumer.addItem(stack.copy(), slot, null);
                inventory.mainInventory.set(slot, ItemStack.EMPTY);
            }
        }

        // Armor inventory (slots 36-39 in player inventory)
        for (int slot = 0; slot < inventory.armorInventory.size(); slot++) {
            ItemStack stack = inventory.armorInventory.get(slot);
            if (!stack.isEmpty()) {
                // Armor slots are 36-39 in combined inventory
                consumer.addItem(stack.copy(), 36 + slot, null);
                inventory.armorInventory.set(slot, ItemStack.EMPTY);
            }
        }

        // Offhand inventory (slot 40)
        for (int slot = 0; slot < inventory.offHandInventory.size(); slot++) {
            ItemStack stack = inventory.offHandInventory.get(slot);
            if (!stack.isEmpty()) {
                consumer.addItem(stack.copy(), 40 + slot, null);
                inventory.offHandInventory.set(slot, ItemStack.EMPTY);
            }
        }

        // Cursor stack (item being held with mouse)
        ItemStack cursorStack = player.inventory.getItemStack();
        if (!cursorStack.isEmpty()) {
            consumer.addItem(cursorStack.copy(), -1, null);
            player.inventory.setItemStack(ItemStack.EMPTY);
        }

        // Baubles integration (if available)
        if (Loader.isModLoaded("baubles")) {
            collectBaubles(player, consumer);
        }
    }

    /**
     * Collect items from Baubles inventory (soft dependency).
     */
    private static void collectBaubles(EntityPlayerMP player, ItemConsumer consumer) {
        try {
            // Use reflection to avoid hard dependency
            Class<?> baublesApiClass = Class.forName("baubles.api.BaublesApi");
            java.lang.reflect.Method getBaublesHandler = baublesApiClass.getMethod("getBaublesHandler", net.minecraft.entity.player.EntityPlayer.class);
            Object handler = getBaublesHandler.invoke(null, player);

            if (handler != null) {
                Class<?> handlerClass = handler.getClass();
                java.lang.reflect.Method getSlots = handlerClass.getMethod("getSlots");
                java.lang.reflect.Method getStackInSlot = handlerClass.getMethod("getStackInSlot", int.class);
                java.lang.reflect.Method setStackInSlot = handlerClass.getMethod("setStackInSlot", int.class, ItemStack.class);

                int slots = (int) getSlots.invoke(handler);
                for (int slot = 0; slot < slots; slot++) {
                    ItemStack stack = (ItemStack) getStackInSlot.invoke(handler, slot);
                    if (stack != null && !stack.isEmpty()) {
                        // Convert slot index to bauble type name
                        String baubleSlot = getBaubleSlotName(slot);
                        consumer.addItem(stack.copy(), slot, baubleSlot);
                        setStackInSlot.invoke(handler, slot, ItemStack.EMPTY);
                    }
                }
            }
        } catch (Exception e) {
            // Baubles not available or API changed, silently ignore
        }
    }

    /**
     * Convert Baubles slot index to slot type name.
     * Standard Baubles slots: 0=AMULET, 1=RING1, 2=RING2, 3=BELT, 4=HEAD, 5=BODY, 6=CHARM
     */
    private static String getBaubleSlotName(int slot) {
        switch (slot) {
            case 0: return "AMULET";
            case 1: return "RING1";
            case 2: return "RING2";
            case 3: return "BELT";
            case 4: return "HEAD";
            case 5: return "BODY";
            case 6: return "CHARM";
            default: return "BAUBLE_" + slot;
        }
    }

    /**
     * Result of grave position search.
     */
    public static class BlockCheckResult {
        @Nullable
        public final BlockPos pos;
        public final boolean allowed;

        public BlockCheckResult(@Nullable BlockPos pos, boolean allowed) {
            this.pos = pos;
            this.allowed = allowed;
        }
    }

    /**
     * Find a valid position to place a gravestone at the death location.
     * Searches straight down to find solid ground, rejects lava and void deaths.
     *
     * @param world    The world
     * @param blockPos The death position
     * @return Result containing position (if found) and whether placement is allowed
     */
    public static BlockCheckResult findGravePosition(World world, BlockPos blockPos, int maxDistance) {
        // Reject void deaths
        if (blockPos.getY() < 0) {
            return new BlockCheckResult(null, false);
        }

        WorldBorder border = world.getWorldBorder();

        // Clamp position to world bounds
        int x = MathHelper.clamp(blockPos.getX(), (int) border.minX() + 1, (int) border.maxX() - 1);
        int y = MathHelper.clamp(blockPos.getY(), 1, world.getActualHeight() - 1);
        int z = MathHelper.clamp(blockPos.getZ(), (int) border.minZ() + 1, (int) border.maxZ() - 1);

        // Search straight down for ground
        BlockPos groundPos = findGroundPosition(world, x, y, z);
        if (groundPos != null) {
            return new BlockCheckResult(groundPos, true);
        }

        return new BlockCheckResult(null, false);
    }

    /**
     * Find a valid ground position at the given x,z coordinates.
     * Searches downward from startY to find air above solid non-lava ground.
     *
     * @return Valid position or null if none found (lava, void, etc.)
     */
    @Nullable
    private static BlockPos findGroundPosition(World world, int x, int startY, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, startY, z);

        // Search downward for solid ground
        for (int y = startY; y >= 1; y--) {
            pos.setY(y);
            IBlockState state = world.getBlockState(pos);

            if (world.isAirBlock(pos)) {
                // Check what's below
                pos.setY(y - 1);
                IBlockState below = world.getBlockState(pos);

                // Reject if above lava
                if (below.getMaterial() == Material.LAVA) {
                    return null;
                }

                // Found valid spot: air with solid ground below
                if (below.getMaterial().isSolid()) {
                    return new BlockPos(x, y, z);
                }

                // Reset for next iteration
                pos.setY(y);
            }
        }

        // No valid ground found (void or all air)
        return null;
    }

}

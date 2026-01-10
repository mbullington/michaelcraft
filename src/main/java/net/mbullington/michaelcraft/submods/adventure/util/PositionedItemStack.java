package net.mbullington.michaelcraft.submods.adventure.util;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Wrapper for ItemStack that preserves original slot information.
 * Used by gravestones to restore items to their original positions.
 */
public class PositionedItemStack {

    public static final String SLOT_TAG = "GravestoneSlot";
    public static final String BAUBLE_SLOT_TAG = "GravestoneBaubleSlot";

    private final ItemStack stack;
    private final int slot;  // -1 if no slot info
    @Nullable
    private final String baubleSlot;  // null if not a bauble, e.g., "AMULET", "RING1"

    public PositionedItemStack(ItemStack stack, int slot, @Nullable String baubleSlot) {
        this.stack = stack;
        this.slot = slot;
        this.baubleSlot = baubleSlot;

        // Store slot info in item NBT for restoration on pickup
        NBTTagCompound nbt = stack.getTagCompound();
        if (nbt == null) {
            nbt = new NBTTagCompound();
            stack.setTagCompound(nbt);
        }

        if (slot >= 0) {
            nbt.setInteger(SLOT_TAG, slot);
        }
        if (baubleSlot != null) {
            nbt.setString(BAUBLE_SLOT_TAG, baubleSlot);
        }
    }

    public ItemStack getStack() {
        return stack;
    }

    public int getSlot() {
        return slot;
    }

    @Nullable
    public String getBaubleSlot() {
        return baubleSlot;
    }

    public boolean isEmpty() {
        return stack.isEmpty();
    }

    /**
     * Create a PositionedItemStack from an ItemStack that already has slot NBT.
     */
    public static PositionedItemStack fromStackWithNbt(ItemStack stack) {
        NBTTagCompound nbt = stack.getTagCompound();
        int slot = -1;
        String baubleSlot = null;

        if (nbt != null) {
            if (nbt.hasKey(SLOT_TAG)) {
                slot = nbt.getInteger(SLOT_TAG);
            }
            if (nbt.hasKey(BAUBLE_SLOT_TAG)) {
                baubleSlot = nbt.getString(BAUBLE_SLOT_TAG);
            }
        }

        return new PositionedItemStack(stack, slot, baubleSlot);
    }

    /**
     * Check if an ItemStack has gravestone slot data.
     */
    public static boolean hasSlotData(ItemStack stack) {
        NBTTagCompound nbt = stack.getTagCompound();
        return nbt != null && (nbt.hasKey(SLOT_TAG) || nbt.hasKey(BAUBLE_SLOT_TAG));
    }

    /**
     * Remove slot data from an ItemStack after restoration.
     */
    public static void clearSlotData(ItemStack stack) {
        NBTTagCompound nbt = stack.getTagCompound();
        if (nbt != null) {
            nbt.removeTag(SLOT_TAG);
            nbt.removeTag(BAUBLE_SLOT_TAG);
            // Clean up empty NBT
            if (nbt.isEmpty()) {
                stack.setTagCompound(null);
            }
        }
    }

    /**
     * Get slot number from ItemStack NBT, or -1 if not present.
     */
    public static int getSlotFromStack(ItemStack stack) {
        NBTTagCompound nbt = stack.getTagCompound();
        if (nbt != null && nbt.hasKey(SLOT_TAG)) {
            return nbt.getInteger(SLOT_TAG);
        }
        return -1;
    }

    /**
     * Get bauble slot from ItemStack NBT, or null if not present.
     */
    @Nullable
    public static String getBaubleSlotFromStack(ItemStack stack) {
        NBTTagCompound nbt = stack.getTagCompound();
        if (nbt != null && nbt.hasKey(BAUBLE_SLOT_TAG)) {
            return nbt.getString(BAUBLE_SLOT_TAG);
        }
        return null;
    }

    /**
     * Serialize to NBT for tile entity storage.
     */
    public NBTTagCompound toNbt() {
        NBTTagCompound nbt = new NBTTagCompound();
        stack.writeToNBT(nbt);
        return nbt;
    }

    /**
     * Deserialize from NBT.
     */
    public static PositionedItemStack fromNbt(NBTTagCompound nbt) {
        ItemStack stack = new ItemStack(nbt);
        return fromStackWithNbt(stack);
    }

    /**
     * Convert list to NBTTagList for storage.
     */
    public static NBTTagList toNbtList(List<PositionedItemStack> stacks) {
        NBTTagList list = new NBTTagList();
        for (PositionedItemStack pis : stacks) {
            if (!pis.isEmpty()) {
                list.appendTag(pis.toNbt());
            }
        }
        return list;
    }

    /**
     * Convert NBTTagList back to list.
     */
    public static List<PositionedItemStack> fromNbtList(NBTTagList list) {
        List<PositionedItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound nbt = list.getCompoundTagAt(i);
            PositionedItemStack pis = fromNbt(nbt);
            if (!pis.isEmpty()) {
                stacks.add(pis);
            }
        }
        return stacks;
    }

}

package net.mbullington.michaelcraft.submods.adventure.tileentity;

import com.mojang.authlib.GameProfile;
import net.mbullington.michaelcraft.submods.adventure.util.PositionedItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.block.state.IBlockState;
import net.minecraftforge.common.util.Constants;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Tile entity for gravestones that stores player inventory on death.
 * Gravestones must be broken to access their contents.
 */
public class TileEntityGravestone extends TileEntity {

    private List<PositionedItemStack> inventory = new ArrayList<>();
    @Nullable
    private GameProfile owner;

    public TileEntityGravestone() {
        super();
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);

        // Read inventory
        if (compound.hasKey("Inventory", Constants.NBT.TAG_LIST)) {
            NBTTagList inventoryList = compound.getTagList("Inventory", Constants.NBT.TAG_COMPOUND);
            this.inventory = PositionedItemStack.fromNbtList(inventoryList);
        } else {
            this.inventory = new ArrayList<>();
        }

        // Read owner profile
        if (compound.hasKey("SkullOwner", Constants.NBT.TAG_COMPOUND)) {
            this.owner = NBTUtil.readGameProfileFromNBT(compound.getCompoundTag("SkullOwner"));
        } else {
            this.owner = null;
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);

        // Write inventory
        compound.setTag("Inventory", PositionedItemStack.toNbtList(inventory));

        // Write owner profile
        if (owner != null) {
            NBTTagCompound ownerNbt = new NBTTagCompound();
            NBTUtil.writeGameProfile(ownerNbt, owner);
            compound.setTag("SkullOwner", ownerNbt);
        }

        return compound;
    }

    // --- Sync methods for client/server communication ---

    @Override
    @Nullable
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(this.pos, 1, this.getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) {
        this.readFromNBT(pkt.getNbtCompound());
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return this.writeToNBT(new NBTTagCompound());
    }

    @Override
    public void handleUpdateTag(NBTTagCompound tag) {
        this.readFromNBT(tag);
    }

    /**
     * Get the stored inventory.
     */
    public List<PositionedItemStack> getInventory() {
        return this.inventory;
    }

    /**
     * Set the inventory and mark dirty.
     */
    public void setInventory(List<PositionedItemStack> inventory) {
        this.inventory.clear();
        this.inventory.addAll(inventory);
        this.markDirty();
        // Notify the world to sync tile entity data
        if (this.world != null) {
            this.world.notifyBlockUpdate(this.pos, this.world.getBlockState(this.pos),
                    this.world.getBlockState(this.pos), 3);
        }
    }

    /**
     * Get the owner's game profile.
     */
    @Nullable
    public GameProfile getOwner() {
        return this.owner;
    }

    /**
     * Set the owner and mark dirty.
     */
    public void setOwner(@Nullable GameProfile profile) {
        this.owner = profile;
        this.markDirty();
    }

    /**
     * Get item count for display purposes.
     */
    public int getItemCount() {
        return inventory.size();
    }

    /**
     * Prevent tile entity from being replaced when block state changes (e.g., LIT property).
     * This is critical - without this, changing the LIT state recreates the tile entity
     * and loses all inventory data.
     */
    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        // Only refresh if the block type itself changes, not just the state
        return oldState.getBlock() != newState.getBlock();
    }

}

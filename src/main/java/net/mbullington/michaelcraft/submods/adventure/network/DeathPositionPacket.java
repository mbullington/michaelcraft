package net.mbullington.michaelcraft.submods.adventure.network;

import io.netty.buffer.ByteBuf;
import net.mbullington.michaelcraft.submods.adventure.compass.client.DeathCompassProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Packet sent from server to client when a player dies, containing the death position.
 * The client uses this to show a compass marker pointing to where they died.
 */
public class DeathPositionPacket implements IMessage {

    private BlockPos pos;
    private int dimension;

    // Required default constructor for Forge network
    public DeathPositionPacket() {
    }

    public DeathPositionPacket(BlockPos pos, int dimension) {
        this.pos = pos;
        this.dimension = dimension;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.pos = BlockPos.fromLong(buf.readLong());
        this.dimension = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeLong(pos.toLong());
        buf.writeInt(dimension);
    }

    /**
     * Handler for the death position packet on the client side.
     */
    public static class Handler implements IMessageHandler<DeathPositionPacket, IMessage> {

        @Override
        @SideOnly(Side.CLIENT)
        public IMessage onMessage(DeathPositionPacket message, MessageContext ctx) {
            // Schedule on main thread
            Minecraft.getMinecraft().addScheduledTask(() -> {
                DeathCompassProvider.setDeathPosition(message.pos, message.dimension);
            });
            return null;
        }
    }
}

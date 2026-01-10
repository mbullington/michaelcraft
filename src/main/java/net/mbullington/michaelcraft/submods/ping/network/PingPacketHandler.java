package net.mbullington.michaelcraft.submods.ping.network;

import net.mbullington.michaelcraft.submods.ping.PingData;
import net.mbullington.michaelcraft.submods.ping.PingManager;
import net.mbullington.michaelcraft.submods.ping.PingSubmod;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Server-side handler for incoming ping packets from clients.
 */
public class PingPacketHandler implements IMessageHandler<PingPacket, IMessage> {

    @Override
    public IMessage onMessage(PingPacket message, MessageContext ctx) {
        EntityPlayerMP sender = ctx.getServerHandler().player;

        sender.getServerWorld().addScheduledTask(() -> {
            // Validate the ping is from the actual player (security check)
            if (!sender.getUniqueID().equals(message.getPlayerId())) {
                return;
            }

            // Validate distance (anti-cheat: max 256 blocks)
            double dx = message.getX() - sender.posX;
            double dy = message.getY() - sender.posY;
            double dz = message.getZ() - sender.posZ;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq > 256 * 256) {
                return;
            }

            // Broadcast to all players in the same dimension
            PingSubmod.NETWORK.sendToDimension(message, sender.dimension);
        });

        return null;
    }

    /**
     * Client-side handler for receiving broadcast pings from server.
     */
    public static class ClientHandler implements IMessageHandler<PingPacket, IMessage> {

        @Override
        @SideOnly(Side.CLIENT)
        public IMessage onMessage(PingPacket message, MessageContext ctx) {
            Minecraft.getMinecraft().addScheduledTask(() -> {
                PingData ping = new PingData(
                        message.getPlayerId(),
                        message.getPlayerName(),
                        message.getX(),
                        message.getY(),
                        message.getZ(),
                        message.getDimension(),
                        message.getCreatedAt()
                );
                PingManager.INSTANCE.addPing(ping);

                // Play ping sound at the player's location (so it's always audible)
                Minecraft mc = Minecraft.getMinecraft();
                if (mc.world != null && mc.player != null) {
                    mc.player.playSound(
                            SoundEvents.BLOCK_NOTE_PLING,
                            1.0f,  // volume
                            1.5f   // pitch (higher = more "ping"-like)
                    );
                }
            });

            return null;
        }
    }

}

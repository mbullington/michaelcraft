package net.mbullington.michaelcraft.submods.ping.network;

import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

import java.util.UUID;

/**
 * Network packet for transmitting ping data between client and server.
 */
public class PingPacket implements IMessage {

    private UUID playerId;
    private String playerName;
    private double x, y, z;
    private int dimension;
    private long createdAt;

    // Required no-arg constructor for Forge
    public PingPacket() {}

    public PingPacket(UUID playerId, String playerName, double x, double y, double z, int dimension) {
        this.playerId = playerId;
        this.playerName = playerName;
        this.x = x;
        this.y = y;
        this.z = z;
        this.dimension = dimension;
        this.createdAt = System.currentTimeMillis();
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        long mostSig = buf.readLong();
        long leastSig = buf.readLong();
        this.playerId = new UUID(mostSig, leastSig);
        this.playerName = ByteBufUtils.readUTF8String(buf);
        this.x = buf.readDouble();
        this.y = buf.readDouble();
        this.z = buf.readDouble();
        this.dimension = buf.readInt();
        this.createdAt = buf.readLong();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeLong(playerId.getMostSignificantBits());
        buf.writeLong(playerId.getLeastSignificantBits());
        ByteBufUtils.writeUTF8String(buf, playerName);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeInt(dimension);
        buf.writeLong(createdAt);
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public String getPlayerName() {
        return playerName;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getZ() {
        return z;
    }

    public int getDimension() {
        return dimension;
    }

    public long getCreatedAt() {
        return createdAt;
    }

}

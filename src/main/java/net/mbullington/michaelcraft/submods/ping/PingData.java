package net.mbullington.michaelcraft.submods.ping;

import java.util.UUID;

/**
 * Immutable data class representing a single ping marker in the world.
 */
public class PingData {

    public static final long PING_DURATION_MS = 5000L; // 5 seconds

    private final UUID playerId;
    private final String playerName;
    private final double x, y, z;
    private final int dimension;
    private final long createdAt;

    public PingData(UUID playerId, String playerName, double x, double y, double z, int dimension) {
        this(playerId, playerName, x, y, z, dimension, System.currentTimeMillis());
    }

    public PingData(UUID playerId, String playerName, double x, double y, double z, int dimension, long createdAt) {
        this.playerId = playerId;
        this.playerName = playerName;
        this.x = x;
        this.y = y;
        this.z = z;
        this.dimension = dimension;
        this.createdAt = createdAt;
    }

    public boolean isExpired() {
        return System.currentTimeMillis() - createdAt > PING_DURATION_MS;
    }

    /**
     * Returns alpha value for rendering (fades out during last second).
     */
    public float getAlpha() {
        long remaining = PING_DURATION_MS - (System.currentTimeMillis() - createdAt);
        if (remaining <= 1000L) {
            return Math.max(0f, remaining / 1000f);
        }
        return 1.0f;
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

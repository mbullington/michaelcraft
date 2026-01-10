package net.mbullington.michaelcraft.submods.ping;

import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * Singleton that manages all active pings with thread-safe operations.
 */
public class PingManager {

    public static final PingManager INSTANCE = new PingManager();

    private final List<PingData> activePings = new CopyOnWriteArrayList<>();

    private PingManager() {}

    public void addPing(PingData ping) {
        // Remove existing ping from same player (one ping per player at a time)
        activePings.removeIf(p -> p.getPlayerId().equals(ping.getPlayerId()));
        activePings.add(ping);
    }

    public List<PingData> getActivePings() {
        return activePings;
    }

    public List<PingData> getPingsForDimension(int dimension) {
        return activePings.stream()
                .filter(p -> p.getDimension() == dimension)
                .collect(Collectors.toList());
    }

    public void clearPlayerPing(UUID playerId) {
        activePings.removeIf(p -> p.getPlayerId().equals(playerId));
    }

    public void clear() {
        activePings.clear();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        activePings.removeIf(PingData::isExpired);
    }

}

package net.mbullington.michaelcraft.submods.ping;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.Reference;
import net.mbullington.michaelcraft.submod.Submod;
import net.mbullington.michaelcraft.submods.adventure.compass.CompassMarkerRegistry;
import net.mbullington.michaelcraft.submods.ping.client.PingCompassProvider;
import net.mbullington.michaelcraft.submods.ping.client.PingKeyHandler;
import net.mbullington.michaelcraft.submods.ping.client.PingRenderer;
import net.mbullington.michaelcraft.submods.ping.network.PingPacket;
import net.mbullington.michaelcraft.submods.ping.network.PingPacketHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/**
 * Ping submod - Apex Legends-style world pinging system.
 * Press V to mark a location visible to all players.
 */
public class PingSubmod extends Submod {

    public static SimpleNetworkWrapper NETWORK;

    private static final int PING_TO_SERVER_ID = 0;
    private static final int PING_TO_CLIENT_ID = 1;

    @Override
    public String getId() {
        return "ping";
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        Michaelcraft.LOGGER.info("Initializing ping system...");

        // Register network channel
        NETWORK = NetworkRegistry.INSTANCE.newSimpleChannel(Reference.MOD_ID + ":ping");

        // Client -> Server: player sends ping
        NETWORK.registerMessage(
                PingPacketHandler.class,
                PingPacket.class,
                PING_TO_SERVER_ID,
                Side.SERVER
        );

        // Server -> Client: broadcast ping to all players
        NETWORK.registerMessage(
                PingPacketHandler.ClientHandler.class,
                PingPacket.class,
                PING_TO_CLIENT_ID,
                Side.CLIENT
        );
    }

    @Override
    public void init(FMLInitializationEvent event) {
        // Register event handlers
        MinecraftForge.EVENT_BUS.register(new PingKeyHandler());
        MinecraftForge.EVENT_BUS.register(new PingRenderer());
        MinecraftForge.EVENT_BUS.register(PingManager.INSTANCE);

        // Register compass integration
        CompassMarkerRegistry.register(new PingCompassProvider());

        Michaelcraft.LOGGER.info("Ping system ready! Press V to ping.");
    }

}

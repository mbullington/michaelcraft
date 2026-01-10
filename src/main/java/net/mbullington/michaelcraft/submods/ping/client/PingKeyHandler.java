package net.mbullington.michaelcraft.submods.ping.client;

import net.mbullington.michaelcraft.submods.ping.PingSubmod;
import net.mbullington.michaelcraft.submods.ping.network.PingPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

/**
 * Handles the ping keybind (V) and raycasting to determine ping location.
 */
@SideOnly(Side.CLIENT)
public class PingKeyHandler {

    private static final KeyBinding PING_KEY = new KeyBinding(
            "key.michaelcraft.ping",
            Keyboard.KEY_V,
            "key.categories.michaelcraft"
    );

    private static final double PING_RANGE = 256.0;

    public PingKeyHandler() {
        ClientRegistry.registerKeyBinding(PING_KEY);
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (!PING_KEY.isPressed()) return;

        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.player;
        World world = mc.world;

        if (player == null || world == null) return;

        // Raycast to find target position
        Vec3d eyePos = player.getPositionEyes(1.0f);
        Vec3d lookVec = player.getLookVec();
        Vec3d endPos = eyePos.add(lookVec.scale(PING_RANGE));

        RayTraceResult result = world.rayTraceBlocks(eyePos, endPos, false, true, false);

        double targetX, targetY, targetZ;

        if (result != null && result.typeOfHit == RayTraceResult.Type.BLOCK) {
            // Hit a block - ping at the hit position
            targetX = result.hitVec.x;
            targetY = result.hitVec.y;
            targetZ = result.hitVec.z;
        } else {
            // No block hit - ping at max range
            targetX = endPos.x;
            targetY = endPos.y;
            targetZ = endPos.z;
        }

        // Send ping packet to server
        PingPacket packet = new PingPacket(
                player.getUniqueID(),
                player.getName(),
                targetX, targetY, targetZ,
                player.dimension
        );
        PingSubmod.NETWORK.sendToServer(packet);
    }

}

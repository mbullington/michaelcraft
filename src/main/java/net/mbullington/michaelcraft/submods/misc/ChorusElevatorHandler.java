package net.mbullington.michaelcraft.submods.misc;

import net.mbullington.michaelcraft.submods.misc.block.BlockChorusElevator;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Handles chorus elevator teleportation logic.
 * Detects player jump/sneak while standing on elevator blocks.
 */
public class ChorusElevatorHandler {

    private static final int MAX_RANGE = 64;
    private static final long COOLDOWN_MS = 500;

    private final Map<EntityPlayer, Boolean> wasOnGround = new WeakHashMap<>();
    private final Map<EntityPlayer, Long> lastTeleportTime = new WeakHashMap<>();
    private final Map<EntityPlayer, Boolean> wasSneaking = new WeakHashMap<>();

    @SubscribeEvent
    public void onLivingUpdate(LivingEvent.LivingUpdateEvent event) {
        if (!(event.getEntity() instanceof EntityPlayer)) return;
        if (event.getEntity().world.isRemote) return; // Server-side only

        EntityPlayer player = (EntityPlayer) event.getEntity();
        BlockPos below = player.getPosition().down();

        if (!(player.world.getBlockState(below).getBlock() instanceof BlockChorusElevator)) {
            wasOnGround.remove(player);
            wasSneaking.remove(player);
            return;
        }

        // Cooldown check
        long now = System.currentTimeMillis();
        if (lastTeleportTime.getOrDefault(player, 0L) + COOLDOWN_MS > now) return;

        boolean onGroundNow = player.onGround;
        boolean sneakingNow = player.isSneaking();
        boolean wasOnGroundBefore = wasOnGround.getOrDefault(player, true);
        boolean wasSneakingBefore = wasSneaking.getOrDefault(player, false);

        wasOnGround.put(player, onGroundNow);
        wasSneaking.put(player, sneakingNow);

        // Jump detection: was on ground, now not, moving up
        if (wasOnGroundBefore && !onGroundNow && player.motionY > 0) {
            tryTeleport(player, true);
        }
        // Sneak detection: just started sneaking while on ground
        else if (onGroundNow && sneakingNow && !wasSneakingBefore) {
            tryTeleport(player, false);
        }
    }

    private void tryTeleport(EntityPlayer player, boolean up) {
        BlockPos start = player.getPosition().down();
        int direction = up ? 1 : -1;

        for (int i = 1; i <= MAX_RANGE; i++) {
            BlockPos check = start.add(0, direction * i, 0);

            // World bounds check
            if (check.getY() < 0 || check.getY() > 255) break;

            if (player.world.getBlockState(check).getBlock() instanceof BlockChorusElevator) {
                // Found elevator - teleport player on top of it
                double targetY = check.getY() + 1.0;
                player.setPositionAndUpdate(player.posX, targetY, player.posZ);
                lastTeleportTime.put(player, System.currentTimeMillis());

                // Play chorus fruit teleport sound
                player.world.playSound(null, player.posX, targetY, player.posZ,
                        SoundEvents.ITEM_CHORUS_FRUIT_TELEPORT, SoundCategory.PLAYERS, 1.0F, 1.0F);
                break;
            }
        }
    }
}

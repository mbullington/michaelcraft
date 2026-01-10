package net.mbullington.michaelcraft.submods.betterdragon;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.submod.Submod;
import net.minecraft.client.gui.GuiWinGame;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldProviderEnd;
import net.minecraft.world.end.DragonFightManager;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Makes the Ender Dragon fight more compelling:
 * - Faster dragon movement
 * - Crystals respawn during fight
 * - Better loot drops
 * - Skip end credits
 * - Battle resets when End is empty
 */
public class BetterDragonSubmod extends Submod {

    // Crystal respawn at 25% health threshold
    private static final float CRYSTAL_RESPAWN_HEALTH_PERCENT = 0.25f;
    private boolean crystalsRespawned = false; // Only respawn once per fight

    // Dragon speed boost (added to motion, not multiplied)
    private static final double SPEED_BOOST = 0.02;

    // Track if dragon fight was in progress when players were in End
    private boolean fightWasActive = false;

    // Track where players entered the End from (validated against stronghold proximity)
    private final Map<UUID, BlockPos> playerEntryPositions = new HashMap<>();

    // Max distance from stronghold to consider entry position valid
    private static final double STRONGHOLD_PROXIMITY = 500.0;


    @Override
    public String getId() {
        return "betterdragon";
    }

    @Override
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        Michaelcraft.LOGGER.info("Better Dragon enabled - dragon fight enhanced!");
    }

    @Override
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandTpStronghold());
        Michaelcraft.LOGGER.info("Registered /tpstronghold command");
    }

    /**
     * On player login, mark them as having seen credits so exit portal works immediately.
     */
    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP) {
            EntityPlayerMP player = (EntityPlayerMP) event.player;
            // Set seenCredits to true via reflection (it's a private field)
            try {
                java.lang.reflect.Field seenCreditsField = EntityPlayerMP.class.getDeclaredField("seenCredits");
                seenCreditsField.setAccessible(true);
                seenCreditsField.setBoolean(player, true);
                Michaelcraft.LOGGER.debug("Set seenCredits=true for {}", player.getName());
            } catch (NoSuchFieldException e) {
                // Try SRG name
                try {
                    java.lang.reflect.Field seenCreditsField = EntityPlayerMP.class.getDeclaredField("field_192036_cb");
                    seenCreditsField.setAccessible(true);
                    seenCreditsField.setBoolean(player, true);
                    Michaelcraft.LOGGER.debug("Set seenCredits=true for {} (SRG)", player.getName());
                } catch (Exception e2) {
                    Michaelcraft.LOGGER.warn("Could not set seenCredits: {}", e2.getMessage());
                }
            } catch (Exception e) {
                Michaelcraft.LOGGER.warn("Could not set seenCredits: {}", e.getMessage());
            }
        }
    }

    /**
     * On End world load, set previouslyKilled=true and generate active portal.
     */
    @SubscribeEvent
    public void onWorldLoad(WorldEvent.Load event) {
        if (event.getWorld().provider.getDimension() != 1) return; // End only
        if (event.getWorld().isRemote) return; // Server only

        WorldServer endWorld = (WorldServer) event.getWorld();
        if (!(endWorld.provider instanceof WorldProviderEnd)) return;

        DragonFightManager fightManager = ((WorldProviderEnd) endWorld.provider).getDragonFightManager();
        if (fightManager == null) return;

        // Set previouslyKilled = true via reflection
        try {
            java.lang.reflect.Field previouslyKilledField = DragonFightManager.class.getDeclaredField("previouslyKilled");
            previouslyKilledField.setAccessible(true);
            previouslyKilledField.setBoolean(fightManager, true);
            Michaelcraft.LOGGER.info("Set previouslyKilled=true for DragonFightManager");
        } catch (NoSuchFieldException e) {
            // Try SRG name
            try {
                java.lang.reflect.Field previouslyKilledField = DragonFightManager.class.getDeclaredField("field_186119_m");
                previouslyKilledField.setAccessible(true);
                previouslyKilledField.setBoolean(fightManager, true);
                Michaelcraft.LOGGER.info("Set previouslyKilled=true for DragonFightManager (SRG)");
            } catch (Exception e2) {
                Michaelcraft.LOGGER.warn("Could not set previouslyKilled: {}", e2.getMessage());
            }
        } catch (Exception e) {
            Michaelcraft.LOGGER.warn("Could not set previouslyKilled: {}", e.getMessage());
        }

        // Generate active exit portal
        try {
            java.lang.reflect.Method generatePortal = DragonFightManager.class.getDeclaredMethod("generatePortal", boolean.class);
            generatePortal.setAccessible(true);
            generatePortal.invoke(fightManager, true);
            Michaelcraft.LOGGER.info("Generated active exit portal");
        } catch (NoSuchMethodException e) {
            // Try SRG name
            try {
                java.lang.reflect.Method generatePortal = DragonFightManager.class.getDeclaredMethod("func_186094_a", boolean.class);
                generatePortal.setAccessible(true);
                generatePortal.invoke(fightManager, true);
                Michaelcraft.LOGGER.info("Generated active exit portal (SRG)");
            } catch (Exception e2) {
                Michaelcraft.LOGGER.warn("Could not generate exit portal: {}", e2.getMessage());
            }
        } catch (Exception e) {
            Michaelcraft.LOGGER.warn("Could not generate exit portal: {}", e.getMessage());
        }
    }

    /**
     * Skip the end credits/poem screen by closing it immediately.
     * We set the GUI to null instead of canceling so the teleportation still happens.
     */
    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void onGuiOpen(GuiOpenEvent event) {
        if (event.getGui() instanceof GuiWinGame) {
            // Don't cancel - just replace with null to close immediately
            // This allows the teleportation to complete while skipping credits
            event.setGui(null);
            Michaelcraft.LOGGER.debug("Skipped end credits");
        }
    }

    /**
     * Make the dragon faster by boosting motion in its current direction.
     */
    @SubscribeEvent
    public void onLivingUpdate(LivingEvent.LivingUpdateEvent event) {
        if (event.getEntity() instanceof EntityDragon) {
            EntityDragon dragon = (EntityDragon) event.getEntity();
            // Add a small boost in the direction of current motion
            double speed = Math.sqrt(dragon.motionX * dragon.motionX + dragon.motionZ * dragon.motionZ);
            if (speed > 0.01) {
                dragon.motionX += (dragon.motionX / speed) * SPEED_BOOST;
                dragon.motionZ += (dragon.motionZ / speed) * SPEED_BOOST;
            }
        }
    }

    /**
     * Track dragon health and respawn ALL crystals when dragon hits 25% health.
     * Also track if fight is active for reset logic.
     */
    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (event.world.provider.getDimension() != 1) return; // End dimension only
        if (event.world.isRemote) return; // Server only

        World world = event.world;

        // Check if dragon fight is active
        List<EntityDragon> dragons = world.getEntities(EntityDragon.class, e -> e.isEntityAlive());
        boolean dragonAlive = !dragons.isEmpty();

        // Track fight state for reset logic
        if (dragonAlive) {
            fightWasActive = true;

            // Check if dragon hit 25% health - respawn all crystals once
            EntityDragon dragon = dragons.get(0);
            float healthPercent = dragon.getHealth() / dragon.getMaxHealth();

            if (!crystalsRespawned && healthPercent <= CRYSTAL_RESPAWN_HEALTH_PERCENT) {
                crystalsRespawned = true;

                // Use DragonFightManager to reset spike crystals (same as dragon respawn)
                if (world instanceof WorldServer) {
                    WorldServer worldServer = (WorldServer) world;
                    if (worldServer.provider instanceof WorldProviderEnd) {
                        DragonFightManager fightManager = ((WorldProviderEnd) worldServer.provider).getDragonFightManager();
                        if (fightManager != null) {
                            fightManager.resetSpikeCrystals();
                        }
                    }
                }

                // Restore dragon to 66% health
                float newHealth = dragon.getMaxHealth() * 0.66f;
                dragon.setHealth(newHealth);

                // Announce phase change
                for (EntityPlayer player : world.getEntities(EntityPlayer.class, e -> true)) {
                    player.sendMessage(new TextComponentString("\u00a75[Dragon] \u00a7dThe crystals have been restored!"));
                }
                Michaelcraft.LOGGER.info("Dragon at 25% health - respawned all crystals!");
            }
        } else {
            // Dragon dead - reset for next fight
            crystalsRespawned = false;
        }
    }


    /**
     * Add custom loot drops when dragon dies.
     */
    @SubscribeEvent
    public void onLivingDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof EntityDragon)) return;

        World world = event.getEntity().world;
        BlockPos pos = event.getEntity().getPosition();
        Random rand = world.rand;

        // Dragon's Breath (4-8 bottles)
        int breathCount = 4 + rand.nextInt(5);
        event.getDrops().add(new EntityItem(world, pos.getX(), pos.getY(), pos.getZ(),
                new ItemStack(Items.DRAGON_BREATH, breathCount)));

        // Ender Pearls (8-16)
        int pearlCount = 8 + rand.nextInt(9);
        event.getDrops().add(new EntityItem(world, pos.getX(), pos.getY(), pos.getZ(),
                new ItemStack(Items.ENDER_PEARL, pearlCount)));

        // Nether Star (1)
        event.getDrops().add(new EntityItem(world, pos.getX(), pos.getY(), pos.getZ(),
                new ItemStack(Items.NETHER_STAR, 1)));

        // Experience Bottles (16-32)
        int expCount = 16 + rand.nextInt(17);
        event.getDrops().add(new EntityItem(world, pos.getX(), pos.getY(), pos.getZ(),
                new ItemStack(Items.EXPERIENCE_BOTTLE, expCount)));

        Michaelcraft.LOGGER.debug("Added dragon loot drops");
    }

    /**
     * Handle dragon death - spawn exit portal immediately.
     */
    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof EntityDragon)) return;
        if (event.getEntity().world.isRemote) return;

        // The vanilla DragonFightManager handles portal spawning
        // We just log here - portal spawns automatically
        Michaelcraft.LOGGER.info("Dragon defeated!");
    }

    /**
     * Track player position when they enter the End.
     */
    @SubscribeEvent
    public void onPlayerEnterEnd(PlayerEvent.PlayerChangedDimensionEvent event) {
        // Check if player ENTERED the End from Overworld
        if (event.fromDim == 0 && event.toDim == 1) {
            EntityPlayer player = event.player;
            playerEntryPositions.put(player.getUniqueID(), player.getPosition());
            Michaelcraft.LOGGER.info("Stored entry position for {}: {}", player.getName(), player.getPosition());

        }
    }

    /**
     * Return players to their stronghold entry point when leaving the End.
     * Try both PlayerChangedDimensionEvent and PlayerRespawnEvent since the End
     * exit portal may trigger respawn instead of dimension change.
     */
    @SubscribeEvent
    public void onPlayerLeaveEnd(PlayerEvent.PlayerChangedDimensionEvent event) {
        // Check if player LEFT the End to Overworld (fromDim == 1, toDim == 0)
        if (event.fromDim == 1 && event.toDim == 0) {
            Michaelcraft.LOGGER.info("PlayerChangedDimensionEvent: {} from End to Overworld", event.player.getName());
            teleportToStronghold(event.player);
        }
    }

    /**
     * End exit portal triggers a respawn event, not dimension change.
     */
    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        EntityPlayer player = event.player;
        Michaelcraft.LOGGER.info("PlayerRespawnEvent: {} in dim {}, isEndConquered={}",
            player.getName(), player.dimension, event.isEndConquered());

        // isEndConquered is true when player uses the End exit portal (after killing dragon)
        if (event.isEndConquered()) {
            teleportToStronghold(player);
        }
    }

    /**
     * Teleport player back to stronghold. Use saved entry position if it's within
     * 500 blocks of the nearest stronghold, otherwise fall back to stronghold center.
     */
    private void teleportToStronghold(EntityPlayer player) {
        WorldServer world = FMLCommonHandler.instance().getMinecraftServerInstance().getWorld(0); // Overworld
        if (world == null) return;

        BlockPos entryPos = playerEntryPositions.remove(player.getUniqueID());
        BlockPos strongholdPos = world.getChunkProvider().getNearestStructurePos(
            world, "Stronghold", player.getPosition(), false);

        Michaelcraft.LOGGER.info("Entry pos: {}, Stronghold pos: {}", entryPos, strongholdPos);

        // Determine target position
        BlockPos targetPos = null;
        if (entryPos != null && strongholdPos != null) {
            double distToStronghold = Math.sqrt(entryPos.distanceSq(strongholdPos));
            if (distToStronghold <= STRONGHOLD_PROXIMITY) {
                // Entry position is near stronghold - use it with small offset to land in portal room
                targetPos = entryPos;
                Michaelcraft.LOGGER.info("Using entry position ({}m from stronghold)", (int) distToStronghold);
            }
        }

        if (targetPos == null && strongholdPos != null) {
            // Fall back to stronghold center
            targetPos = strongholdPos;
            Michaelcraft.LOGGER.info("Using stronghold center position");
        }

        if (targetPos == null) return;

        final BlockPos finalTarget = targetPos;
        // Delay teleport by 1 tick to run after vanilla teleport completes
        FMLCommonHandler.instance().getMinecraftServerInstance()
            .addScheduledTask(() -> {
                // Find safe spawn location - offset +5 in X and Z to land in portal room area
                BlockPos offsetPos = finalTarget.add(5, 0, 5);
                BlockPos safePos = findSafeSpot(world, offsetPos);
                player.setPositionAndUpdate(safePos.getX() + 0.5, safePos.getY(), safePos.getZ() + 0.5);
                Michaelcraft.LOGGER.info("Returned {} to {}", player.getName(), safePos);
            });
    }

    /**
     * Find a safe spot to spawn the player - search for air blocks with solid ground.
     */
    private BlockPos findSafeSpot(World world, BlockPos center) {
        // Search in a small area around center
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                for (int y = center.getY() + 10; y > center.getY() - 20; y--) {
                    BlockPos pos = new BlockPos(center.getX() + dx, y, center.getZ() + dz);
                    // Check: solid block below, air at feet and head
                    if (world.getBlockState(pos.down()).isSideSolid(world, pos.down(), net.minecraft.util.EnumFacing.UP) &&
                        world.isAirBlock(pos) &&
                        world.isAirBlock(pos.up())) {
                        return pos;
                    }
                }
            }
        }
        // Fallback: just use top solid block
        return world.getTopSolidOrLiquidBlock(center).up();
    }

    /**
     * Reset dragon battle when all players leave the End, but only if fight was in progress.
     */
    @SubscribeEvent
    public void onEndEmptyCheck(PlayerEvent.PlayerChangedDimensionEvent event) {
        // Check if player LEFT the End (fromDim == 1)
        if (event.fromDim != 1) return;

        // Check if End is now empty
        WorldServer endWorld = FMLCommonHandler.instance().getMinecraftServerInstance()
                .getWorld(1);

        if (endWorld == null) return;

        List<EntityPlayer> playersInEnd = endWorld.getEntities(EntityPlayer.class, e -> true);
        if (!playersInEnd.isEmpty()) return; // Still players in End

        // Only reset if fight was actually in progress
        if (!fightWasActive) {
            Michaelcraft.LOGGER.debug("End empty but fight was not active, not resetting");
            return;
        }

        // End is empty and fight was active - reset the dragon fight
        if (endWorld.provider instanceof WorldProviderEnd) {
            DragonFightManager fightManager = ((WorldProviderEnd) endWorld.provider).getDragonFightManager();
            if (fightManager != null) {
                // Respawn the dragon
                fightManager.respawnDragon();
                fightWasActive = false; // Reset tracking
                Michaelcraft.LOGGER.info("End dimension empty - dragon battle reset!");

                // Broadcast message to all players
                for (EntityPlayer player : FMLCommonHandler.instance().getMinecraftServerInstance().getPlayerList().getPlayers()) {
                    player.sendMessage(new TextComponentString("\u00a75[End] \u00a7dThe dragon has returned to its lair..."));
                }
            }
        }
    }

}

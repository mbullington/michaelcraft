package net.mbullington.michaelcraft.submods.betterdragon;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.List;

public class CommandTpStronghold extends CommandBase {

    @Override
    public String getName() {
        return "tpstronghold";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/tpstronghold [player]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2; // OP level
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player;

        if (args.length == 0) {
            // Teleport sender
            if (sender instanceof EntityPlayerMP) {
                player = (EntityPlayerMP) sender;
            } else {
                throw new WrongUsageException("Must specify a player when running from console");
            }
        } else {
            // Teleport specified player
            player = getPlayer(server, sender, args[0]);
        }

        // Get overworld
        WorldServer overworld = server.getWorld(0);
        if (overworld == null) {
            throw new CommandException("Could not access overworld");
        }

        // Find nearest stronghold
        BlockPos strongholdPos = overworld.getChunkProvider().getNearestStructurePos(
            overworld, "Stronghold", player.getPosition(), false);

        if (strongholdPos == null) {
            throw new CommandException("No stronghold found");
        }

        // Find safe Y level
        int safeY = overworld.getTopSolidOrLiquidBlock(strongholdPos).getY();

        // Teleport player to overworld if not already there
        if (player.dimension != 0) {
            server.getPlayerList().changePlayerDimension(player, 0);
        }

        // Teleport to stronghold
        player.setPositionAndUpdate(strongholdPos.getX() + 0.5, safeY + 1, strongholdPos.getZ() + 0.5);
        sender.sendMessage(new TextComponentString("Teleported " + player.getName() +
            " to stronghold at " + strongholdPos.getX() + ", " + (safeY + 1) + ", " + strongholdPos.getZ()));
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos targetPos) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames());
        }
        return Collections.emptyList();
    }
}

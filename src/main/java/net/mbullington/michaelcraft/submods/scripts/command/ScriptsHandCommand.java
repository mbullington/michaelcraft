package net.mbullington.michaelcraft.submods.scripts.command;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.util.text.event.HoverEvent;

/**
 * Command to show the item ID of the item in the player's hand.
 * Usage: /scripts hand
 * Usage: /scripts copy <text> - copies text to clipboard
 * 
 * Shows the item ID in the format used by the scripts API.
 * Click on item IDs to copy them to clipboard.
 */
public class ScriptsHandCommand extends CommandBase {

    @Override
    public String getName() {
        return "scripts";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/scripts hand - Shows the item ID of the item in your hand";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0; // Anyone can use this command
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length == 0) {
            sender.sendMessage(new TextComponentString(TextFormatting.YELLOW + "Usage: /scripts hand"));
            return;
        }

        String subcommand = args[0].toLowerCase();

        if (subcommand.equals("copy") && args.length > 1) {
            // Copy remaining args to clipboard
            StringBuilder sb = new StringBuilder();
            for (int i = 1; i < args.length; i++) {
                if (i > 1) sb.append(" ");
                sb.append(args[i]);
            }
            String textToCopy = sb.toString();
            
            try {
                GuiScreen.setClipboardString(textToCopy);
                sender.sendMessage(new TextComponentString(TextFormatting.GREEN + "Copied to clipboard: " + TextFormatting.GOLD + textToCopy));
            } catch (Exception e) {
                sender.sendMessage(new TextComponentString(TextFormatting.RED + "Failed to copy to clipboard"));
            }
            return;
        }

        if (!subcommand.equals("hand")) {
            sender.sendMessage(new TextComponentString(TextFormatting.YELLOW + "Usage: /scripts hand"));
            return;
        }

        if (!(sender instanceof EntityPlayer)) {
            throw new CommandException("This command can only be used by players");
        }

        EntityPlayer player = (EntityPlayer) sender;
        ItemStack heldItem = player.getHeldItemMainhand();

        if (heldItem.isEmpty()) {
            sender.sendMessage(new TextComponentString(TextFormatting.RED + "You are not holding any item"));
            return;
        }

        // Get the item's registry name
        String registryName = heldItem.getItem().getRegistryName().toString();
        int metadata = heldItem.getMetadata();
        
        // Build the item ID string
        String itemId;
        if (metadata > 0) {
            itemId = registryName + ":" + metadata;
        } else {
            itemId = registryName;
        }

        // Send header
        sender.sendMessage(new TextComponentString(TextFormatting.GREEN + "=== Item in Hand ==="));

        // Item ID (clickable to copy to clipboard)
        ITextComponent itemIdComponent = new TextComponentString(TextFormatting.AQUA + "Item ID: ");
        ITextComponent idValue = new TextComponentString(TextFormatting.GOLD + itemId);
        idValue.setStyle(new Style()
            .setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/scripts copy " + itemId))
            .setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, 
                new TextComponentString("Click to copy to clipboard")))
            .setUnderlined(true));
        itemIdComponent.appendSibling(idValue);
        sender.sendMessage(itemIdComponent);

        // Display name
        String displayName = heldItem.getDisplayName();
        sender.sendMessage(new TextComponentString(TextFormatting.AQUA + "Display Name: " + TextFormatting.WHITE + displayName));

        // Stack size
        sender.sendMessage(new TextComponentString(TextFormatting.AQUA + "Stack Size: " + TextFormatting.WHITE + heldItem.getCount()));

        // Metadata (if non-zero)
        if (metadata > 0) {
            sender.sendMessage(new TextComponentString(TextFormatting.AQUA + "Metadata: " + TextFormatting.WHITE + metadata));
        }

        // NBT data (if present)
        NBTTagCompound nbt = heldItem.getTagCompound();
        if (nbt != null && !nbt.isEmpty()) {
            sender.sendMessage(new TextComponentString(TextFormatting.AQUA + "NBT: " + TextFormatting.GRAY + nbt.toString()));
        }

        // Show ore dictionary entries
        int[] oreIds = net.minecraftforge.oredict.OreDictionary.getOreIDs(heldItem);
        if (oreIds.length > 0) {
            StringBuilder oreNames = new StringBuilder();
            for (int i = 0; i < oreIds.length; i++) {
                if (i > 0) oreNames.append(", ");
                String oreName = net.minecraftforge.oredict.OreDictionary.getOreName(oreIds[i]);
                oreNames.append("ore:").append(oreName);
            }
            
            ITextComponent oreComponent = new TextComponentString(TextFormatting.AQUA + "Ore Dict: ");
            ITextComponent oreValue = new TextComponentString(TextFormatting.YELLOW + oreNames.toString());
            if (oreIds.length == 1) {
                String firstOre = "ore:" + net.minecraftforge.oredict.OreDictionary.getOreName(oreIds[0]);
                oreValue.setStyle(new Style()
                    .setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/scripts copy " + firstOre))
                    .setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, 
                        new TextComponentString("Click to copy to clipboard"))));
            }
            oreComponent.appendSibling(oreValue);
            sender.sendMessage(oreComponent);
        }

        // Example usage
        sender.sendMessage(new TextComponentString(TextFormatting.GRAY + "---"));
        sender.sendMessage(new TextComponentString(TextFormatting.GRAY + "Example: " + TextFormatting.DARK_GRAY + "recipe.removeAll(\"" + itemId + "\");"));
    }
}

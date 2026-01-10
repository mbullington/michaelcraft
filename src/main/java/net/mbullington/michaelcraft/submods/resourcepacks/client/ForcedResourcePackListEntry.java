package net.mbullington.michaelcraft.submods.resourcepacks.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreenResourcePacks;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.ResourcePackListEntry;
import net.minecraft.client.resources.data.PackMetadataSection;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nullable;
import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * A ResourcePackListEntry for forced packs that cannot be disabled.
 * Shows a custom label and prevents movement in the GUI.
 */
@SideOnly(Side.CLIENT)
public class ForcedResourcePackListEntry extends ResourcePackListEntry {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final String FORCED_LABEL = TextFormatting.LIGHT_PURPLE + " - forced";

    private final IResourcePack resourcePack;
    private final PackMetadataSection metadataSection;
    private final ResourceLocation iconLocation;

    public ForcedResourcePackListEntry(GuiScreenResourcePacks gui, IResourcePack pack) {
        super(gui);
        this.resourcePack = pack;
        this.metadataSection = loadMetadata(pack);
        this.iconLocation = loadIcon(pack);
    }

    @Nullable
    private static PackMetadataSection loadMetadata(IResourcePack pack) {
        try {
            return pack.getPackMetadata(Minecraft.getMinecraft().getResourcePackRepository().rprMetadataSerializer, "pack");
        } catch (Exception e) {
            LOGGER.warn("Failed to load metadata for pack: {}", pack.getPackName(), e);
            return null;
        }
    }

    @Nullable
    private ResourceLocation loadIcon(IResourcePack pack) {
        try {
            BufferedImage image = pack.getPackImage();
            if (image != null) {
                DynamicTexture texture = new DynamicTexture(image);
                return Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation(
                        "texturepackicon_" + pack.getPackName(), texture);
            }
        } catch (Exception e) {
            LOGGER.debug("No icon for pack: {}", pack.getPackName());
        }
        return null;
    }

    @Override
    protected int getResourcePackFormat() {
        return metadataSection != null ? metadataSection.getPackFormat() : 3;
    }

    @Override
    protected String getResourcePackDescription() {
        String desc = metadataSection != null ? metadataSection.getPackDescription().getFormattedText() : "";
        return desc + FORCED_LABEL;
    }

    @Override
    protected String getResourcePackName() {
        return resourcePack.getPackName();
    }

    @Override
    protected void bindResourcePackIcon() {
        if (iconLocation != null) {
            Minecraft.getMinecraft().getTextureManager().bindTexture(iconLocation);
        } else {
            // Use the unknown pack texture from ResourcePackRepository
            ResourceLocation unknownPack = new ResourceLocation("textures/misc/unknown_pack.png");
            Minecraft.getMinecraft().getTextureManager().bindTexture(unknownPack);
        }
    }

    /**
     * Cannot move to the right (cannot disable).
     */
    @Override
    protected boolean canMoveRight() {
        return false;
    }

    /**
     * Cannot move to the left (already forced).
     */
    @Override
    protected boolean canMoveLeft() {
        return false;
    }

    /**
     * Can still reorder within enabled packs.
     */
    @Override
    protected boolean canMoveUp() {
        return true;
    }

    /**
     * Can still reorder within enabled packs.
     */
    @Override
    protected boolean canMoveDown() {
        return true;
    }

    /**
     * Show hover overlay for visual feedback.
     */
    @Override
    protected boolean showHoverOverlay() {
        return true;
    }

    /**
     * Get the underlying resource pack.
     */
    public IResourcePack getResourcePack() {
        return resourcePack;
    }

}

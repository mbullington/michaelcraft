package net.mbullington.michaelcraft.mixin.client;

import net.mbullington.michaelcraft.submods.resourcepacks.client.ForcedResourcePackListEntry;
import net.mbullington.michaelcraft.submods.resourcepacks.client.ResourcePacksManager;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenResourcePacks;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.ResourcePackListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Mixin to inject forced resource packs into the GUI.
 * Forced packs appear in the selected list and cannot be disabled.
 */
@Mixin(GuiScreenResourcePacks.class)
public abstract class MixinGuiScreenResourcePacks extends GuiScreen {

    @Shadow
    private List<ResourcePackListEntry> selectedResourcePacks;

    /**
     * After initGui() populates the pack lists, inject our forced packs at the beginning
     * of the selected list.
     */
    @Inject(method = "initGui", at = @At("TAIL"))
    private void michaelcraft$injectForcedPacks(CallbackInfo ci) {
        ResourcePacksManager manager = ResourcePacksManager.getInstance();
        if (!manager.isInitialized() || !manager.getPackLoader().hasPacks()) {
            return;
        }

        // Insert forced packs at the beginning of the selected list
        List<IResourcePack> forcedPacks = manager.getPackLoader().getLoadedPacks();
        int insertIndex = 0;

        for (IResourcePack pack : forcedPacks) {
            // Check if this pack is already in the list (avoid duplicates)
            boolean alreadyPresent = false;
            for (ResourcePackListEntry entry : selectedResourcePacks) {
                if (entry instanceof ForcedResourcePackListEntry) {
                    ForcedResourcePackListEntry forcedEntry = (ForcedResourcePackListEntry) entry;
                    if (forcedEntry.getResourcePack().getPackName().equals(pack.getPackName())) {
                        alreadyPresent = true;
                        break;
                    }
                }
            }

            if (!alreadyPresent) {
                ForcedResourcePackListEntry entry = new ForcedResourcePackListEntry(
                        (GuiScreenResourcePacks) (Object) this, pack);
                selectedResourcePacks.add(insertIndex, entry);
                insertIndex++;
            }
        }
    }

}

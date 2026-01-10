package net.mbullington.michaelcraft.mixin.client;

import net.minecraft.client.gui.GuiOverlayDebug;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Iterator;
import java.util.List;

/**
 * Mixin to remove position-revealing information from the F3 debug screen.
 * This prevents players from using F3 to determine their exact coordinates
 * in adventure/exploration scenarios.
 */
@Mixin(GuiOverlayDebug.class)
public class MixinGuiOverlayDebug {

    @Inject(method = "call", at = @At("RETURN"))
    private void michaelcraft$removePositionInfo(CallbackInfoReturnable<List<String>> cir) {
        List<String> debugInfo = cir.getReturnValue();

        Iterator<String> iterator = debugInfo.iterator();
        while (iterator.hasNext()) {
            String line = iterator.next();
            // Remove position-revealing information
            if (line.startsWith("XYZ:") ||
                line.startsWith("Block:") ||
                line.startsWith("Chunk:") ||
                line.startsWith("Facing:") ||
                line.startsWith("Looking at:")) {
                iterator.remove();
            }
        }
    }
}

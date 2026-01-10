package net.mbullington.michaelcraft.submods.postprocessing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiOptions;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Event handler that injects the "Post-processing..." button into Minecraft's Options menu.
 *
 * Uses Forge's GUI events rather than mixins to avoid conflicts with other mods
 * that may replace the Graphics settings screen.
 */
@SideOnly(Side.CLIENT)
public class PostProcessingSettingsHandler {

    // Use a high ID to avoid conflicts with vanilla buttons
    private static final int BUTTON_ID = 9001;

    @SubscribeEvent
    public void onGuiInit(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!(event.getGui() instanceof GuiOptions)) {
            return;
        }

        GuiOptions optionsScreen = (GuiOptions) event.getGui();

        // Find the "Done" button to position our button above it
        GuiButton doneButton = null;
        for (GuiButton button : event.getButtonList()) {
            if (button.id == 200) { // 200 is the vanilla "Done" button ID
                doneButton = button;
                break;
            }
        }

        int buttonX;
        int buttonY;
        int buttonWidth;
        int buttonHeight = 20;

        if (doneButton != null) {
            // Match Done button's position and width
            buttonX = doneButton.x;
            buttonY = doneButton.y - 24;
            buttonWidth = doneButton.width;
        } else {
            // Fallback positioning
            buttonX = optionsScreen.width / 2 - 100;
            buttonY = optionsScreen.height - 55;
            buttonWidth = 200;
        }

        GuiButton postProcessButton = new GuiButton(
                BUTTON_ID,
                buttonX,
                buttonY,
                buttonWidth,
                buttonHeight,
                "Post-processing..."
        );

        event.getButtonList().add(postProcessButton);
    }

    @SubscribeEvent
    public void onGuiAction(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (!(event.getGui() instanceof GuiOptions)) {
            return;
        }

        if (event.getButton().id == BUTTON_ID) {
            // Open our settings screen
            Minecraft.getMinecraft().displayGuiScreen(
                    new GuiPostProcessingSettings(event.getGui())
            );
            // Cancel the event so vanilla doesn't try to handle this button
            event.setCanceled(true);
        }
    }
}

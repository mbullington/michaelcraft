package net.mbullington.michaelcraft.submods.postprocessing.client;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.client.postprocess.PostProcessPipeline;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.io.IOException;

/**
 * Settings screen for post-processing effects.
 */
@SideOnly(Side.CLIENT)
public class GuiPostProcessingSettings extends GuiScreen {

    private final GuiScreen parent;
    private final PostProcessPipeline pipeline;

    // Button IDs
    private static final int BTN_BLOOM = 0;
    private static final int BTN_TONEMAPPING = 1;
    private static final int BTN_SSAO = 2;
    private static final int BTN_EDGE_HIGHLIGHT = 3;
    private static final int BTN_CMAA = 4;
    private static final int BTN_AUTO_EXPOSURE = 5;
    private static final int BTN_SUN_SHAFTS = 6;
    private static final int BTN_DEBUG_VIEW = 7;
    private static final int BTN_RELOAD_SHADERS = 8;
    private static final int BTN_DONE = 100;

    // Button references for updating text
    private GuiButton btnBloom;
    private GuiButton btnTonemapping;
    private GuiButton btnSSAO;
    private GuiButton btnEdgeHighlight;
    private GuiButton btnCMAA;
    private GuiButton btnAutoExposure;
    private GuiButton btnSunShafts;
    private GuiButton btnDebugView;
    private GuiButton btnReloadShaders;

    // Text field for dev shader path
    private GuiTextField shaderPathField;

    public GuiPostProcessingSettings(GuiScreen parent) {
        this.parent = parent;
        this.pipeline = PostProcessPipeline.getInstance();
    }

    @Override
    public void initGui() {
        int centerX = this.width / 2;
        int buttonWidth = 150;
        int buttonHeight = 20;
        int spacing = 24;

        int startY = 50;

        // Row 1: Bloom, Tonemapping
        btnBloom = new GuiButton(BTN_BLOOM, centerX - buttonWidth - 5, startY, buttonWidth, buttonHeight, getBloomText());
        btnTonemapping = new GuiButton(BTN_TONEMAPPING, centerX + 5, startY, buttonWidth, buttonHeight, getTonemappingText());

        // Row 2: SSAO, Edge Highlight
        btnSSAO = new GuiButton(BTN_SSAO, centerX - buttonWidth - 5, startY + spacing, buttonWidth, buttonHeight, getSSAOText());
        btnEdgeHighlight = new GuiButton(BTN_EDGE_HIGHLIGHT, centerX + 5, startY + spacing, buttonWidth, buttonHeight, getEdgeHighlightText());

        // Row 3: CMAA, Auto Exposure
        btnCMAA = new GuiButton(BTN_CMAA, centerX - buttonWidth - 5, startY + spacing * 2, buttonWidth, buttonHeight, getCMAAText());
        btnAutoExposure = new GuiButton(BTN_AUTO_EXPOSURE, centerX + 5, startY + spacing * 2, buttonWidth, buttonHeight, getAutoExposureText());

        // Row 4: Sun Shafts, Debug View
        btnSunShafts = new GuiButton(BTN_SUN_SHAFTS, centerX - buttonWidth - 5, startY + spacing * 3, buttonWidth, buttonHeight, getSunShaftsText());
        btnDebugView = new GuiButton(BTN_DEBUG_VIEW, centerX + 5, startY + spacing * 3, buttonWidth, buttonHeight, getDebugViewText());

        this.buttonList.add(btnBloom);
        this.buttonList.add(btnTonemapping);
        this.buttonList.add(btnSSAO);
        this.buttonList.add(btnEdgeHighlight);
        this.buttonList.add(btnCMAA);
        this.buttonList.add(btnAutoExposure);
        this.buttonList.add(btnSunShafts);
        this.buttonList.add(btnDebugView);

        // Dev shader path section (below toggle buttons)
        int devSectionY = startY + spacing * 6;
        int fieldWidth = 300;

        // Text field for shader path
        shaderPathField = new GuiTextField(7, this.fontRenderer, centerX - fieldWidth / 2, devSectionY, fieldWidth, buttonHeight);
        shaderPathField.setMaxStringLength(500);
        String currentPath = pipeline.getDevShaderPath();
        shaderPathField.setText(currentPath != null ? currentPath : "");

        // Reload Shaders button
        btnReloadShaders = new GuiButton(BTN_RELOAD_SHADERS, centerX - 75, devSectionY + spacing, 150, buttonHeight, "Reload Shaders");
        this.buttonList.add(btnReloadShaders);

        // Done button at bottom
        GuiButton btnDone = new GuiButton(BTN_DONE, centerX - 100, this.height - 30, 200, buttonHeight, "Done");
        this.buttonList.add(btnDone);
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        switch (button.id) {
            case BTN_BLOOM:
                pipeline.setEnableBloom(!pipeline.isBloomEnabled());
                btnBloom.displayString = getBloomText();
                break;
            case BTN_TONEMAPPING:
                pipeline.setEnableTonemapping(!pipeline.isTonemappingEnabled());
                btnTonemapping.displayString = getTonemappingText();
                break;
            case BTN_SSAO:
                pipeline.setEnableSSAO(!pipeline.isSSAOEnabled());
                btnSSAO.displayString = getSSAOText();
                break;
            case BTN_EDGE_HIGHLIGHT:
                pipeline.setEnableEdgeHighlight(!pipeline.isEdgeHighlightEnabled());
                btnEdgeHighlight.displayString = getEdgeHighlightText();
                break;
            case BTN_CMAA:
                pipeline.setEnableCMAA(!pipeline.isCMAAEnabled());
                btnCMAA.displayString = getCMAAText();
                break;
            case BTN_AUTO_EXPOSURE:
                pipeline.setEnableAutoExposure(!pipeline.isAutoExposureEnabled());
                btnAutoExposure.displayString = getAutoExposureText();
                break;
            case BTN_SUN_SHAFTS:
                pipeline.setEnableSunShafts(!pipeline.isSunShaftsEnabled());
                btnSunShafts.displayString = getSunShaftsText();
                break;
            case BTN_DEBUG_VIEW:
                pipeline.cycleDebugView();
                btnDebugView.displayString = getDebugViewText();
                break;
            case BTN_RELOAD_SHADERS:
                // Set the path first, then reload
                pipeline.setDevShaderPath(shaderPathField.getText());
                boolean success = pipeline.reloadShaders();
                if (success) {
                    Michaelcraft.LOGGER.info("Shaders reloaded successfully");
                } else {
                    Michaelcraft.LOGGER.error("Failed to reload some shaders - check log for details");
                }
                break;
            case BTN_DONE:
                this.mc.displayGuiScreen(this.parent);
                break;
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        // Pass key events to text field first
        if (shaderPathField.textboxKeyTyped(typedChar, keyCode)) {
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        shaderPathField.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        shaderPathField.updateCursorCounter();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        this.drawCenteredString(this.fontRenderer, "Post-processing Settings", this.width / 2, 20, 0xFFFFFF);

        // Draw label for shader path field
        int labelY = shaderPathField.y - 12;
        this.drawString(this.fontRenderer, "Dev Shader Path (for hot-reload):", shaderPathField.x, labelY, 0xAAAAAA);

        // Draw the text field
        shaderPathField.drawTextBox();

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    // Helper methods to get button text
    private String getBloomText() {
        return "Bloom: " + (pipeline.isBloomEnabled() ? "ON" : "OFF");
    }

    private String getTonemappingText() {
        return "Tonemapping: " + (pipeline.isTonemappingEnabled() ? "ON" : "OFF");
    }

    private String getSSAOText() {
        return "SSAO: " + (pipeline.isSSAOEnabled() ? "ON" : "OFF");
    }

    private String getEdgeHighlightText() {
        return "Edge Highlight: " + (pipeline.isEdgeHighlightEnabled() ? "ON" : "OFF");
    }

    private String getCMAAText() {
        return "Anti-Aliasing: " + (pipeline.isCMAAEnabled() ? "ON" : "OFF");
    }

    private String getAutoExposureText() {
        return "Auto Exposure: " + (pipeline.isAutoExposureEnabled() ? "ON" : "OFF");
    }

    private String getSunShaftsText() {
        return "Sun Shafts: " + (pipeline.isSunShaftsEnabled() ? "ON" : "OFF");
    }

    private String getDebugViewText() {
        String[] modes = {"Off", "Depth", "Normals", "SSAO"};
        return "Debug View: " + modes[pipeline.getDebugView()];
    }
}

package net.mbullington.michaelcraft.mixin.client;

import net.mbullington.michaelcraft.client.postprocess.PostProcessPipeline;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to capture the celestial modelview matrix for sun position calculation.
 *
 * This hooks into RenderGlobal.renderSky() right AFTER the celestial rotations are applied
 * (lines 1395-1396 in MC 1.12.2):
 *   GlStateManager.rotate(-90.0F, 0.0F, 1.0F, 0.0F);
 *   GlStateManager.rotate(this.world.getCelestialAngle(partialTicks) * 360.0F, 1.0F, 0.0F, 0.0F);
 *
 * At this moment, the GL modelview matrix contains camera transform + celestial rotation.
 * Multiplying (0, 100, 0, 0) by this matrix gives the sun position in view/eye space,
 * which is how ShadersMod, OptiFine, and Iris calculate sunPosition uniform.
 */
@Mixin(RenderGlobal.class)
public class MixinRenderGlobal {

    /**
     * Capture the celestial matrix right before the sun texture is bound.
     * The injection point is the first bindTexture call in renderSky(), which binds SUN_TEXTURES.
     * This is right after the celestial rotations have been applied.
     */
    @Inject(method = "renderSky(FI)V",
            at = @At(value = "INVOKE",
                     target = "Lnet/minecraft/client/renderer/texture/TextureManager;bindTexture(Lnet/minecraft/util/ResourceLocation;)V",
                     ordinal = 0))
    private void michaelcraft$captureCelestialMatrix(float partialTicks, int pass, CallbackInfo ci) {
        PostProcessPipeline.getInstance().captureCelestialMatrix();
    }
}

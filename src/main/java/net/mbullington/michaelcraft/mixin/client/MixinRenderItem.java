package net.mbullington.michaelcraft.mixin.client;

import net.mbullington.michaelcraft.submods.adventure.util.CompassNBTHelper;
import net.mbullington.michaelcraft.submods.misc.MiscSubmod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to customize the enchantment glint animation speed for specific items.
 * The debug sword glints 3x faster than normal.
 * Also adds glint effect for magnetized compasses.
 */
@Mixin(RenderItem.class)
public abstract class MixinRenderItem {

    @Shadow
    protected abstract void renderEffect(IBakedModel model);

    // Track if we're currently rendering a fast-glint item
    @Unique
    private static final ThreadLocal<Boolean> michaelcraft$renderingFastGlint = ThreadLocal.withInitial(() -> false);
    @Unique
    private static final ThreadLocal<ItemStack> michaelcraft$currentStack = ThreadLocal.withInitial(() -> ItemStack.EMPTY);

    /**
     * Capture the current item stack being rendered (GUI).
     */
    @Inject(method = "renderItemModelIntoGUI", at = @At("HEAD"))
    private void michaelcraft$captureStack(ItemStack stack, int x, int y, IBakedModel bakedmodel, CallbackInfo ci) {
        michaelcraft$currentStack.set(stack);
        if (!stack.isEmpty() && stack.getItem() == MiscSubmod.DEBUG_SWORD) {
            michaelcraft$renderingFastGlint.set(true);
        }
    }

    /**
     * Clear stack reference after GUI rendering.
     */
    @Inject(method = "renderItemModelIntoGUI", at = @At("RETURN"))
    private void michaelcraft$clearStack(ItemStack stack, int x, int y, IBakedModel bakedmodel, CallbackInfo ci) {
        michaelcraft$currentStack.set(ItemStack.EMPTY);
        michaelcraft$renderingFastGlint.set(false);
    }

    /**
     * Capture stack for 3D rendering (in-world, in-hand).
     */
    @Inject(method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/IBakedModel;)V",
            at = @At("HEAD"))
    private void michaelcraft$captureStack3D(ItemStack stack, IBakedModel model, CallbackInfo ci) {
        michaelcraft$currentStack.set(stack);
        if (!stack.isEmpty() && stack.getItem() == MiscSubmod.DEBUG_SWORD) {
            michaelcraft$renderingFastGlint.set(true);
        }
    }

    /**
     * Clear stack after 3D rendering.
     */
    @Inject(method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/IBakedModel;)V",
            at = @At("RETURN"))
    private void michaelcraft$clearStack3D(ItemStack stack, IBakedModel model, CallbackInfo ci) {
        michaelcraft$currentStack.set(ItemStack.EMPTY);
        michaelcraft$renderingFastGlint.set(false);
    }

    /**
     * Modify the X translation for the glint effect to make it scroll 3x faster.
     * The renderEffect method uses: GlStateManager.translate(f, f1, 0.0F)
     * where f = (Minecraft.getSystemTime() % 3000L) / 3000.0F / 8.0F
     * By modifying the translate args, we can speed up the animation.
     */
    @ModifyArg(method = "renderEffect",
               at = @At(value = "INVOKE",
                       target = "Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V"),
               index = 0)
    private float michaelcraft$modifyGlintTranslateX(float original) {
        if (michaelcraft$renderingFastGlint.get()) {
            // Original formula: (time % 3000) / 3000 / 8
            // We want 3x faster, so multiply by 3
            return original * 3.0F;
        }
        return original;
    }

    /**
     * Also modify Y translation for consistency.
     */
    @ModifyArg(method = "renderEffect",
               at = @At(value = "INVOKE",
                       target = "Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V"),
               index = 1)
    private float michaelcraft$modifyGlintTranslateY(float original) {
        if (michaelcraft$renderingFastGlint.get()) {
            return original * 3.0F;
        }
        return original;
    }

    /**
     * Check if the current stack is a magnetized compass that needs a glint effect.
     */
    @Unique
    private boolean michaelcraft$isMagnetizedCompass(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() == Items.COMPASS && CompassNBTHelper.isMagnetized(stack);
    }

    /**
     * Add glint effect for magnetized compasses after rendering (3D in-world/in-hand).
     * Inject after the hasEffect check to add our own glint for magnetized compasses.
     */
    @Inject(method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/IBakedModel;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/GlStateManager;popMatrix()V",
                    ordinal = 0))
    private void michaelcraft$renderMagnetizedGlint3D(ItemStack stack, IBakedModel model, CallbackInfo ci) {
        // If it's a magnetized compass that doesn't already have an effect, render the glint
        if (michaelcraft$isMagnetizedCompass(stack) && !stack.hasEffect()) {
            this.renderEffect(model);
        }
    }

    /**
     * Add glint effect for magnetized compasses in GUI rendering.
     */
    @Inject(method = "renderItemModelIntoGUI",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/GlStateManager;disableRescaleNormal()V"))
    private void michaelcraft$renderMagnetizedGlintGUI(ItemStack stack, int x, int y, IBakedModel bakedmodel, CallbackInfo ci) {
        // If it's a magnetized compass that doesn't already have an effect, render the glint
        if (michaelcraft$isMagnetizedCompass(stack) && !stack.hasEffect()) {
            this.renderEffect(bakedmodel);
        }
    }

}

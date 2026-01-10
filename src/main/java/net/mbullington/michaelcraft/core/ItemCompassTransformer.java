package net.mbullington.michaelcraft.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/**
 * ASM transformer that modifies the anonymous IItemPropertyGetter class inside ItemCompass
 * to support Lodestone magnetization. Magnetized compasses point to their bound Lodestone
 * instead of world spawn.
 */
public class ItemCompassTransformer implements IClassTransformer, Opcodes {

    // The anonymous class inside ItemCompass that implements IItemPropertyGetter
    private static final String TARGET_CLASS = "net.minecraft.item.ItemCompass$1";

    // Method name for apply - same in MCP and SRG since it's from IItemPropertyGetter interface
    private static final String APPLY_METHOD = "apply";
    private static final String APPLY_DESC = "(Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;Lnet/minecraft/entity/EntityLivingBase;)F";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (transformedName.equals(TARGET_CLASS)) {
            return transformItemCompassAnonymous(basicClass);
        }
        return basicClass;
    }

    private byte[] transformItemCompassAnonymous(byte[] bytes) {
        CoremodPlugin.LOGGER.info("Transforming ItemCompass$1 for Lodestone support");

        ClassNode classNode = new ClassNode();
        ClassReader classReader = new ClassReader(bytes);
        classReader.accept(classNode, 0);

        for (MethodNode m : classNode.methods) {
            if (m.name.equals(APPLY_METHOD) && m.desc.equals(APPLY_DESC)) {
                transformApplyMethod(m);
                break;
            }
        }

        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
        classNode.accept(writer);
        CoremodPlugin.LOGGER.info("ItemCompass$1 transformation complete");
        return writer.toByteArray();
    }

    /**
     * Transforms the apply() method to check for Lodestone NBT at the start.
     * If the compass is magnetized, we call our helper and return early.
     * Otherwise, vanilla code runs normally.
     *
     * Injects at HEAD:
     *   float result = LodestoneAngleHelper.calculateAngle(this, stack, world, entity);
     *   if (!Float.isNaN(result)) {
     *       return result;
     *   }
     */
    private void transformApplyMethod(MethodNode m) {
        CoremodPlugin.LOGGER.debug("Patching apply() method");

        InsnList toInject = new InsnList();

        // Call: LodestoneAngleHelper.calculateAngle(this, stack, world, entity)
        // this = the anonymous IItemPropertyGetter instance (has wobble state)
        toInject.add(new VarInsnNode(ALOAD, 0)); // this
        toInject.add(new VarInsnNode(ALOAD, 1)); // stack (ItemStack)
        toInject.add(new VarInsnNode(ALOAD, 2)); // world (World)
        toInject.add(new VarInsnNode(ALOAD, 3)); // entity (EntityLivingBase)
        toInject.add(new MethodInsnNode(INVOKESTATIC,
                "net/mbullington/michaelcraft/core/LodestoneAngleHelper",
                "calculateAngle",
                "(Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;Lnet/minecraft/entity/EntityLivingBase;)F",
                false));

        // Store result in a local variable
        toInject.add(new VarInsnNode(FSTORE, 4)); // result

        // if (!Float.isNaN(result)) { return result; }
        toInject.add(new VarInsnNode(FLOAD, 4));
        toInject.add(new VarInsnNode(FLOAD, 4));
        toInject.add(new InsnNode(FCMPL)); // NaN comparison: NaN != NaN
        LabelNode continueLabel = new LabelNode();
        toInject.add(new JumpInsnNode(IFNE, continueLabel)); // if result != result (NaN), continue to vanilla

        // Return the result
        toInject.add(new VarInsnNode(FLOAD, 4));
        toInject.add(new InsnNode(FRETURN));

        // Label for continuing to vanilla code
        toInject.add(continueLabel);

        // Insert at the beginning of the method
        m.instructions.insertBefore(m.instructions.getFirst(), toInject);
        CoremodPlugin.LOGGER.debug("Injected Lodestone angle check at method head");
    }
}

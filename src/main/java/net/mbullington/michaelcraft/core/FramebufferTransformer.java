package net.mbullington.michaelcraft.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

import java.util.Iterator;

/**
 * ASM transformer that modifies Minecraft's Framebuffer class to use a depth texture
 * instead of a depth renderbuffer, allowing shaders to sample depth information.
 */
public class FramebufferTransformer implements IClassTransformer, Opcodes {

    // Method/field names - MCP (deobf) vs SRG (obf)
    private static final String createFramebuffer = CoremodPlugin.isDeobfuscated ? "createFramebuffer" : "func_147605_b";
    private static final String deleteFramebuffer = CoremodPlugin.isDeobfuscated ? "deleteFramebuffer" : "func_147608_a";
    private static final String framebufferWidth = CoremodPlugin.isDeobfuscated ? "framebufferWidth" : "field_147621_c";
    private static final String framebufferHeight = CoremodPlugin.isDeobfuscated ? "framebufferHeight" : "field_147618_d";
    private static final String framebufferObject = CoremodPlugin.isDeobfuscated ? "framebufferObject" : "field_147624_h";
    private static final String useDepth = CoremodPlugin.isDeobfuscated ? "useDepth" : "field_147625_i";
    private static final String depthBuffer = CoremodPlugin.isDeobfuscated ? "depthBuffer" : "field_147626_j";

    // Our new field name
    public static final String DEPTH_TEXTURE_FIELD = "michaelcraft$depthTexture";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (transformedName.equals("net.minecraft.client.shader.Framebuffer")) {
            return transformFramebuffer(basicClass);
        }
        return basicClass;
    }

    private byte[] transformFramebuffer(byte[] bytes) {
        CoremodPlugin.LOGGER.info("Transforming Framebuffer class for depth texture support");

        ClassNode classNode = new ClassNode();
        ClassReader classReader = new ClassReader(bytes);
        classReader.accept(classNode, 0);

        // Add new field: public int michaelcraft$depthTexture = -1;
        classNode.visitField(ACC_PUBLIC, DEPTH_TEXTURE_FIELD, "I", null, -1);
        CoremodPlugin.LOGGER.debug("Added field: {}", DEPTH_TEXTURE_FIELD);

        Iterator<MethodNode> methods = classNode.methods.iterator();
        while (methods.hasNext()) {
            MethodNode m = methods.next();

            if (m.name.equals(createFramebuffer) && m.desc.equals("(II)V")) {
                transformCreateFramebuffer(m);
            } else if (m.name.equals(deleteFramebuffer)) {
                transformDeleteFramebuffer(m);
            }
        }

        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
        classNode.accept(writer);
        CoremodPlugin.LOGGER.info("Framebuffer transformation complete");
        return writer.toByteArray();
    }

    /**
     * Transforms createFramebuffer to call our helper method which creates and attaches
     * a depth texture instead of using the renderbuffer.
     *
     * We inject a call to DepthTextureHelper.setupDepthTexture(this) at the end of the method.
     * This is much simpler than doing all the GL calls in bytecode and allows Java-level debugging.
     */
    private void transformCreateFramebuffer(MethodNode m) {
        CoremodPlugin.LOGGER.debug("Patching createFramebuffer");

        // Find the RETURN instruction and inject before it
        for (int i = m.instructions.size() - 1; i >= 0; i--) {
            AbstractInsnNode node = m.instructions.get(i);
            if (node.getOpcode() == RETURN) {
                InsnList toInject = new InsnList();

                // Call: DepthTextureHelper.setupDepthTexture(this);
                toInject.add(new VarInsnNode(ALOAD, 0)); // this (Framebuffer instance)
                toInject.add(new MethodInsnNode(INVOKESTATIC,
                        "net/mbullington/michaelcraft/core/DepthTextureHelper",
                        "setupDepthTexture",
                        "(Lnet/minecraft/client/shader/Framebuffer;)V",
                        false));

                m.instructions.insertBefore(node, toInject);
                CoremodPlugin.LOGGER.debug("Injected DepthTextureHelper.setupDepthTexture() call");
                break;
            }
        }
    }

    /**
     * Transforms deleteFramebuffer to also delete the depth texture.
     */
    private void transformDeleteFramebuffer(MethodNode m) {
        CoremodPlugin.LOGGER.debug("Patching deleteFramebuffer");

        // Find the first instruction and inject at the beginning
        AbstractInsnNode firstInsn = m.instructions.getFirst();

        InsnList toInject = new InsnList();

        // if (this.michaelcraft$depthTexture > 0) {
        LabelNode skipLabel = new LabelNode();
        toInject.add(new VarInsnNode(ALOAD, 0));
        toInject.add(new FieldInsnNode(GETFIELD, "net/minecraft/client/shader/Framebuffer", DEPTH_TEXTURE_FIELD, "I"));
        toInject.add(new InsnNode(ICONST_0));
        toInject.add(new JumpInsnNode(IF_ICMPLE, skipLabel));

        // GL11.glDeleteTextures(this.michaelcraft$depthTexture);
        toInject.add(new VarInsnNode(ALOAD, 0));
        toInject.add(new FieldInsnNode(GETFIELD, "net/minecraft/client/shader/Framebuffer", DEPTH_TEXTURE_FIELD, "I"));
        toInject.add(new MethodInsnNode(INVOKESTATIC, "org/lwjgl/opengl/GL11", "glDeleteTextures", "(I)V", false));

        // this.michaelcraft$depthTexture = -1;
        toInject.add(new VarInsnNode(ALOAD, 0));
        toInject.add(new LdcInsnNode(-1));
        toInject.add(new FieldInsnNode(PUTFIELD, "net/minecraft/client/shader/Framebuffer", DEPTH_TEXTURE_FIELD, "I"));

        // }
        toInject.add(skipLabel);

        m.instructions.insertBefore(firstInsn, toInject);
        CoremodPlugin.LOGGER.debug("Injected depth texture deletion code");
    }
}

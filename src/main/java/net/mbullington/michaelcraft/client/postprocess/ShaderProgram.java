package net.mbullington.michaelcraft.client.postprocess;

import net.mbullington.michaelcraft.Michaelcraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;
import org.apache.commons.io.IOUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.io.InputStream;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.lwjgl.BufferUtils;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * GLSL shader program wrapper for post-processing effects.
 */
public class ShaderProgram {

    private final ResourceLocation vertexShaderLoc;
    private final ResourceLocation fragmentShaderLoc;

    private int programId = -1;
    private int vertexShaderId = -1;
    private int fragmentShaderId = -1;

    private final Map<String, Integer> uniformLocations = new HashMap<>();

    public ShaderProgram(ResourceLocation vertexShader, ResourceLocation fragmentShader) {
        this.vertexShaderLoc = vertexShader;
        this.fragmentShaderLoc = fragmentShader;
    }

    /**
     * Compile and link the shader program.
     * @return true if successful
     */
    public boolean compile() {
        // Clean up any existing program
        cleanup();

        try {
            // Load and compile vertex shader
            String vertexSource = loadShaderSource(vertexShaderLoc);
            vertexShaderId = compileShader(GL20.GL_VERTEX_SHADER, vertexSource);
            if (vertexShaderId == 0) {
                return false;
            }

            // Load and compile fragment shader
            String fragmentSource = loadShaderSource(fragmentShaderLoc);
            fragmentShaderId = compileShader(GL20.GL_FRAGMENT_SHADER, fragmentSource);
            if (fragmentShaderId == 0) {
                GL20.glDeleteShader(vertexShaderId);
                vertexShaderId = -1;
                return false;
            }

            // Create program and link shaders
            programId = GL20.glCreateProgram();
            GL20.glAttachShader(programId, vertexShaderId);
            GL20.glAttachShader(programId, fragmentShaderId);
            GL20.glLinkProgram(programId);

            if (GL20.glGetProgrami(programId, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                String log = GL20.glGetProgramInfoLog(programId, 1024);
                Michaelcraft.LOGGER.error("Failed to link shader program: {}", log);
                cleanup();
                return false;
            }

            // Validate program
            GL20.glValidateProgram(programId);
            if (GL20.glGetProgrami(programId, GL20.GL_VALIDATE_STATUS) == GL11.GL_FALSE) {
                String log = GL20.glGetProgramInfoLog(programId, 1024);
                Michaelcraft.LOGGER.warn("Shader program validation warning: {}", log);
            }

            // Clear uniform cache
            uniformLocations.clear();

            Michaelcraft.LOGGER.debug("Compiled shader: {} + {}", vertexShaderLoc, fragmentShaderLoc);
            return true;

        } catch (Exception e) {
            Michaelcraft.LOGGER.error("Failed to compile shader program", e);
            cleanup();
            return false;
        }
    }

    private String loadShaderSource(ResourceLocation location) throws Exception {
        // Check if dev shader path is set - load from filesystem if so
        String devPath = PostProcessPipeline.getInstance().getDevShaderPath();
        if (devPath != null) {
            Path filePath = Paths.get(devPath, location.getPath());
            if (Files.exists(filePath)) {
                Michaelcraft.LOGGER.debug("Loading shader from disk: {}", filePath);
                return new String(Files.readAllBytes(filePath), StandardCharsets.UTF_8);
            } else {
                Michaelcraft.LOGGER.warn("Shader file not found at dev path: {}", filePath);
            }
        }

        // Fall back to ResourceManager (JAR resources)
        IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(location);
        try (InputStream is = resource.getInputStream()) {
            return IOUtils.toString(is, StandardCharsets.UTF_8);
        }
    }

    private int compileShader(int type, String source) {
        int shaderId = GL20.glCreateShader(type);
        GL20.glShaderSource(shaderId, source);
        GL20.glCompileShader(shaderId);

        if (GL20.glGetShaderi(shaderId, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(shaderId, 1024);
            String typeName = type == GL20.GL_VERTEX_SHADER ? "vertex" : "fragment";
            Michaelcraft.LOGGER.error("Failed to compile {} shader: {}", typeName, log);
            GL20.glDeleteShader(shaderId);
            return 0;
        }

        return shaderId;
    }

    /**
     * Bind this shader program for use.
     */
    public void bind() {
        if (programId > 0) {
            GL20.glUseProgram(programId);
        }
    }

    /**
     * Unbind any shader program.
     */
    public static void unbind() {
        GL20.glUseProgram(0);
    }

    /**
     * Get or cache a uniform location.
     */
    public int getUniformLocation(String name) {
        return uniformLocations.computeIfAbsent(name, n -> GL20.glGetUniformLocation(programId, n));
    }

    // Uniform setters
    public void setUniform1i(String name, int value) {
        GL20.glUniform1i(getUniformLocation(name), value);
    }

    public void setUniform1f(String name, float value) {
        GL20.glUniform1f(getUniformLocation(name), value);
    }

    public void setUniform2f(String name, float x, float y) {
        GL20.glUniform2f(getUniformLocation(name), x, y);
    }

    public void setUniform3f(String name, float x, float y, float z) {
        GL20.glUniform3f(getUniformLocation(name), x, y, z);
    }

    public void setUniform4f(String name, float x, float y, float z, float w) {
        GL20.glUniform4f(getUniformLocation(name), x, y, z, w);
    }

    // Reusable buffer for matrix uniforms
    private static FloatBuffer matrixBuffer = BufferUtils.createFloatBuffer(16);

    public void setUniformMatrix4f(String name, float[] matrix) {
        matrixBuffer.clear();
        matrixBuffer.put(matrix);
        matrixBuffer.flip();
        GL20.glUniformMatrix4(getUniformLocation(name), false, matrixBuffer);
    }

    /**
     * Check if the program is valid and ready for use.
     */
    public boolean isValid() {
        return programId > 0;
    }

    /**
     * Clean up OpenGL resources.
     */
    public void cleanup() {
        if (programId > 0) {
            GL20.glDeleteProgram(programId);
            programId = -1;
        }
        if (vertexShaderId > 0) {
            GL20.glDeleteShader(vertexShaderId);
            vertexShaderId = -1;
        }
        if (fragmentShaderId > 0) {
            GL20.glDeleteShader(fragmentShaderId);
            fragmentShaderId = -1;
        }
        uniformLocations.clear();
    }
}

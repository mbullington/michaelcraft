package net.mbullington.michaelcraft.submods.scripts;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.submods.scripts.api.JEIAPI;
import net.mbullington.michaelcraft.submods.scripts.api.RecipeAPI;
import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.PolyglotException;
import org.graalvm.polyglot.Value;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;

/**
 * Wrapper for GraalVM JavaScript engine.
 * Executes JavaScript files and exposes Minecraft APIs.
 */
public class JavaScriptEngine {

    private final Context context;

    public JavaScriptEngine() {
        // Create GraalVM JavaScript context
        this.context = Context.newBuilder("js")
                .allowAllAccess(true)  // Allow access to Java classes
                .build();
        
        // Expose APIs to JavaScript
        exposeAPIs();
    }

    /**
     * Expose RecipeAPI and JEIAPI to JavaScript.
     */
    private void exposeAPIs() {
        // Use Java interop to expose static methods
        // GraalVM allows calling Java static methods directly from JavaScript
        String apiScript = 
            "var RecipeAPI = Java.type('net.mbullington.michaelcraft.submods.scripts.api.RecipeAPI');\n" +
            "var JEIAPI = Java.type('net.mbullington.michaelcraft.submods.scripts.api.JEIAPI');\n" +
            "\n" +
            "var recipe = {\n" +
            "    removeAll: function(outputId) { RecipeAPI.removeAll(outputId); },\n" +
            "    addShaped: function(outputId, pattern, ingredients) {\n" +
            "        var patternArray = Java.to(pattern, 'java.lang.String[]');\n" +
            "        var ingredientsMap = new java.util.HashMap();\n" +
            "        for (var key in ingredients) {\n" +
            "            if (ingredients.hasOwnProperty(key)) {\n" +
            "                ingredientsMap.put(key, ingredients[key]);\n" +
            "            }\n" +
            "        }\n" +
            "        RecipeAPI.addShaped(outputId, patternArray, ingredientsMap);\n" +
            "    },\n" +
            "    addShapeless: function(outputId, ingredients) {\n" +
            "        var ingredientsArray = Java.to(ingredients, 'java.lang.String[]');\n" +
            "        RecipeAPI.addShapeless(outputId, ingredientsArray);\n" +
            "    }\n" +
            "};\n" +
            "\n" +
            "var jei = {\n" +
            "    removeAndHide: function(itemId) { JEIAPI.removeAndHide(itemId); }\n" +
            "};\n" +
            "\n" +
            "var removeAndHide = jei.removeAndHide;\n";
        
        context.eval("js", apiScript);
    }

    /**
     * Execute a JavaScript file.
     *
     * @param scriptFile The JavaScript file to execute
     * @throws IOException If the file cannot be read
     */
    public void execute(File scriptFile) throws IOException {
        String fileName = scriptFile.getName();

        try (FileReader reader = new FileReader(scriptFile)) {
            // Read file content
            StringBuilder content = new StringBuilder();
            char[] buffer = new char[8192];
            int read;
            while ((read = reader.read(buffer)) != -1) {
                content.append(buffer, 0, read);
            }

            // Execute script
            context.eval("js", content.toString());
            // Success logging is handled by ScriptLoader
        } catch (PolyglotException e) {
            // Extract useful error information
            String errorMessage = e.getMessage();
            
            org.graalvm.polyglot.SourceSection location = e.getSourceLocation();
            if (location != null) {
                Michaelcraft.LOGGER.error("JavaScript error in script '{}' at line {}: {}", 
                    fileName, location.getStartLine(), errorMessage);
            } else {
                Michaelcraft.LOGGER.error("JavaScript error in script '{}': {}", fileName, errorMessage);
            }
            throw new IOException("Script execution failed: " + errorMessage, e);
        } catch (Exception e) {
            Michaelcraft.LOGGER.error("Unexpected error executing script '{}'", fileName, e);
            throw new IOException("Script execution failed", e);
        }
    }

    /**
     * Close the JavaScript context and free resources.
     */
    public void close() {
        if (context != null) {
            context.close();
        }
    }

}


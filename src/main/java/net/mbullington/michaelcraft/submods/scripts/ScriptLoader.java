package net.mbullington.michaelcraft.submods.scripts;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.submods.scripts.api.JEIAPI;

import java.io.File;
import java.io.FileFilter;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Discovers and loads JavaScript scripts from the scripts directory.
 */
public class ScriptLoader {

    private static final FileFilter JS_FILE_FILTER = file -> 
        file.isFile() && file.getName().endsWith(".js");

    private final List<File> loadedScripts = new ArrayList<>();
    private JavaScriptEngine engine;

    /**
     * Load all JavaScript scripts from the scripts directory.
     */
    public void loadScripts() {
        File scriptsDir = ScriptsPaths.SCRIPTS_DIRECTORY;
        
        if (scriptsDir == null || !scriptsDir.exists()) {
            Michaelcraft.LOGGER.warn("Scripts directory does not exist: {}", 
                scriptsDir != null ? scriptsDir.getPath() : "null");
            return;
        }

        // Create example.js and copy TypeScript definitions if they don't exist
        createExampleScript(scriptsDir);
        copyTypeScriptDefinitions(scriptsDir);

        File[] scriptFiles = scriptsDir.listFiles(JS_FILE_FILTER);
        if (scriptFiles == null || scriptFiles.length == 0) {
            Michaelcraft.LOGGER.info("No JavaScript scripts found in {}", scriptsDir.getPath());
            return;
        }

        // Sort files alphabetically for consistent execution order
        Arrays.sort(scriptFiles, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));

        // Create JavaScript engine
        engine = new JavaScriptEngine();

        // Execute each script
        int successCount = 0;
        int errorCount = 0;
        
        Michaelcraft.LOGGER.info("Found {} script(s) to load", scriptFiles.length);
        
        for (File scriptFile : scriptFiles) {
            String scriptName = scriptFile.getName();
            Michaelcraft.LOGGER.info("Running script: {}", scriptName);
            
            try {
                engine.execute(scriptFile);
                loadedScripts.add(scriptFile);
                successCount++;
                Michaelcraft.LOGGER.info("Script '{}' executed successfully", scriptName);
            } catch (Exception e) {
                errorCount++;
                Michaelcraft.LOGGER.error("Script '{}' failed to execute", scriptName, e);
                // Continue loading other scripts
            }
        }

        Michaelcraft.LOGGER.info("Script execution complete: {} succeeded, {} failed", successCount, errorCount);
    }

    /**
     * Create example.js file if it doesn't exist.
     */
    private void createExampleScript(File scriptsDir) {
        File exampleFile = new File(scriptsDir, "example.js");
        if (exampleFile.exists()) {
            return;
        }

        try (FileWriter writer = new FileWriter(exampleFile)) {
            writer.write("/// <reference path=\"scripts-api.d.ts\" />\n");
            writer.write("\n");
            writer.write("/**\n");
            writer.write(" * Example script for Michaelcraft Scripts API\n");
            writer.write(" * \n");
            writer.write(" * This file demonstrates how to use the recipe and JEI APIs.\n");
            writer.write(" * All removal operations are commented out - uncomment to use them.\n");
            writer.write(" * \n");
            writer.write(" * TypeScript definitions are available via the reference above.\n");
            writer.write(" * Your IDE should provide IntelliSense for the API functions.\n");
            writer.write(" */\n");
            writer.write("\n");
            writer.write("// Example: Remove all recipes for an item\n");
            writer.write("// @type {function(string): void}\n");
            writer.write("// recipe.removeAll(\"minecraft:iron_ingot\");\n");
            writer.write("\n");
            writer.write("// Example: Hide an item from JEI and remove its recipes\n");
            writer.write("// @type {function(string): void}\n");
            writer.write("// jei.removeAndHide(\"minecraft:diamond_sword\");\n");
            writer.write("// or\n");
            writer.write("// @type {function(string): void}\n");
            writer.write("// removeAndHide(\"minecraft:diamond_sword\");\n");
            writer.write("\n");
            writer.write("// Example: Add a shaped recipe\n");
            writer.write("// @type {function(string, string[], Record<string, string>): void}\n");
            writer.write("// recipe.addShaped(\n");
            writer.write("//     \"minecraft:golden_apple\",\n");
            writer.write("//     [\"GGG\", \"GAG\", \"GGG\"],\n");
            writer.write("//     {\n");
            writer.write("//         G: \"minecraft:gold_ingot\",\n");
            writer.write("//         A: \"minecraft:apple\"\n");
            writer.write("//     }\n");
            writer.write("// );\n");
            writer.write("\n");
            writer.write("// Example: Add a shapeless recipe\n");
            writer.write("// @type {function(string, string[]): void}\n");
            writer.write("// recipe.addShapeless(\n");
            writer.write("//     \"minecraft:bread\",\n");
            writer.write("//     [\"minecraft:wheat\", \"minecraft:wheat\", \"minecraft:wheat\"]\n");
            writer.write("// );\n");
            writer.write("\n");
            writer.write("// Example: Using ore dictionary (accepts any item in the ore dict)\n");
            writer.write("// @type {function(string, string[], Record<string, string>): void}\n");
            writer.write("// recipe.addShaped(\n");
            writer.write("//     \"minecraft:iron_block\",\n");
            writer.write("//     [\"III\", \"III\", \"III\"],\n");
            writer.write("//     { I: \"ore:ingotIron\" }  // Accepts any iron ingot from any mod\n");
            writer.write("// );\n");
            writer.write("\n");
            writer.write("// This script is a no-op - uncomment the examples above to use them\n");
            writer.flush();
            Michaelcraft.LOGGER.info("Created example script: {}", exampleFile.getPath());
        } catch (IOException e) {
            Michaelcraft.LOGGER.warn("Failed to create example script", e);
        }
    }

    /**
     * Copy TypeScript definitions file to scripts directory if it doesn't exist.
     */
    private void copyTypeScriptDefinitions(File scriptsDir) {
        File definitionsFile = new File(scriptsDir, "scripts-api.d.ts");
        if (definitionsFile.exists()) {
            return;
        }

        try (InputStream inputStream = getClass().getResourceAsStream("/scripts-api.d.ts")) {
            if (inputStream == null) {
                Michaelcraft.LOGGER.warn("Could not find scripts-api.d.ts resource");
                return;
            }
            Files.copy(inputStream, definitionsFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            Michaelcraft.LOGGER.info("Copied TypeScript definitions: {}", definitionsFile.getPath());
        } catch (IOException e) {
            Michaelcraft.LOGGER.warn("Failed to copy TypeScript definitions", e);
        }
    }

    /**
     * Apply pending JEI operations.
     * Should be called after JEI is fully initialized (e.g., on first client tick after postInit).
     * 
     * @return true if operations were applied successfully, false if JEI is not ready yet
     */
    public boolean applyJEIOperations() {
        return JEIAPI.applyPendingHides();
    }

    /**
     * Get list of successfully loaded scripts.
     */
    public List<File> getLoadedScripts() {
        return new ArrayList<>(loadedScripts);
    }

    /**
     * Clean up resources.
     */
    public void cleanup() {
        if (engine != null) {
            engine.close();
            engine = null;
        }
    }

}


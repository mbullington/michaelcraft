package net.mbullington.michaelcraft.submods.resourcepacks.loader;

import net.mbullington.michaelcraft.Michaelcraft;
import net.minecraft.client.resources.FileResourcePack;
import net.minecraft.client.resources.FolderResourcePack;
import net.minecraft.client.resources.IResourcePack;

import java.io.File;
import java.io.FileFilter;
import java.util.ArrayList;
import java.util.List;

/**
 * Discovers and validates resource packs in the config directory.
 */
public class PackDiscovery {

    private static final FileFilter PACK_FILTER = file -> {
        if (file.isFile() && file.getName().endsWith(".zip")) {
            return true;
        }
        if (file.isDirectory()) {
            File packMcmeta = new File(file, "pack.mcmeta");
            return packMcmeta.isFile();
        }
        return false;
    };

    /**
     * Discover all valid resource packs in the given directory.
     *
     * @param directory The directory to scan
     * @return List of valid pack files/folders
     */
    public static List<File> discoverPacks(File directory) {
        List<File> packs = new ArrayList<>();

        if (!directory.isDirectory()) {
            Michaelcraft.LOGGER.debug("Pack directory does not exist: {}", directory.getPath());
            return packs;
        }

        File[] files = directory.listFiles(PACK_FILTER);
        if (files != null) {
            for (File file : files) {
                packs.add(file);
                Michaelcraft.LOGGER.debug("Discovered resource pack: {}", file.getName());
            }
        }

        return packs;
    }

    /**
     * Create an IResourcePack instance for the given file.
     *
     * @param file The pack file (.zip) or folder
     * @return The resource pack instance
     */
    public static IResourcePack createResourcePack(File file) {
        if (file.isDirectory()) {
            return new FolderResourcePack(file);
        } else {
            return new FileResourcePack(file);
        }
    }

    /**
     * Check if a file is a valid resource pack.
     *
     * @param file The file to check
     * @return true if valid pack
     */
    public static boolean isValidPack(File file) {
        return PACK_FILTER.accept(file);
    }

}

package net.mbullington.michaelcraft.submods.resourcepacks.loader;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.submods.resourcepacks.ResourcePacksPaths;
import net.minecraft.client.resources.IResourcePack;

import java.io.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Main loader that coordinates pack discovery and ordering.
 * Similar to PaxiRepositorySource in Paxi 1.19.
 */
public class PackLoader {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final List<IResourcePack> loadedPacks = new ArrayList<>();
    private final List<String> orderedPackNames = new ArrayList<>();
    private final List<String> unorderedPackNames = new ArrayList<>();

    /**
     * Load all resource packs from the config directory with proper ordering.
     */
    public void loadPacks() {
        File packDir = ResourcePacksPaths.RESOURCE_PACK_DIRECTORY;
        File orderingFile = ResourcePacksPaths.ORDERING_FILE;

        // Discover all valid packs
        List<File> allPackFiles = PackDiscovery.discoverPacks(packDir);

        if (allPackFiles.isEmpty()) {
            Michaelcraft.LOGGER.info("No resource packs found in {}", packDir.getPath());
            return;
        }

        // Load ordering configuration
        PackOrdering ordering = loadOrdering(orderingFile);

        // Sort packs according to ordering
        List<File> sortedPacks = sortPacks(allPackFiles, ordering);

        // Create IResourcePack instances
        for (File packFile : sortedPacks) {
            try {
                IResourcePack pack = PackDiscovery.createResourcePack(packFile);
                loadedPacks.add(pack);
                Michaelcraft.LOGGER.info("Loaded resource pack: {}", packFile.getName());
            } catch (Exception e) {
                Michaelcraft.LOGGER.error("Failed to load resource pack: {}", packFile.getName(), e);
            }
        }

        Michaelcraft.LOGGER.info("Loaded {} resource packs ({} ordered, {} unordered)",
                loadedPacks.size(), orderedPackNames.size(), unorderedPackNames.size());
    }

    private PackOrdering loadOrdering(File orderingFile) {
        // Create default if doesn't exist
        if (!orderingFile.exists()) {
            createDefaultOrdering(orderingFile);
            return new PackOrdering();
        }

        try (Reader reader = new FileReader(orderingFile)) {
            PackOrdering ordering = GSON.fromJson(reader, PackOrdering.class);
            if (ordering == null) {
                Michaelcraft.LOGGER.warn("Invalid ordering file format, using default order");
                return new PackOrdering();
            }
            return ordering;
        } catch (Exception e) {
            Michaelcraft.LOGGER.error("Failed to load ordering file: {}", e.getMessage());
            return new PackOrdering();
        }
    }

    private void createDefaultOrdering(File orderingFile) {
        try {
            File parent = orderingFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            try (Writer writer = new FileWriter(orderingFile)) {
                GSON.toJson(new PackOrdering(), writer);
            }
            Michaelcraft.LOGGER.info("Created default resourcepack_load_order.json");
        } catch (IOException e) {
            Michaelcraft.LOGGER.error("Failed to create default ordering file: {}", e.getMessage());
        }
    }

    private List<File> sortPacks(List<File> allPacks, PackOrdering ordering) {
        Map<String, File> packsByName = allPacks.stream()
                .collect(Collectors.toMap(File::getName, f -> f));

        List<File> result = new ArrayList<>();
        Set<String> processedNames = new HashSet<>();
        Set<String> orderedSet = new HashSet<>(Arrays.asList(ordering.getLoadOrder()));

        // First, add unordered packs (not in loadOrder)
        for (File pack : allPacks) {
            if (!orderedSet.contains(pack.getName())) {
                result.add(pack);
                unorderedPackNames.add(pack.getName());
                processedNames.add(pack.getName());
            }
        }

        // Then, add ordered packs in specified order
        for (String packName : ordering.getLoadOrder()) {
            File packFile = packsByName.get(packName);
            if (packFile != null && !processedNames.contains(packName)) {
                result.add(packFile);
                orderedPackNames.add(packName);
                processedNames.add(packName);
            } else if (packFile == null) {
                Michaelcraft.LOGGER.warn("Pack '{}' specified in load order not found", packName);
            }
        }

        return result;
    }

    /**
     * Get the list of loaded resource packs.
     */
    public List<IResourcePack> getLoadedPacks() {
        return Collections.unmodifiableList(loadedPacks);
    }

    /**
     * Check if any packs were loaded.
     */
    public boolean hasPacks() {
        return !loadedPacks.isEmpty();
    }

}

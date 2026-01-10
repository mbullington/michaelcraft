
## Project Overview

This is a Minecraft 1.12.2 mod for Cleanroom (a modern Forge fork), using the Unimined Gradle plugin for toolchain management.

## Build Commands

```bash
# Generate decompiled Minecraft sources (required before development)
./gradlew genSources

# Build the mod
./gradlew build

# Run the Minecraft client (do NOT use IntelliJ's blue Minecraft Client config)
./gradlew runClient

# Run the Minecraft server
./gradlew runServer

# Run tests
./gradlew test
```

## Configuration

All mod metadata is configured in `gradle.properties`:
- `mod_id`, `mod_name`, `mod_version` - Basic mod info
- `root_package` - Base Java package
- `use_access_transformer` - Enable AT files (use MCP names, auto-remapped to SRG)
- `is_coremod` - Enable coremod functionality

## Key Files

- `src/main/java-templates/` - Blossom templates, properties substituted at build time (Reference.java contains mod constants)
- `gradle/scripts/dependencies.gradle` - Add mod dependencies here
- `gradle/scripts/extra.gradle` - Custom Gradle build logic
- `src/main/resources/michaelcraft_at.cfg` - Access transformer definitions

## Dependency Configurations

- `modImplementation` / `modRuntimeOnly` / `modCompileOnly` - For mod dependencies (auto-remapped)
- `contain` - Bundle non-mod JARs into artifact (extracted at runtime)
- `shadow` - Bundle and relocate dependencies

## Architecture Notes

- Uses Forge's `@Mod.EventHandler` annotation for lifecycle events (FMLPreInitializationEvent, etc.)
- Mappings: MCP stable-39 for 1.12.2
- Cleanroom loader version: 0.3.31-alpha
- Use "nix develop" to run gradlew commands nested

## Submod System

Michaelcraft uses a submod architecture for organizing unrelated features. Each submod is a self-contained unit with its own package under `submods/`.

### Creating a New Submod

1. Create a new package: `src/main/java/net/mbullington/michaelcraft/submods/<name>/`

2. Create a submod class extending `Submod`:

```java
package net.mbullington.michaelcraft.submods.myfeature;

import net.mbullington.michaelcraft.submod.Submod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

public class MyFeatureSubmod extends Submod {

    @Override
    public String getId() {
        return "myfeature";
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        // Register blocks, items, entities, capabilities, etc.
    }

    // Override init() and postInit() as needed
}
```

3. Register the submod in `SubmodRegistry.java`:

```java
static {
    register(new ExampleSubmod());
    register(new MyFeatureSubmod());  // Add this line
}
```

### Submod Lifecycle

Submods receive the standard Forge lifecycle events in order:
- `preInit()` - Configuration, block/item/entity registration, capabilities
- `init()` - Recipes, ore dictionary, event handlers
- `postInit()` - Inter-mod communication, final setup

### Submod Structure Guidelines

Each submod package should contain all related code:
```
submods/myfeature/
├── MyFeatureSubmod.java    # Entry point, extends Submod
├── block/                  # Blocks (if any)
├── item/                   # Items (if any)
├── entity/                 # Entities (if any)
├── network/                # Packet handlers (if any)
└── ...
```

## Post-Processing Pipeline

The `postprocessing` submod implements shader-based visual effects. See `POSTPROCESSING.md` for full documentation.

**When to update POSTPROCESSING.md:**
- Adding, removing, or renaming shader files
- Changing the render pass order or adding new passes
- Modifying mixin injection points
- Adding new effects or changing effect parameters
- Updating acknowledgements or adding new technique references
- The minecraft source code is in @FOR-REFERENCE-ONLY-mc-1.12.2/ if you need it
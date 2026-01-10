package net.mbullington.michaelcraft;

import zone.rong.mixinbooter.ILateMixinLoader;

import java.util.Collections;
import java.util.List;

/**
 * Late mixin loader for MixinBooter.
 * This allows our mixins to be loaded after Forge/Minecraft classes are available.
 */
public class MichaelcraftMixinLoader implements ILateMixinLoader {

    @Override
    public List<String> getMixinConfigs() {
        return Collections.singletonList("mixins.michaelcraft.json");
    }
}

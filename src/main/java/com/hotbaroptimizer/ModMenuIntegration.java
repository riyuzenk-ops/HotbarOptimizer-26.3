package com.hotbaroptimizer;

import com.hotbaroptimizer.config.HotbarOptimizerScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.loader.api.FabricLoader;

public final class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> {
            FabricLoader loader = FabricLoader.getInstance();
            if (loader.isModLoaded("cloth-config") || loader.isModLoaded("cloth-config2")) {
                return HotbarOptimizerScreen.create(parent);
            }
            HotbarOptimizerClient.LOGGER.warn("Cloth Config is not installed; edit config/hotbaroptimizer.json instead.");
            return parent;
        };
    }
}

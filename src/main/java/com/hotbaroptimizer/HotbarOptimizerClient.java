package com.hotbaroptimizer;

import com.hotbaroptimizer.config.HotbarOptimizerConfig;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HotbarOptimizerClient implements ClientModInitializer {
    public static final String MOD_ID = "hotbaroptimizer";
    public static final Logger LOGGER = LoggerFactory.getLogger("HotbarOptimizer");

    @Override
    public void onInitializeClient() {
        HotbarOptimizerConfig.load();
        LOGGER.info("HotbarOptimizer loaded (enabled={}, timing={}, flush={}, antiSpam={})",
                HotbarOptimizerConfig.get().enabled,
                HotbarOptimizerConfig.get().syncTiming,
                HotbarOptimizerConfig.get().forceNettyFlush,
                HotbarOptimizerConfig.get().antiSpamProtection);
    }
}

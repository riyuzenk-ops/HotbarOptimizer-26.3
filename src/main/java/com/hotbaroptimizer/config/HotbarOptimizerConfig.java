package com.hotbaroptimizer.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.hotbaroptimizer.HotbarOptimizerClient;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** config/hotbaroptimizer.json. Every field here is read by SlotSyncManager. */
public final class HotbarOptimizerConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static HotbarOptimizerConfig instance = new HotbarOptimizerConfig();

    public boolean enabled = true;
    public SyncTiming syncTiming = SyncTiming.TICK_0_1;
    public boolean forceNettyFlush = true;
    public boolean antiSpamProtection = true;

    public static HotbarOptimizerConfig get() {
        return instance;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("hotbaroptimizer.json");
    }

    public static synchronized void load() {
        Path file = path();
        HotbarOptimizerConfig loaded = null;
        if (Files.isRegularFile(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                loaded = GSON.fromJson(reader, HotbarOptimizerConfig.class);
            } catch (IOException | JsonParseException e) {
                HotbarOptimizerClient.LOGGER.warn("Could not read {} ({}); using defaults", file, e.toString());
            }
        }
        instance = loaded != null ? loaded : new HotbarOptimizerConfig();
        instance.sanitize();
        save(); // writes defaults on first run and repairs malformed files
    }

    public static synchronized void save() {
        Path file = path();
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                GSON.toJson(instance, writer);
            }
        } catch (IOException e) {
            HotbarOptimizerClient.LOGGER.warn("Could not write {}: {}", file, e.toString());
        }
    }

    private void sanitize() {
        if (syncTiming == null) { // missing or unknown enum value
            syncTiming = SyncTiming.TICK_0_1;
        }
    }
}

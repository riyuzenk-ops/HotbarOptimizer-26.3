package com.hotbaroptimizer.config;

import com.hotbaroptimizer.SlotSyncManager;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Cloth Config screen. Kept in its own class so nothing loads Cloth classes unless the screen is opened. */
public final class HotbarOptimizerScreen {
    private HotbarOptimizerScreen() {
    }

    public static Screen create(Screen parent) {
        HotbarOptimizerConfig cfg = HotbarOptimizerConfig.get();

        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Component.literal("HotbarOptimizer"))
                .setSavingRunnable(() -> {
                    HotbarOptimizerConfig.save();
                    SlotSyncManager.onConfigChanged();
                });

        ConfigCategory general = builder.getOrCreateCategory(Component.literal("General"));
        ConfigEntryBuilder entries = builder.entryBuilder();

        general.addEntry(entries.startBooleanToggle(Component.literal("Enable Mod"), cfg.enabled)
                .setDefaultValue(true)
                .setTooltip(Component.literal("Master switch. Off = vanilla behaviour."))
                .setSaveConsumer(value -> cfg.enabled = value)
                .build());

        general.addEntry(entries.startEnumSelector(Component.literal("Sync Timing"), SyncTiming.class, cfg.syncTiming)
                .setDefaultValue(SyncTiming.TICK_0_1)
                .setEnumNameProvider(value -> Component.literal(((SyncTiming) value).label()))
                .setTooltip(
                        Component.literal("0.1 Tick: send the instant the slot changes (no waiting)."),
                        Component.literal("0.5 / 1.0 Tick: hold up to 25 / 50 ms so rapid scrolling becomes one packet."))
                .setSaveConsumer(value -> cfg.syncTiming = value)
                .build());

        general.addEntry(entries.startBooleanToggle(Component.literal("Force Netty Flush"), cfg.forceNettyFlush)
                .setDefaultValue(true)
                .setTooltip(Component.literal("Ask the connection to flush right after the slot packet. "
                        + "Does not guarantee earlier delivery or processing."))
                .setSaveConsumer(value -> cfg.forceNettyFlush = value)
                .build());

        general.addEntry(entries.startBooleanToggle(Component.literal("Anti-Spam Protection"), cfg.antiSpamProtection)
                .setDefaultValue(true)
                .setTooltip(Component.literal("At most one early slot packet per client tick; extra changes in that "
                        + "tick are merged and still sent before any dependent action."))
                .setSaveConsumer(value -> cfg.antiSpamProtection = value)
                .build());

        return builder.build();
    }
}

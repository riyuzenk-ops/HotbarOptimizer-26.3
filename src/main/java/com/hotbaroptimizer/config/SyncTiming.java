package com.hotbaroptimizer.config;

/**
 * The three selectable timing modes.
 * TICK_0_1 is the "intended latency" label; it dispatches immediately and never waits 5 ms.
 * The other two hold the slot packet for at most their window so rapid scrolling collapses into one packet.
 */
public enum SyncTiming {
    TICK_0_1("0.1 Tick (5ms)", 5, true),
    TICK_0_5("0.5 Tick (25ms)", 25, false),
    TICK_1_0("1.0 Tick (50ms)", 50, false);

    private final String label;
    private final long windowMs;
    private final boolean immediate;

    SyncTiming(String label, long windowMs, boolean immediate) {
        this.label = label;
        this.windowMs = windowMs;
        this.immediate = immediate;
    }

    public String label() {
        return label;
    }

    /** Maximum time a slot change may be held back. Unused (never waited) when {@link #isImmediate()}. */
    public long windowMs() {
        return windowMs;
    }

    public boolean isImmediate() {
        return immediate;
    }
}

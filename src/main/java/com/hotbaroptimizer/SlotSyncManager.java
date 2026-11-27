package com.hotbaroptimizer;

import com.hotbaroptimizer.config.HotbarOptimizerConfig;
import com.hotbaroptimizer.mixin.MultiPlayerGameModeAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.entity.player.Inventory;

import java.lang.ref.WeakReference;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Decides when the selected-slot packet goes out.
 *
 * Vanilla only sends ServerboundSetCarriedItemPacket from MultiPlayerGameMode#ensureHasSentCarriedItem, which runs at the
 * start of the next client tick (and before attack/use/destroy). Anything that changes the slot between ticks, and any
 * packet sent in the same tick right after a slot change (e.g. swap-offhand), can therefore reach the server before the
 * slot update. This class calls vanilla's own method right when the slot changes. The packet is still built and sent by
 * vanilla, from the live selected slot, so a stale value can never be sent.
 *
 * Everything except the scheduler thread's sleep runs on the Minecraft client thread.
 */
public final class SlotSyncManager {
    private static final AtomicLong GENERATION = new AtomicLong();

    private static ScheduledThreadPoolExecutor executor;
    private static ScheduledFuture<?> pendingFuture;
    private static WeakReference<ClientPacketListener> boundListener = new WeakReference<>(null);

    /** System.nanoTime() at which a held slot change must be sent; 0 = nothing held by a timing window. */
    private static long pendingDeadlineNanos;
    /** A change was coalesced by the anti-spam per-tick cap and is waiting for the next tick or the next action packet. */
    private static boolean deferred;
    private static boolean inVanillaTick;
    private static boolean dispatching;
    private static long tickCounter;
    private static long lastDispatchTick = -1;

    private SlotSyncManager() {
    }

    // ---- hooks called from mixins (client thread) ----

    public static void onSelectedSlotChanged(Inventory inventory) {
        HotbarOptimizerConfig cfg = HotbarOptimizerConfig.get();
        if (!cfg.enabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread()) {
            return;
        }
        LocalPlayer player = mc.player;
        // Only the live local player's inventory: ignores the integrated server's ServerPlayer and half-built players during login.
        if (player == null || player.getInventory() != inventory || mc.gameMode == null) {
            return;
        }
        ClientPacketListener listener = mc.getConnection();
        if (listener == null) {
            return;
        }
        bind(listener);

        if (cfg.syncTiming.isImmediate()) {
            if (cfg.antiSpamProtection && lastDispatchTick == tickCounter) {
                deferred = true; // already sent one slot packet this tick; coalesce the rest
                return;
            }
            invalidatePending();
            dispatch(mc, cfg);
        } else {
            hold(mc, cfg);
        }
    }

    public static void onVanillaTickStart() {
        inVanillaTick = true;
        tickCounter++;
    }

    public static void onVanillaTickEnd() {
        inVanillaTick = false;
    }

    /** True when vanilla's per-tick sync call should be skipped because a timing window is still open. */
    public static boolean shouldHoldVanillaTickSync() {
        if (dispatching || !inVanillaTick || pendingDeadlineNanos == 0L) {
            return false;
        }
        HotbarOptimizerConfig cfg = HotbarOptimizerConfig.get();
        if (!cfg.enabled || cfg.syncTiming.isImmediate()) {
            return false;
        }
        return System.nanoTime() - pendingDeadlineNanos < 0L;
    }

    /** Keeps ordering: a held slot update is released before any packet that depends on the selected slot. */
    public static void beforeOutgoingPacket(Packet<?> packet) {
        if (dispatching || (pendingDeadlineNanos == 0L && !deferred) || !isSlotDependent(packet)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread()) {
            return;
        }
        invalidatePending();
        dispatch(mc, HotbarOptimizerConfig.get());
    }

    /** Called after the config screen saves. Dropping held state hands responsibility back to vanilla's tick sync. */
    public static void onConfigChanged() {
        invalidatePending();
    }

    // ---- internals ----

    private static void hold(Minecraft mc, HotbarOptimizerConfig cfg) {
        if (pendingDeadlineNanos != 0L) {
            return; // window already open: the live slot is sent when it closes, so rapid changes collapse into one packet
        }
        long windowMs = cfg.syncTiming.windowMs();
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(windowMs);
        pendingDeadlineNanos = deadline == 0L ? 1L : deadline;
        long generation = GENERATION.get();
        // The scheduler thread touches no Minecraft state; it only posts back to the client thread.
        pendingFuture = executor().schedule(
                () -> mc.execute(() -> onWindowElapsed(generation)), windowMs, TimeUnit.MILLISECONDS);
    }

    private static void onWindowElapsed(long generation) {
        if (generation != GENERATION.get()) {
            return; // superseded: reconnect, config change, or already released by an action packet
        }
        pendingDeadlineNanos = 0L;
        pendingFuture = null;
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener listener = mc.getConnection();
        if (listener == null || boundListener.get() != listener) {
            return;
        }
        dispatch(mc, HotbarOptimizerConfig.get());
    }

    private static void dispatch(Minecraft mc, HotbarOptimizerConfig cfg) {
        LocalPlayer player = mc.player;
        MultiPlayerGameMode gameMode = mc.gameMode;
        ClientPacketListener listener = mc.getConnection();
        if (player == null || gameMode == null || listener == null) {
            return;
        }
        MultiPlayerGameModeAccessor accessor = (MultiPlayerGameModeAccessor) gameMode;
        // Vanilla's carriedIndex is the authoritative "last slot sent" for this connection (it is recreated on every login).
        boolean outOfSync = player.getInventory().getSelectedSlot() != accessor.hotbaroptimizer$getCarriedIndex();
        if (!outOfSync) {
            return;
        }
        dispatching = true;
        try {
            accessor.hotbaroptimizer$ensureHasSentCarriedItem();
            lastDispatchTick = tickCounter;
            if (cfg.forceNettyFlush) {
                NetworkFlusher.flush(listener.getConnection());
            }
        } finally {
            dispatching = false;
        }
    }

    private static void bind(ClientPacketListener listener) {
        if (boundListener.get() != listener) {
            boundListener = new WeakReference<>(listener);
            lastDispatchTick = -1;
            invalidatePending();
        }
    }

    private static void invalidatePending() {
        GENERATION.incrementAndGet();
        if (pendingFuture != null) {
            pendingFuture.cancel(false);
            pendingFuture = null;
        }
        pendingDeadlineNanos = 0L;
        deferred = false;
    }

    private static boolean isSlotDependent(Packet<?> packet) {
        return packet instanceof ServerboundPlayerActionPacket
                || packet instanceof ServerboundUseItemPacket
                || packet instanceof ServerboundUseItemOnPacket
                || packet instanceof ServerboundInteractPacket
                || packet instanceof ServerboundContainerClickPacket;
    }

    private static ScheduledThreadPoolExecutor executor() {
        if (executor == null) {
            ScheduledThreadPoolExecutor created = new ScheduledThreadPoolExecutor(1, runnable -> {
                Thread thread = new Thread(runnable, "HotbarOptimizer-Scheduler");
                thread.setDaemon(true);
                return thread;
            });
            created.setRemoveOnCancelPolicy(true);
            Runtime.getRuntime().addShutdownHook(new Thread(created::shutdownNow, "HotbarOptimizer-Shutdown"));
            executor = created; // created lazily: nothing is started unless a delayed mode is actually used
        }
        return executor;
    }
}

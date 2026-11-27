package com.hotbaroptimizer;

import net.minecraft.network.Connection;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Calls Connection#flushChannel() if this Minecraft build has it. It is looked up once by name so a rename
 * in a future Minecraft version disables the flush (with one log line) instead of breaking the build or the game.
 * A flush asks Netty to write what is already queued; it does not make the server receive or process anything sooner.
 */
final class NetworkFlusher {
    private static MethodHandle handle;
    private static boolean resolved;

    private NetworkFlusher() {
    }

    static void flush(Connection connection) {
        if (!resolved) {
            resolved = true;
            try {
                handle = MethodHandles.publicLookup()
                        .findVirtual(Connection.class, "flushChannel", MethodType.methodType(void.class));
            } catch (ReflectiveOperationException e) {
                HotbarOptimizerClient.LOGGER.warn("Connection#flushChannel() not available in this Minecraft build; "
                        + "'Force Netty Flush' has no effect ({})", e.toString());
            }
        }
        if (handle == null) {
            return;
        }
        try {
            handle.invoke(connection);
        } catch (Throwable t) {
            handle = null;
            HotbarOptimizerClient.LOGGER.warn("Flush failed, disabling it for this session: {}", t.toString());
        }
    }
}

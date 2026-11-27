package com.hotbaroptimizer.mixin;

import com.hotbaroptimizer.SlotSyncManager;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerImplMixin {
    /**
     * Ordering guard for the held modes: release a held slot update before swap-offhand, use, interact, drop and
     * container-click packets. require = 0 so a signature change degrades to "no guard" instead of a crash on launch.
     */
    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), require = 0)
    private void hotbaroptimizer$beforeSend(Packet<?> packet, CallbackInfo ci) {
        SlotSyncManager.beforeOutgoingPacket(packet);
    }
}

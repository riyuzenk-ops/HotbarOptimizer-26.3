package com.hotbaroptimizer.mixin;

import com.hotbaroptimizer.SlotSyncManager;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void hotbaroptimizer$tickStart(CallbackInfo ci) {
        SlotSyncManager.onVanillaTickStart();
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void hotbaroptimizer$tickEnd(CallbackInfo ci) {
        SlotSyncManager.onVanillaTickEnd();
    }

    /** Only the per-tick call is ever skipped, and only while a 0.5/1.0-tick window is open. Attack/use/destroy still sync. */
    @Inject(method = "ensureHasSentCarriedItem", at = @At("HEAD"), cancellable = true)
    private void hotbaroptimizer$holdTickSync(CallbackInfo ci) {
        if (SlotSyncManager.shouldHoldVanillaTickSync()) {
            ci.cancel();
        }
    }
}

package com.hotbaroptimizer.mixin;

import com.hotbaroptimizer.SlotSyncManager;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Inventory.class)
public abstract class InventoryMixin {
    /** Every selected-slot write (wheel, number keys, server set_held_slot) goes through setSelectedSlot. */
    @Inject(method = "setSelectedSlot", at = @At("TAIL"))
    private void hotbaroptimizer$onSetSelectedSlot(int slot, CallbackInfo ci) {
        SlotSyncManager.onSelectedSlotChanged((Inventory) (Object) this);
    }
}

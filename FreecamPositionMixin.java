package dev.carmine.localassist.client.module.utility;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Required by FreecamModule; add this class to a client mixin configuration. */
@Mixin(LocalPlayer.class)
abstract class FreecamPositionMixin {
    @Inject(method = "sendPosition", at = @At("HEAD"), cancellable = true)
    private void localassist$stopPlayerPositionPackets(CallbackInfo callback) {
        if (FreecamModule.suppressPlayerPositionSync()) callback.cancel();
    }
}

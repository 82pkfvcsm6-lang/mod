package dev.carmine.localassist.client.module.utility;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Required by XRayModule; add this class to a client mixin configuration. */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class XRayBlockStateMixin {
    @Shadow
    public abstract Block getBlock();

    @Inject(method = "getRenderShape", at = @At("HEAD"), cancellable = true)
    private void localassist$hideNonOreModels(CallbackInfoReturnable<RenderShape> callback) {
        if (!XRayModule.shouldRenderOre(getBlock())) callback.setReturnValue(RenderShape.INVISIBLE);
    }

    @Inject(method = "getOcclusionShape", at = @At("HEAD"), cancellable = true)
    private void localassist$removeNonOreOcclusion(CallbackInfoReturnable<VoxelShape> callback) {
        if (!XRayModule.shouldRenderOre(getBlock())) callback.setReturnValue(Shapes.empty());
    }
}

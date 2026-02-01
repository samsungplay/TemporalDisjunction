package com.infiniteplay.temporaldisjunction.mixin.client;


import com.infiniteplay.temporaldisjunction.TemporalDisjunctionMod;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(BlockEntityRenderManager.class)
public abstract class BlockEntityRenderDispatcherMixin {
    @ModifyArgs(
            method = "getRenderState",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/block/entity/BlockEntityRenderer;updateRenderState(Lnet/minecraft/block/entity/BlockEntity;Lnet/minecraft/client/render/block/entity/state/BlockEntityRenderState;FLnet/minecraft/util/math/Vec3d;Lnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V"
            )
    )
    private void modifyTickProgress(Args args) {
        BlockEntity blockEntity = (BlockEntity) args.get(0);
        BlockPos pos = blockEntity.getPos();
        RenderTickCounter counter = TemporalDisjunctionUnitClient.getRenderTickCounterOf(Vec3d.of(pos));
        float tickProgress = counter != null
                ? counter.getTickProgress(false)
                : TemporalDisjunctionMod.baseTickProgress;
        args.set(2, tickProgress);
    }
}

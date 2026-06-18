package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PistonBaseBlock.class)
public abstract class PistonBlockMixin extends DirectionalBlock {



    @Shadow @Final public static BooleanProperty EXTENDED;

    protected PistonBlockMixin(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Inject(at = @At("HEAD"), method = "getNeighborSignal", cancellable = true)
    private void onShouldExtend(SignalGetter world, BlockPos pos, Direction pistonFace, CallbackInfoReturnable<Boolean> cir) {
        if (world instanceof Level level && !level.isClientSide()) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                    Vec3.atLowerCornerOf(pos),
                    level.dimension().identifier().toString()
            );
            if(region != null && region.isRewind) {

                cir.setReturnValue(world.getBlockState(pos).getValue(EXTENDED));
            }

        }

    }






}

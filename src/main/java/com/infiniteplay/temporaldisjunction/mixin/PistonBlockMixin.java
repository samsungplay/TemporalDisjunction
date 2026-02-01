package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import net.minecraft.block.*;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RedstoneView;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PistonBlock.class)
public abstract class PistonBlockMixin extends FacingBlock {



    @Shadow @Final public static BooleanProperty EXTENDED;

    protected PistonBlockMixin(Settings settings) {
        super(settings);
    }

    @Inject(at=@At(value="HEAD"), method="shouldExtend", cancellable = true)
    private void onShouldExtend(RedstoneView world, BlockPos pos, Direction pistonFace, CallbackInfoReturnable<Boolean> cir) {
        if(!((World)world).isClient()) {
            DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(pos.getX(),pos.getY(),pos.getZ()), ((World) world).getRegistryKey().getValue().toString());
            if(region != null && region.isRewind) {
                cir.setReturnValue(world.getBlockState(pos).get(EXTENDED));
            }

        }

    }






}
